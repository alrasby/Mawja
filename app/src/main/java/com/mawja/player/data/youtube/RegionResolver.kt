package com.mawja.player.data.youtube

import android.content.Context
import com.mawja.player.data.PreferencesStore
import com.mawja.player.data.deviceCountryHints

data class YouTubeRegion(val countryCode: String, val language: String)

object RegionResolver {
    fun resolve(context: Context): YouTubeRegion {
        val prefs = context.getSharedPreferences(PreferencesStore.PREFS_NAME, Context.MODE_PRIVATE)
        val manual = normalizeYouTubeCountry(prefs.getString(PreferencesStore.KEY_YOUTUBE_COUNTRY, "").orEmpty())
        val language = contentLanguage(
            prefs.getString(PreferencesStore.KEY_YOUTUBE_LANGUAGE, "").orEmpty(),
            prefs.getString(PreferencesStore.KEY_LANGUAGE, "").orEmpty(),
            context.resources.configuration.locales[0].toLanguageTag(),
        )
        val country = manual.ifBlank {
            deviceCountryHints(context).asSequence().map(::normalizeYouTubeCountry)
                .firstOrNull { it.isNotEmpty() }.orEmpty()
        }
        return YouTubeRegion(country, language)
    }
}
