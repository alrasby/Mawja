package com.mawja.player.data

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.os.LocaleList
import java.util.Locale

private val supportedLanguages = setOf("ar", "en", "fr", "tr", "ur", "fa", "es", "de", "it", "nl", "pt", "ru", "id")

private const val PLATFORM_LANGUAGE_MIGRATED = "platform_language_migrated"

internal fun appLanguageChoice(context: Context): String {
    val prefs = context.getSharedPreferences(PreferencesStore.PREFS_NAME, Context.MODE_PRIVATE)
    if (Build.VERSION.SDK_INT >= 33) {
        val locales = context.getSystemService(LocaleManager::class.java).applicationLocales
        if (!locales.isEmpty || prefs.getBoolean(PLATFORM_LANGUAGE_MIGRATED, false)) return locales.toLanguageTags()
    }
    return prefs.getString(PreferencesStore.KEY_LANGUAGE, "").orEmpty()
}

internal fun migrateAppLanguage(context: Context) {
    if (Build.VERSION.SDK_INT < 33) return
    val prefs = context.getSharedPreferences(PreferencesStore.PREFS_NAME, Context.MODE_PRIVATE)
    if (prefs.getBoolean(PLATFORM_LANGUAGE_MIGRATED, false)) return
    val choice = appLanguageChoice(context)
    prefs.edit().putBoolean(PLATFORM_LANGUAGE_MIGRATED, true).apply()
    setPlatformLanguage(context, choice)
}

internal fun setPlatformLanguage(context: Context, choice: String) {
    if (Build.VERSION.SDK_INT < 33) return
    val manager = context.getSystemService(LocaleManager::class.java)
    val locales = LocaleList.forLanguageTags(choice)
    if (manager.applicationLocales != locales) manager.applicationLocales = locales
}

internal fun resolveAppLocale(choice: String, system: LocaleList): Locale {
    val candidates = if (choice.isBlank()) system else LocaleList.forLanguageTags(choice)
    return (0 until candidates.size()).asSequence().map { candidates[it] }
        .firstOrNull { it.language in supportedLanguages } ?: Locale.ENGLISH
}

internal fun localizedContext(base: Context): Context {
    val system = if (Build.VERSION.SDK_INT >= 33) {
        base.getSystemService(LocaleManager::class.java).systemLocales
    } else Resources.getSystem().configuration.locales
    val configuration = Configuration()
    configuration.setLocale(resolveAppLocale(appLanguageChoice(base), system))
    return base.createConfigurationContext(configuration)
}
