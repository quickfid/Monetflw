package ru.familybudget.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdaterTest {

    @Test
    fun trustsOnlyHttpsGithubHosts() {
        assertTrue(AppUpdater.isTrustedApkUrl("https://github.com/quickfid/Monetflw/releases/download/v1/app.apk"))
        assertTrue(AppUpdater.isTrustedApkUrl("https://objects.githubusercontent.com/some/app.apk"))
        assertFalse(AppUpdater.isTrustedApkUrl("http://github.com/quickfid/Monetflw/app.apk"))
        assertFalse(AppUpdater.isTrustedApkUrl("https://evil.example.com/app.apk"))
        assertFalse(AppUpdater.isTrustedApkUrl("https://github.com.evil.example.com/app.apk"))
        assertFalse(AppUpdater.isTrustedApkUrl("not a url"))
    }

    @Test
    fun comparesVersions() {
        assertTrue(AppUpdater.isNewer("1.2.0", "1.1.9"))
        assertTrue(AppUpdater.isNewer("1.10", "1.9"))
        assertFalse(AppUpdater.isNewer("1.1.5", "1.1.5"))
        assertFalse(AppUpdater.isNewer("1.0", "1.0.1"))
    }

    @Test
    fun parsesRemoteCents() {
        assertEquals(1050L, SheetsSync.parseRemoteCents("10.5"))
        assertEquals(1L, SheetsSync.parseRemoteCents("0,005"))
    }
}
