package com.mawja.player.security

import org.junit.Assert.*
import org.junit.Test

class PlayerWebPolicyTest {
    @Test fun rejectsNavigationAbuse() {
        for (url in listOf("javascript:alert(1)", "file:///etc/passwd", "https://youtube.com.attacker.test/", "https://user@youtube.com/", "https://youtube.com:444/", "http://youtube.com/")) {
            assertFalse(url, PlayerWebPolicy.allowsNavigation(url))
        }
        assertTrue(PlayerWebPolicy.allowsNavigation("https://www.youtube.com/embed/abcdefghijk"))
    }
    @Test fun blocksHostingAnalyticsWithoutBlockingYoutube() {
        for (url in listOf("https://manus-analytics.com/script.js", "https://plausible.io/api/event", "https://files.manuscdn.com/manus-space-dispatcher/editor.js", "https://api.manus.im/api/user_behavior/batch_create_event_v2")) assertTrue(url, PlayerWebPolicy.isHostingTelemetry(url))
        for (url in listOf("https://www.youtube.com/api/stats/qoe", "https://googleads.g.doubleclick.net/pagead/ads", "https://files.manuscdn.com/video.jpg", "https://manus-analytics.com.attacker.test/script.js")) assertFalse(url, PlayerWebPolicy.isHostingTelemetry(url))
    }
    @Test fun validatesStationInputs() {
        assertTrue(isStationUrl("https://radio.example.org/live?token=abc"))
        for (url in listOf("https://", "https://user:pass@radio.test/live", "file:///etc/passwd", "javascript:1", "https://radio.test/" + "a".repeat(4096))) assertFalse(url, isStationUrl(url))
    }
}
