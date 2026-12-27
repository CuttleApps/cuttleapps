package io.github.shoalapps.shoal

import io.github.shoalapps.shoal.data.Catalog
import io.github.shoalapps.shoal.data.SavedSetup
import io.github.shoalapps.shoal.data.Settings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SavedSetupTest {
    private val old = Settings(theme = 2, dynamicColor = false, colours = "CORAL", pitchBlack = true, installMethod = "root", autoUpdate = false, wifiOnly = false, chargingOnly = true, pace = "weekly", fewerNotifications = true, channel = "beta")

    @Test fun settingsComeAcross() {
        val setup = SavedSetup.read(SavedSetup.of(old, listOf(Catalog.manager, Catalog.video), "OCEAN").write())!!
        assertEquals("OCEAN", setup.icon)
        // How apps are installed depends on the phone, so that stays as it is.
        assertEquals(old.copy(installMethod = "auto"), setup.onto(Settings()))
    }

    @Test fun offersOnlyKnownAppsThatArentHere() {
        val setup = SavedSetup.of(old, listOf(Catalog.manager, Catalog.video, Catalog.reminders), "REEF").let { it.copy(apps = it.apps + "com.example.other") }
        assertEquals(listOf(Catalog.video), setup.missing { it == Catalog.reminders })
    }

    @Test fun otherFilesAreRefused() {
        assertNull(SavedSetup.read(""))
        assertNull(SavedSetup.read("not JSON"))
        assertNull(SavedSetup.read("{}"))
        assertNull(SavedSetup.read("""{"kind":"something-else","settings":{"theme":2}}"""))
    }

    @Test fun settingsItDoesntKnowAreLeftAlone() {
        val setup = SavedSetup.read("""{"kind":"cuttle-apps-setup","later":1,"settings":{"theme":9,"channel":"weekly","wifiOnly":false}}""")!!
        assertEquals(Settings(theme = 1, channel = "stable", wifiOnly = false), setup.onto(Settings(theme = 1, channel = "stable")))
    }
}
