package dev.lofrancolabs.oxtopus.model

import dev.lofrancolabs.oxtopus.data.ShareMigoRepository
import dev.lofrancolabs.oxtopus.data.UserPreferencesEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class ThemeModeTest {

    @Test
    fun defaultsToSystemTheme() {
        assertEquals(ThemeMode.SYSTEM, UserPreferences().themeMode)
        assertEquals("SYSTEM", UserPreferencesEntity().themeMode)
        assertEquals(ThemeMode.SYSTEM, ShareMigoRepository.mapPreferences(null).themeMode)
        assertEquals(ThemeMode.SYSTEM, ShareMigoRepository.mapPreferences(UserPreferencesEntity()).themeMode)
    }

    @Test
    fun fromNameResolvesKnownModesAndFallsBackToSystem() {
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromName("SYSTEM"))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromName("system"))
        assertEquals(ThemeMode.LIGHT, ThemeMode.fromName("LIGHT"))
        assertEquals(ThemeMode.DARK, ThemeMode.fromName("dark"))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromName(""))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromName("unknown"))
    }
}
