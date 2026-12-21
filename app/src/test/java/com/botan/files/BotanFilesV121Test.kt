package com.botan.files

import com.botan.files.engine.SettingsPrefsLogic
import com.botan.files.model.AppSettings
import com.botan.files.model.AppThemeMode
import com.botan.files.model.ListStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BotanFilesV121Test {

    @Test
    fun botanTheme_existsWithPortugueseLabelAndStableId() {
        assertEquals("botan", AppThemeMode.BOTAN.id)
        assertEquals("Botan", AppThemeMode.BOTAN.label)
        assertEquals(AppThemeMode.BOTAN, AppThemeMode.fromId("botan"))
        assertEquals(
            listOf("Escuro", "Claro", "Sistema", "Botan"),
            AppThemeMode.entries.map { it.label }
        )
    }

    @Test
    fun botanTheme_isPersistedAndRestored() {
        for (style in ListStyle.entries) {
            val settings = AppSettings(themeMode = AppThemeMode.BOTAN, listStyle = style)
            val map = SettingsPrefsLogic.toMap(settings)
            assertEquals("botan", map[SettingsPrefsLogic.KEY_THEME_MODE])
            val restored = SettingsPrefsLogic.fromMap(map)
            assertEquals(AppThemeMode.BOTAN, restored.themeMode)
            assertEquals(style, restored.listStyle)
        }
    }

    @Test
    fun previousThemes_stillRoundTripAndUnknownFallsBackToDark() {
        for (mode in listOf(AppThemeMode.DARK, AppThemeMode.LIGHT, AppThemeMode.SYSTEM)) {
            val restored = SettingsPrefsLogic.fromMap(
                SettingsPrefsLogic.toMap(AppSettings(themeMode = mode))
            )
            assertEquals(mode, restored.themeMode)
        }
        assertEquals(AppThemeMode.DARK, AppThemeMode.fromId("desconhecido"))
        assertEquals(AppThemeMode.DARK, SettingsPrefsLogic.fromMap(emptyMap()).themeMode)
        assertTrue(AppThemeMode.entries.size == 4)
    }
}
