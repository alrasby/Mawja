package com.mawja.player.data.radio

import android.Manifest
import android.location.Criteria
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.mawja.player.MainActivity
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.abs

@RunWith(AndroidJUnit4::class)
class RadioLocationTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext

    @Suppress("DEPRECATION")
    @Test(timeout = 60_000)
    fun approximateAndroidLocationIdentifiesOman() = runBlocking {
        assertNull(readRadioLocation(context))
        instrumentation.uiAutomation.grantRuntimePermission(
            context.packageName, Manifest.permission.ACCESS_COARSE_LOCATION,
        )
        val provider = LocationManager.NETWORK_PROVIDER
        val manager = context.getSystemService(LocationManager::class.java)
        val repository = RadioRepository(context, OkHttpClient())
        val scenario = ActivityScenario.launch(MainActivity::class.java)
        try {
            manager.addTestProvider(
                provider, false, false, false, false, false, false, false,
                Criteria.POWER_LOW, Criteria.ACCURACY_COARSE,
            )
            try {
                manager.setTestProviderEnabled(provider, true)
                val lat = 23.50
                val lon = 58.37
                manager.setTestProviderLocation(provider, Location(provider).apply {
                    latitude = lat
                    longitude = lon
                    accuracy = 20f
                    time = System.currentTimeMillis()
                    elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
                    if (Build.VERSION.SDK_INT < 30) {
                        // Android 10 exposes only the non-GPS fix to coarse-only clients.
                        val coarseFix = Location(this)
                        extras = Bundle().apply { putParcelable("noGPSLocation", coarseFix) }
                    }
                })
                val location = withTimeout(20_000) {
                    var fix: Location?
                    do {
                        fix = readRadioLocation(context)?.takeIf {
                            abs(it.latitude - lat) < 0.12 && abs(it.longitude - lon) < 0.12
                        }
                        if (fix == null) delay(250)
                    } while (fix == null)
                    checkNotNull(fix)
                }
                assertEquals("OM", repository.countryCodeFor(location.latitude, location.longitude))
                println("RADIO_LOCATION coarse provider=$provider country=OM")
            } finally {
                manager.removeTestProvider(provider)
            }
        } finally {
            scenario.close()
        }
    }

    @Test
    fun offlineBoundariesAndDirectoryFallbackKeepCountryScope() = runBlocking {
        val map = context.assets.open("radio/country-boundaries.bin").use(::RadioCountryBoundaries)
        assertEquals("OM", map.countryAt(17.02, 54.09))
        assertEquals("BH", map.countryAt(26.19, 50.55))
        assertEquals("GB", map.countryAt(51.50, -0.12))
        assertEquals("JP", map.countryAt(35.68, 139.76))
        assertEquals("XK", map.countryAt(42.66, 21.16))
        assertNull(map.countryAt(0.0, -30.0))
        assertNull(map.countryAt(Double.NaN, 0.0))

        val hosts = mutableListOf<String>()
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            hosts += request.url.host
            val success = request.url.host == "at1.api.radio-browser.info"
            val json = """
                [{"stationuuid":"qa-far","name":"Far","countrycode":"NZ","lastcheckok":1,"url":"https://example.org/far","geo_lat":-45.87,"geo_long":170.50},
                 {"stationuuid":"qa-outside","name":"Outside","countrycode":"AU","lastcheckok":1,"url":"https://example.org/outside","geo_lat":-36.85,"geo_long":174.76},
                 {"stationuuid":"qa-near","name":"Near","countrycode":"NZ","lastcheckok":1,"url":"https://example.org/near","geo_lat":-36.85,"geo_long":174.76},
                 {"stationuuid":"qa-unknown","name":"Unknown","countrycode":"NZ","lastcheckok":1,"url":"https://example.org/unknown"}]
            """.trimIndent()
            Response.Builder().request(request).protocol(Protocol.HTTP_1_1)
                .code(if (success) 200 else 503).message("Test response")
                .body((if (success) json else "").toResponseBody()).build()
        }.build()
        val repository = RadioRepository(context, client)
        val local = repository.stations(RadioFilters.local, -36.85, 174.76, "NZ")
        assertEquals(listOf("Near", "Far", "Unknown"), local.map { it.title })
        assertEquals(
            listOf("de1.api.radio-browser.info", "nl1.api.radio-browser.info", "at1.api.radio-browser.info"),
            hosts.toList(),
        )
        assertTrue(repository.countries().any { it.iso_3166_1 == "OM" })
        val world = repository.stations(RadioFilters.world, countryCode = "NZ")
        assertEquals(setOf("Near", "Far", "Unknown"), world.map { it.title }.toSet())
        assertNotNull(repository.stations(RadioFilters.local, countryCode = "OM")
            .firstOrNull { it.title == "Hala FM" })
    }
}
