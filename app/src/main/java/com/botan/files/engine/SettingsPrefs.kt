package com.botan.files.engine

import android.content.Context
import com.botan.files.model.AppSettings
import com.botan.files.model.AppThemeMode
import com.botan.files.model.ListStyle
import com.botan.files.model.TrashAutoClean

/**
 * Pure serialization logic for AppSettings so it can be unit-tested without Android.
 */
object SettingsPrefsLogic {
    const val KEY_INSTANT_DELETE = "instant_delete"
    const val KEY_DIRECT_DELETE = "direct_delete"
    const val KEY_SHOW_HIDDEN = "show_hidden"
    const val KEY_THEME_MODE = "theme_mode"
    const val KEY_LIST_STYLE = "list_style"
    const val KEY_CONFIRM_BEFORE_TRASH = "confirm_before_trash"
    const val KEY_TRASH_AUTO_CLEAN_DAYS = "trash_auto_clean_days"
    const val KEY_AUTO_CHECK_UPDATES = "auto_check_updates"

    fun fromMap(map: Map<String, Any?>): AppSettings {
        val instantDelete = (map[KEY_INSTANT_DELETE] as? Boolean) ?: true
        val directDelete = (map[KEY_DIRECT_DELETE] as? Boolean) ?: false
        val showHidden = (map[KEY_SHOW_HIDDEN] as? Boolean) ?: false
        val themeMode = AppThemeMode.fromId(map[KEY_THEME_MODE] as? String)
        val listStyle = ListStyle.fromId(map[KEY_LIST_STYLE] as? String)
        val confirmBeforeTrash = (map[KEY_CONFIRM_BEFORE_TRASH] as? Boolean) ?: !instantDelete
        val autoCleanDays = (map[KEY_TRASH_AUTO_CLEAN_DAYS] as? Number)?.toInt() ?: 0
        val trashAutoClean = TrashAutoClean.fromDays(autoCleanDays)
        val autoCheckUpdates = (map[KEY_AUTO_CHECK_UPDATES] as? Boolean) ?: true
        return AppSettings(
            instantDelete = !confirmBeforeTrash,
            directDelete = directDelete,
            showHidden = showHidden,
            themeMode = themeMode,
            listStyle = listStyle,
            confirmBeforeTrash = confirmBeforeTrash,
            trashAutoClean = trashAutoClean,
            autoCheckUpdates = autoCheckUpdates
        )
    }

    fun toMap(settings: AppSettings): Map<String, Any> = mapOf(
        KEY_INSTANT_DELETE to !settings.confirmBeforeTrash,
        KEY_DIRECT_DELETE to settings.directDelete,
        KEY_SHOW_HIDDEN to settings.showHidden,
        KEY_THEME_MODE to settings.themeMode.id,
        KEY_LIST_STYLE to settings.listStyle.id,
        KEY_CONFIRM_BEFORE_TRASH to settings.confirmBeforeTrash,
        KEY_TRASH_AUTO_CLEAN_DAYS to settings.trashAutoClean.days,
        KEY_AUTO_CHECK_UPDATES to settings.autoCheckUpdates
    )
}

class SettingsPrefsStore(context: Context) {
    private val prefs = context.getSharedPreferences("botan_files_prefs", Context.MODE_PRIVATE)

    fun load(): AppSettings = SettingsPrefsLogic.fromMap(prefs.all)

    fun save(settings: AppSettings) {
        val editor = prefs.edit()
        for ((k, v) in SettingsPrefsLogic.toMap(settings)) {
            when (v) {
                is Boolean -> editor.putBoolean(k, v)
                is Int -> editor.putInt(k, v)
                is String -> editor.putString(k, v)
            }
        }
        editor.apply()
    }
}
