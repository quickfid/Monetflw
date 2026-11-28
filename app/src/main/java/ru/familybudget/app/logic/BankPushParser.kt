package ru.familybudget.app.logic

import java.math.BigDecimal
import java.math.RoundingMode

data class ParsedBankPayment(
    val amountCents: Long,
    val merchant: String,
    val category: String
)

/**
 * Локальный парсер Push-уведомлений банков.
 *
 * Принципы работы:
 * - Учитывает только реальные покупки, оплаты и оплаты по СБП / QR;
 * - Строго игнорирует переводы (включая «Перевод по СБП»), пополнения, возвраты, кэшбэк,
 *   одноразовые коды, отказы и рекламные/промо-уведомления банков;
 * - Все регулярные выражения и таблицы категорий предкомпилированы (без аллокаций списков на вызов),
 *   что минимизирует нагрузку на CPU и батарею в фоне.
 */
object BankPushParser {
    private const val MAX_PAYMENT_CENTS = 50_000_000_00L // 50 млн ₽ — защита от случайных чисел

    private val bankPackages = hashSetOf(
        "ru.sberbankmobile",
        "com.idamob.tinkoff.android",
        "ru.tbank.android",
        "ru.alfabank.mobile.android",
        "ru.vtb24.mobilebanking.android",
        "ru.ozon.fintech.finance",
        "ru.ozon.app.android",
        "com.yandex.bank",
        "com.yandex.pay",
        "ru.gazprombank.android.mobilebank.app",
        "ru.raiffeisennews",
        "ru.sovcomcard.halva.v1",
        "ru.mts.bank",
        "ru.mts.money",
        "ru.pochtabank.dbo",
        "ru.psbank.mobile",
        "ru.rosbank.android",
        "ru.openbank.mobile",
        "ru.otpbank.mobile",
        "ru.bcs.bank",
        "ru.uralsib.mobile",
        "ru.ubrr.mobile",
        "ru.nspk.mirpay",
        "ru.sberbank.sberpay"
    )

    private val ignoredKeywords = listOf(
        // Переводы и поступления
        "перевод", "пополн", "зачисл", "пришл", "получен", "начислен",
        // Возвраты, отмены, кэшбэк, наличные
        "возврат", "отмен", "кэшбэк", "кешбэк", "cashback",
        "процент", "снятие", "наличн", "банкомат",
        // Коды, безопасность, отказы
        "код подтвержд", "одноразов", "код для входа", "смс-код", "sms-код",
        "никому не сообщайте", "пароль", "подтверд", "вход в", "отказ", "недостаточно",
        // Промо, реклама, выставленные счета
        "скидк", "акци", "промокод", "бонус", "выгод", "предложен",
        "получ", "оформите", "успейте", "розыгрыш", "подключ",
        "счет на оплату", "счёт на оплату", "выставлен", "ожидает", "запрос"
    )

    private val paymentKeywords = listOf(
        "покупк", "оплат", "списан", "потрачен", "платёж", "платеж", "чек", "вы оплатили", "сбп", "qr"
    )

    private val genericBankTitles = setOf(
        "сбербанк", "сбер", "сбербанк онлайн", "т-банк", "тинькофф", "t-bank", "tinkoff",
        "альфа-банк", "альфа банк", "втб", "втб онлайн", "озон банк", "ozon банк",
        "яндекс пэй", "яндекс банк", "yandex pay", "газпромбанк", "райффайзен",
        "райффайзенбанк", "совкомбанк", "халва", "мтс банк", "почта банк", "псб"
    )

    // Поддерживает «845,50 ₽», «845.50р», «1 250 руб.», «500 р.», «1200 RUB»
    private val amountRegex = Regex(
        """(\d[\d\s\u00A0\u2009\u202F]{0,9}(?:[.,]\d{1,2})?)\s*(?:₽|руб\.?|р\.|р(?=$|[\s.,;:!?)])|rub)""",
        RegexOption.IGNORE_CASE
    )
    private val minusAmountRegex = Regex("""[-−]\s*\d""")
    private val balanceTailRegex = Regex("""(?iu)(?:баланс|доступно|остаток|на\s+сч[её]те).*""")
    private val cardAndTimeRegex = Regex("""(?iu)(?:mir|visa|mastercard|mc|карта|сч[её]т)?[\s-]*\*{1,4}\d{4}|\b\d{2}:\d{2}\b""")
    private val noiseWordsRegex = Regex(
        """(?iu)(?:^|[\s·.,:;—−-])(покупка|оплата|по\s+сбп|сбп|списание|карта|вы\s+оплатили|платёж|платеж|на\s+сумму|на|в)(?=$|[\s·.,:;—−-])"""
    )
    private val spacesRegex = Regex("""[\s\u00A0\u2009\u202F]+""")

