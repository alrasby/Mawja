package com.mawja.player.security

import java.net.URI
import java.util.Locale

internal object PlayerWebPolicy {
    private val navigationHosts = setOf("mawjaplay-bumwjcee.manus.space", "youtube.com", "www.youtube.com", "youtube-nocookie.com", "www.youtube-nocookie.com")
    fun allowsNavigation(value: String): Boolean = runCatching {
        val uri = URI(value)
        uri.scheme == "https" && uri.host?.lowercase(Locale.ROOT) in navigationHosts &&
            uri.rawUserInfo == null && uri.port in setOf(-1, 443)
    }.getOrDefault(false)

    /** Block hosting/editor telemetry only. YouTube playback, ads and APIs are unchanged. */
    fun isHostingTelemetry(value: String): Boolean = runCatching {
        val uri = URI(value)
        val host = uri.host?.lowercase(Locale.ROOT).orEmpty()
        host == "manus-analytics.com" || host.endsWith(".manus-analytics.com") ||
            host == "plausible.io" || host.endsWith(".plausible.io") ||
            (host == "files.manuscdn.com" && uri.path.orEmpty().startsWith("/manus-space-dispatcher/")) ||
            (host == "api.manus.im" && uri.path.orEmpty().startsWith("/api/user_behavior/"))
    }.getOrDefault(false)
}

internal fun isStationUrl(value: String): Boolean = value.length <= 4096 && runCatching {
    val uri = URI(value.trim())
    uri.scheme.equals("https", true) && !uri.host.isNullOrBlank() && uri.rawUserInfo == null && uri.rawFragment == null
}.getOrDefault(false)
