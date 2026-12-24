package com.example.ui.theme

import android.content.Context
import android.os.Build
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class Appearance(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val useWallpaperColors: Boolean = false
)

/**
 * How the app looks. Read synchronously so the first frame, and the lock overlay that appears over
 * other apps, never flash the wrong theme.
 */
class AppearanceStore private constructor(context: Context) {
    private val prefs = context.getSharedPreferences("appearance", Context.MODE_PRIVATE)
    private val state = MutableStateFlow(read())

    val appearance: StateFlow<Appearance> = state.asStateFlow()

    fun setThemeMode(mode: ThemeMode) = update(state.value.copy(themeMode = mode))

    fun setUseWallpaperColors(enabled: Boolean) =
        update(state.value.copy(useWallpaperColors = enabled))

    private fun update(next: Appearance) {
        prefs.edit {
            putString(KEY_MODE, next.themeMode.name)
            putBoolean(KEY_WALLPAPER, next.useWallpaperColors)
        }
        state.value = next
    }

    private fun read() = Appearance(
        themeMode = ThemeMode.entries.firstOrNull { it.name == prefs.getString(KEY_MODE, null) }
            ?: ThemeMode.SYSTEM,
        useWallpaperColors = prefs.getBoolean(KEY_WALLPAPER, false)
    )

    companion object {
        private const val KEY_MODE = "theme_mode"
        private const val KEY_WALLPAPER = "wallpaper_colors"

        val supportsWallpaperColors = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

        @Volatile
        private var instance: AppearanceStore? = null

        fun get(context: Context): AppearanceStore = instance ?: synchronized(this) {
            instance ?: AppearanceStore(context.applicationContext).also { instance = it }
        }
    }
}