    private val categoryRules: List<Pair<String, List<String>>> = listOf(
        "Продукты" to listOf(
            "пятёрочк", "пятерочк", "pyaterochka", "магнит", "magnit", "вкусвилл", "vkusvill",
            "перекрёсток", "перекресток", "perekrestok", "лента", "lenta", "дикси", "dixy",
            "ашан", "auchan", "метро кэш", "верный", "красное&белое", "красное и белое",
            "самокат", "samokat", "яндекс лавка", "lavka", "азбука вкуса", "спар", "spar",
            "продукт", "супермаркет", "гастроном", "пекарн", "булочн"
        ),
        "Маркетплейсы" to listOf(
            "ozon", "озон", "wildberries", "вайлдберриз", "яндекс маркет", "yandex market",
            "мегамаркет", "megamarket", "lamoda", "aliexpress", "алиэкспресс", "казаньэкспресс"
        ),
        "Сплит и рассрочки" to listOf(
            "сплит", "yandex split", "долями", "dolyame", "подели", "рассрочк", "плати частями"
        ),
        "Транспорт" to listOf(
            "яндекс go", "yandex go", "yandex.taxi", "такси", "uber", "ситимобил", "метро",
            "ржд", "rzd", "аэроэкспресс", "азс", "лукойл", "lukoil", "газпромнефть",
            "роснефть", "татнефть", "teboil", "парковк", "транспорт", "каршеринг", "делимобиль",
            "ситидрайв", "belkacar", "автодор", "зсд", "мцд", "тройка", "подорожник"
        ),
        "Коммунальные платежи" to listOf(
            "жкх", "мосэнерго", "тнс энерго", "пэск", "водоканал", "межрегионгаз",
            "квартплат", "коммунал", "капремонт", "электроэнерг", "теплосеть", "тсж"
        ),
        "Связь и интернет" to listOf(
            "мтс", "mts", "билайн", "beeline", "мегафон", "megafon", "tele2", "теле2",
            "t2", "yota", "йота", "ростелеком", "дом.ру", "dom.ru", "интернет", "связь"
        ),
        "Здоровье" to listOf(
            "аптек", "apteka", "горздрав", "ригла", "столички", "планета здоровья", "еаптека",
            "инвитро", "invitro", "гемотест", "хеликс", "helix", "клиник", "стоматолог", "медицин"
        ),
        "Подписки" to listOf(
            "яндекс плюс", "yandex plus", "кинопоиск", "vk music", "spotify", "apple.com/bill",
            "google play", "иви", "okko", "wink", "подписк", "litres", "литрес"
        ),
        "Одежда и обувь" to listOf(
            "zara", "lime", "befree", "zarina", "gloria jeans", "ostin", "спортмастер",
            "kari", "rendez-vous", "ecco", "экко", "одежд", "обув", "uniqlo", "henderson"
        ),
        "Красота" to listOf(
            "золотое яблоко", "goldapple", "лэтуаль", "летуаль", "рив гош", "подружка",
            "барбершоп", "салон красоты", "маникюр", "парикмахер"
        ),
        "Животные" to listOf(
            "четыре лапы", "4lapy", "бетховен", "зоомагазин", "ветаптек", "ветклиник", "petshop"
        ),
        "Развлечения" to listOf(
            "вкусно и точка", "kfc", "rostics", "бургер", "burger king", "додо", "dodo",
            "кофе", "кофейн", "кафе", "ресторан", "шоколадниц", "яндекс еда", "yandex eda",
            "деливери", "delivery", "кинотеатр", "синема", "каро", "театр", "концерт", "боулинг"
        )
    )

    /** Быстрая проверка пакета банка: сначала O(1) без аллокации, затем проверка префикса. */
    fun isSupportedBank(packageName: String): Boolean {
        if (packageName in bankPackages) return true
        val pkg = packageName.lowercase()
        return pkg in bankPackages || bankPackages.any { pkg.startsWith("$it.") }
    }

    fun parsePayment(title: String, text: String): ParsedBankPayment? {
        val full = "$title $text".trim()
        if (full.isBlank()) return null
        val lower = full.lowercase()

        // 1. Строго игнорируем переводы, пополнения, возвраты, коды и рекламные пуши
        if (ignoredKeywords.any { it in lower }) return null

        // 2. Убираем хвост с балансом ДО поиска суммы, чтобы никогда не спутать баланс с покупкой
        val textNoBalance = text.replace(balanceTailRegex, "").trim()
        val fullNoBalance = "$title $textNoBalance".trim()
        val lowerNoBalance = fullNoBalance.lowercase()

        // 3. Должен быть явный признак оплаты/покупки/СБП или знак минуса перед суммой
        val hasPaymentWord = paymentKeywords.any { it in lowerNoBalance }
        if (!hasPaymentWord && !minusAmountRegex.containsMatchIn(fullNoBalance)) return null

        val match = amountRegex.find(textNoBalance) ?: amountRegex.find(fullNoBalance) ?: return null
        val rawNum = match.groupValues[1]
            .replace(spacesRegex, "")
            .replace(',', '.')
        val cents = try {
            BigDecimal(rawNum).movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValueExact()
        } catch (_: Exception) {
            return null
        }
        if (cents <= 0L || cents > MAX_PAYMENT_CENTS) return null

        val merchant = extractMerchant(title, textNoBalance)
        val category = detectCategory("$merchant $lowerNoBalance")
        return ParsedBankPayment(cents, merchant, category)
    }

    private fun extractMerchant(title: String, textNoBalance: String): String {
        val cleanText = textNoBalance
            .replace(amountRegex, "")
            .replace(cardAndTimeRegex, "")
            .replace(noiseWordsRegex, "")
            .replace(spacesRegex, " ")
            .trim(' ', '·', '.', ',', ':', ';', '-', '—', '−')

        val cleanTitle = title
            .replace(amountRegex, "")
            .replace(cardAndTimeRegex, "")
            .replace(spacesRegex, " ")
            .trim(' ', '·', '.', ',', ':', ';', '-', '—', '−')

        val titleIsBank = cleanTitle.lowercase() in genericBankTitles

        return when {
            !titleIsBank && cleanTitle.length in 2..40 && cleanText.length < 2 -> cleanTitle
            cleanText.length in 2..40 -> cleanText
            !titleIsBank && cleanTitle.length in 2..40 -> cleanTitle
            else -> "Оплата картой"
        }
    }

    private fun detectCategory(source: String): String {
        val s = source.lowercase()
        for ((category, keywords) in categoryRules) {
            if (keywords.any { it in s }) return category
        }
        return "Прочие расходы"
    }
}
