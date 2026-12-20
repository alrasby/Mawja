package com.mawja.player.data

import android.content.Context
import android.telephony.TelephonyManager
import java.util.Locale

/** Country hints only. No location providers or runtime permissions are used. */
internal fun deviceCountryHints(context: Context): List<String> {
    val phone = context.getSystemService(TelephonyManager::class.java)
    val locales = android.content.res.Resources.getSystem().configuration.locales
    return listOf(
        runCatching { phone?.networkCountryIso }.getOrNull().orEmpty(),
        runCatching { phone?.simCountryIso }.getOrNull().orEmpty(),
    ) + (0 until locales.size()).map { locales[it].country }
}

internal fun resolveRadioCountry(manual: String?, hints: List<String>): String? =
    (listOfNotNull(manual) + hints)
        .map { it.trim().uppercase(Locale.ROOT) }
        .firstOrNull { it in com.mawja.player.data.radio.radioCountryCodes }
