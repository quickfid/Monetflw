package ru.familybudget.app.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

/**
 * Централизованные токены отступов, скруглений и размеров Monetflw.
 * Используются всеми экранами и компонентами для визуальной цельности.
 */
object AppSpacing {
    val xxs = 4.dp
    val xs = 6.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 20.dp
    val xxl = 24.dp
    /** Горизонтальный отступ контента экрана от краёв. */
    val screenHorizontal = 16.dp
    /** Нижний отступ прокручиваемых списков под плавающую навигацию. */
    val listBottomClearance = 128.dp
}

/**
 * Ограниченная 3-уровневая система скруглений (+ pill для капсул).
 */
object AppRadius {
    val sm = 12.dp
    val md = 16.dp
    val lg = 20.dp

    val smallShape = RoundedCornerShape(sm)
    val mediumShape = RoundedCornerShape(md)
    val cardShape = RoundedCornerShape(lg)
    val pillShape = RoundedCornerShape(50)
}

/**
 * Размеры интерактивных элементов и иконок с учётом требований доступности (touch target >= 44dp).
 */
object AppSize {
    val minTouch = 44.dp
    val iconXs = 14.dp
    val iconSm = 16.dp
    val iconMd = 20.dp
    val iconLg = 24.dp
}
