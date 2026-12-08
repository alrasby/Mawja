package com.mawja.player.data

import android.content.Context
import org.json.JSONArray
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode { SYSTEM, LIGHT, DARK }
enum class FileDisplayMode { GRID, LIST }

data class LanguageOption(val code: String, val label: String)

class PreferencesStore(private val context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _theme = MutableStateFlow(readTheme())
    val theme: StateFlow<ThemeMode> = _theme.asStateFlow()
    private val _language = MutableStateFlow(appLanguageChoice(context).substringBefore(',').substringBefore('-'))
    val language: StateFlow<String> = _language.asStateFlow()
    private val _batterySaver = MutableStateFlow(prefs.getBoolean(KEY_BATTERY_SAVER, false))
    val batterySaver: StateFlow<Boolean> = _batterySaver.asStateFlow()
    private val _equalizerPreset = MutableStateFlow(prefs.getString(KEY_EQ_PRESET, "flat").orEmpty().ifBlank { "flat" })
    val equalizerPreset: StateFlow<String> = _equalizerPreset.asStateFlow()
    private val _showMusicFolders = MutableStateFlow(prefs.getBoolean(KEY_SHOW_MUSIC_FOLDERS, true))
    val showMusicFolders: StateFlow<Boolean> = _showMusicFolders.asStateFlow()
    private val _hiddenFolders = MutableStateFlow(readHiddenFolders())
    val hiddenFolders: StateFlow<Set<String>> = _hiddenFolders.asStateFlow()
    private val _homeDeviceEnabled = MutableStateFlow(prefs.getBoolean(KEY_HOME_DEVICE_ENABLED, true))
    val homeDeviceEnabled: StateFlow<Boolean> = _homeDeviceEnabled.asStateFlow()
    fun setHomeDeviceEnabled(value: Boolean) { prefs.edit().putBoolean(KEY_HOME_DEVICE_ENABLED, value).apply(); _homeDeviceEnabled.value = value }
    private val _audiusEnabled = MutableStateFlow(prefs.getBoolean(KEY_AUDIUS_ENABLED, true))
    val audiusEnabled: StateFlow<Boolean> = _audiusEnabled.asStateFlow()
    private val _youtubeEnabled = MutableStateFlow(prefs.getBoolean(KEY_YOUTUBE_ENABLED, true))
    val youtubeEnabled: StateFlow<Boolean> = _youtubeEnabled.asStateFlow()
    private val _fileDisplayMode = MutableStateFlow(readFileDisplayMode())
    val fileDisplayMode: StateFlow<FileDisplayMode> = _fileDisplayMode.asStateFlow()
    private val _youtubeCountry = MutableStateFlow(prefs.getString(KEY_YOUTUBE_COUNTRY, "").orEmpty())
    val youtubeCountry: StateFlow<String> = _youtubeCountry.asStateFlow()
    private val _youtubeLanguage = MutableStateFlow(prefs.getString(KEY_YOUTUBE_LANGUAGE, "").orEmpty())
    val youtubeLanguage: StateFlow<String> = _youtubeLanguage.asStateFlow()
    private val _youtubeTopic = MutableStateFlow(prefs.getString(KEY_YOUTUBE_TOPIC, "music").orEmpty())
    val youtubeTopic: StateFlow<String> = _youtubeTopic.asStateFlow()
    fun setYoutubeLanguage(value: String) { prefs.edit().putString(KEY_YOUTUBE_LANGUAGE, value).apply(); _youtubeLanguage.value = value }
    fun setYoutubeTopic(value: String) { prefs.edit().putString(KEY_YOUTUBE_TOPIC, value).apply(); _youtubeTopic.value = value }
    val locationPromptHandled: Boolean
        get() = prefs.getBoolean(KEY_LOCATION_PROMPT_HANDLED, false)

    fun sortDeviceByDate(category: String): Boolean = prefs.getBoolean("device_sort_date_$category", false)

    fun setDeviceSortByDate(category: String, enabled: Boolean) {
        prefs.edit().putBoolean("device_sort_date_$category", enabled).apply()
    }

    fun radioOption(key: String, default: String = ""): String = prefs.getString("radio_option_$key", default).orEmpty()
    fun setRadioOption(key: String, value: String) { prefs.edit().putString("radio_option_$key", value).apply() }

    fun setTheme(value: ThemeMode) { prefs.edit().putString(KEY_THEME, value.name).apply(); _theme.value = value }
    fun setLanguage(value: String) {
        migrateAppLanguage(context)
        prefs.edit().putString(KEY_LANGUAGE, value).apply()
        setPlatformLanguage(context, value)
        refreshLanguage()
    }

    fun refreshLanguage() { _language.value = appLanguageChoice(context).substringBefore(',').substringBefore('-') }
    fun setBatterySaver(value: Boolean) { prefs.edit().putBoolean(KEY_BATTERY_SAVER, value).apply(); _batterySaver.value = value }
    internal fun customEqualizer(): CustomEqualizer =
        CustomEqualizer.parse(prefs.getString("equalizer_custom", "").orEmpty()) ?: CustomEqualizer()

    fun setEqualizerPreset(value: String) {
        val preset = value.ifBlank { "flat" }
        prefs.edit().apply {
            putString(KEY_EQ_PRESET, preset)
            if (CustomEqualizer.parse(preset) != null) putString("equalizer_custom", preset)
        }.apply()
        _equalizerPreset.value = preset
    }
    fun setShowMusicFolders(value: Boolean) { prefs.edit().putBoolean(KEY_SHOW_MUSIC_FOLDERS, value).apply(); _showMusicFolders.value = value }
    fun setAudiusEnabled(value: Boolean) { prefs.edit().putBoolean(KEY_AUDIUS_ENABLED, value).apply(); _audiusEnabled.value = value }
    fun setYoutubeEnabled(value: Boolean) { prefs.edit().putBoolean(KEY_YOUTUBE_ENABLED, value).apply(); _youtubeEnabled.value = value }
    fun setFileDisplayMode(value: FileDisplayMode) { prefs.edit().putString(KEY_FILE_DISPLAY_MODE, value.name).apply(); _fileDisplayMode.value = value }
    fun setYoutubeCountry(value: String) { prefs.edit().putString(KEY_YOUTUBE_COUNTRY, value).apply(); _youtubeCountry.value = value }
    fun markLocationPromptHandled() { prefs.edit().putBoolean(KEY_LOCATION_PROMPT_HANDLED, true).apply() }

    fun saveLastLocation(lat: Double, lon: Double, country: String?) {
        prefs.edit()
            .putString(KEY_LAST_LAT, lat.toString())
            .putString(KEY_LAST_LON, lon.toString())
            .putString(KEY_LAST_COUNTRY, country ?: "")
            .apply()
    }

    fun lastLocation(): Pair<Double, Double>? {
        val lat = prefs.getString(KEY_LAST_LAT, null)?.toDoubleOrNull()
        val lon = prefs.getString(KEY_LAST_LON, null)?.toDoubleOrNull()
        return if (lat != null && lon != null) lat to lon else null
    }

    fun lastCountryCode(): String? = prefs.getString(KEY_LAST_COUNTRY, null)?.takeIf { it.isNotBlank() }

    fun setFolderVisible(folder: String, visible: Boolean) {
        val clean = folder.trim()
        if (clean.isBlank()) return
        val next = _hiddenFolders.value.toMutableSet().apply { if (visible) remove(clean) else add(clean) }.toSet()
        val json = JSONArray().apply { next.sorted().forEach(::put) }.toString()
        prefs.edit().putString(KEY_HIDDEN_FOLDERS, json).apply()
        _hiddenFolders.value = next
    }

    private fun readTheme(): ThemeMode = runCatching { ThemeMode.valueOf(prefs.getString(KEY_THEME, ThemeMode.SYSTEM.name).orEmpty()) }.getOrDefault(ThemeMode.SYSTEM)
    private fun readFileDisplayMode(): FileDisplayMode = runCatching {
        FileDisplayMode.valueOf(prefs.getString(KEY_FILE_DISPLAY_MODE, FileDisplayMode.GRID.name).orEmpty())
    }.getOrDefault(FileDisplayMode.GRID)
    private fun readHiddenFolders(): Set<String> = runCatching {
        val array = JSONArray(prefs.getString(KEY_HIDDEN_FOLDERS, "[]"))
        buildSet { for (index in 0 until array.length()) array.optString(index).trim().takeIf { it.isNotBlank() }?.let(::add) }
    }.getOrDefault(emptySet())

    companion object {
        const val PREFS_NAME = "mawja_settings"
        const val KEY_LANGUAGE = "language"
        const val KEY_BATTERY_SAVER = "battery_saver"
        const val KEY_EQ_PRESET = "equalizer_preset"
        const val KEY_SHOW_MUSIC_FOLDERS = "show_music_folders"
        const val KEY_HIDDEN_FOLDERS = "hidden_music_folders"
        const val KEY_HOME_DEVICE_ENABLED = "home_device_enabled"
        const val KEY_AUDIUS_ENABLED = "audius_enabled"
        const val KEY_YOUTUBE_ENABLED = "youtube_enabled"
        const val KEY_FILE_DISPLAY_MODE = "file_display_mode"
        const val KEY_YOUTUBE_LANGUAGE = "youtube_language"
        const val KEY_YOUTUBE_TOPIC = "youtube_topic"
        const val KEY_YOUTUBE_COUNTRY = "youtube_country"
        const val KEY_LOCATION_PROMPT_HANDLED = "location_prompt_handled"
        const val KEY_LAST_LAT = "last_location_lat"
        const val KEY_LAST_LON = "last_location_lon"
        const val KEY_LAST_COUNTRY = "last_location_country"
        private const val KEY_THEME = "theme"
    }
}
