package com.mawja.player

import android.content.Context
import android.content.res.Configuration
import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.mawja.player.data.PreferencesStore
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import com.mawja.player.data.ThemeMode
import com.mawja.player.ui.MawjaTheme
import com.mawja.player.ui.screens.HomeHero
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger

@RunWith(AndroidJUnit4::class)
class HomeHeroRegressionTest {
    @Test fun compactHeroKeepsControlsAccessibleInBothLanguagesAndThemes() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = ApplicationProvider.getApplicationContext<Context>()
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            for (language in listOf("en", "ar")) for (mode in listOf(ThemeMode.LIGHT, ThemeMode.DARK)) {
                val clicks = AtomicInteger()
                val configuration = Configuration(context.resources.configuration).apply {
                    setLocale(Locale.forLanguageTag(language))
                    setLayoutDirection(Locale.forLanguageTag(language))
                }
                val localized = context.createConfigurationContext(configuration)
                val search = localized.getString(R.string.search)
                val settings = localized.getString(R.string.settings)
                val all = localized.getString(R.string.tab_device)
                val preferences = PreferencesStore(context).apply {
                    setHomeDeviceEnabled(true); setAudiusEnabled(true); setYoutubeEnabled(true)
                }
                scenario.onActivity { activity ->
                    activity.setContent {
                        MawjaTheme(mode) {
                            val density = LocalDensity.current
                            CompositionLocalProvider(
                                LocalContext provides localized,
                                androidx.compose.ui.platform.LocalConfiguration provides configuration,
                                LocalLayoutDirection provides if (language == "ar") LayoutDirection.Rtl else LayoutDirection.Ltr,
                                LocalDensity provides Density(density.density, 1.3f),
                            ) {
                                Box(Modifier.width(320.dp)) {
                                    val device by preferences.homeDeviceEnabled.collectAsStateWithLifecycle()
                                    val audius by preferences.audiusEnabled.collectAsStateWithLifecycle()
                                    val youtube by preferences.youtubeEnabled.collectAsStateWithLifecycle()
                                    HomeHero(device, audius, youtube,
                                        { preferences.setHomeDeviceEnabled(!preferences.homeDeviceEnabled.value); clicks.incrementAndGet() },
                                        { preferences.setAudiusEnabled(!preferences.audiusEnabled.value); clicks.incrementAndGet() },
                                        { preferences.setYoutubeEnabled(!preferences.youtubeEnabled.value); clicks.incrementAndGet() },
                                        { clicks.incrementAndGet() }, { clicks.incrementAndGet() }, { clicks.incrementAndGet() })
                                }
                            }
                        }
                    }
                }
                fun descendants(node: AccessibilityNodeInfo?): List<AccessibilityNodeInfo> =
                    if (node == null) emptyList() else listOf(node) + (0 until node.childCount).flatMap { descendants(node.getChild(it)) }
                fun find(label: String): AccessibilityNodeInfo {
                    val deadline = android.os.SystemClock.uptimeMillis() + 5000
                    while (android.os.SystemClock.uptimeMillis() < deadline) {
                        instrumentation.waitForIdleSync()
                        descendants(instrumentation.uiAutomation.rootInActiveWindow).firstOrNull {
                            it.text?.toString() == label || it.contentDescription?.toString() == label
                        }?.let { return it }
                        Thread.sleep(50)
                    }
                    throw AssertionError("Missing hero control: $label")
                }
                fun bounds(label: String) = Rect().also { find(label).getBoundsInScreen(it) }
                val searchBounds = bounds(search)
                val settingsBounds = bounds(settings)
                val allBounds = bounds(all)
                val audiusBounds = bounds(localized.getString(R.string.source_audius))
                val youtubeBounds = bounds(localized.getString(R.string.source_youtube))
                assertTrue(searchBounds.centerX() < settingsBounds.centerX())
                assertEquals(searchBounds.centerY(), settingsBounds.centerY())
                assertTrue(settingsBounds.bottom <= allBounds.top)
                assertEquals(allBounds.centerY(), audiusBounds.centerY())
                assertEquals(audiusBounds.centerY(), youtubeBounds.centerY())
                assertTrue(allBounds.right <= audiusBounds.left)
                assertTrue(audiusBounds.right <= youtubeBounds.left)
                assertTrue(descendants(instrumentation.uiAutomation.rootInActiveWindow).none {
                    it.text?.toString() == localized.getString(R.string.discover_more)
                })
                assertTrue(youtubeBounds.right <= context.resources.displayMetrics.widthPixels)
                fun tap(label: String) {
                    val b = bounds(label)
                    val expected = clicks.get()
                    instrumentation.uiAutomation.executeShellCommand("input tap ${b.centerX()} ${b.centerY()}").close()
                    val deadline = android.os.SystemClock.uptimeMillis() + 2000
                    while (clicks.get() == expected && android.os.SystemClock.uptimeMillis() < deadline) Thread.sleep(30)
                    assertEquals(expected + 1, clicks.get())
                    Thread.sleep(100)
                    instrumentation.waitForIdleSync()
                }
                val labels = listOf(all, localized.getString(R.string.source_audius), localized.getString(R.string.source_youtube))
                fun checked(label: String): Boolean {
                    var node = find(label)
                    while (!node.isCheckable && node.parent != null) node = node.parent
                    assertTrue("Independent switch semantics", node.isCheckable)
                    node.refresh()
                    if (android.os.Build.VERSION.SDK_INT >= 36) {
                        return node.checked == AccessibilityNodeInfo.CHECKED_STATE_TRUE
                    }
                    @Suppress("DEPRECATION")
                    return node.isChecked
                }
                fun assertStates(expected: List<Boolean>) {
                    val deadline = android.os.SystemClock.uptimeMillis() + 5000
                    var actual = labels.map(::checked)
                    while (actual != expected && android.os.SystemClock.uptimeMillis() < deadline) {
                        Thread.sleep(100)
                        actual = labels.map(::checked)
                    }
                    assertEquals("Rendered switches must follow saved preferences: $language/$mode", expected, actual)
                }
                assertStates(listOf(true, true, true))
                // Press feedback must not paint the invisible 48dp touch margin.
                run {
                    var node = find(all)
                    while (!node.isCheckable && node.parent != null) node = node.parent
                    val rect = Rect().also { node.getBoundsInScreen(it) }
                    val density = context.resources.displayMetrics.density
                    val inset = (2 * density).toInt().coerceAtLeast(1)
                    instrumentation.waitForIdleSync()
                    Thread.sleep(400) // setContent/theme may be composed before its first frame is drawn.
                    val before = requireNotNull(instrumentation.uiAutomation.takeScreenshot())
                    val downTime = android.os.SystemClock.uptimeMillis()
                    fun event(action: Int) = android.view.MotionEvent.obtain(downTime,
                        android.os.SystemClock.uptimeMillis(), action, rect.exactCenterX(), rect.exactCenterY(), 0)
                    val down = event(android.view.MotionEvent.ACTION_DOWN)
                    instrumentation.uiAutomation.injectInputEvent(down, true); down.recycle()
                    try {
                        Thread.sleep(180)
                        val pressed = requireNotNull(instrumentation.uiAutomation.takeScreenshot())
                        for (x in listOf(rect.left + inset, rect.centerX(), rect.right - inset)) {
                            for (y in listOf(rect.top + inset, rect.bottom - inset)) {
                                assertEquals("Ripple escaped visible source button", before.getPixel(x, y), pressed.getPixel(x, y))
                            }
                        }
                        pressed.recycle()
                    } finally {
                        val cancel = event(android.view.MotionEvent.ACTION_CANCEL)
                        instrumentation.uiAutomation.injectInputEvent(cancel, true); cancel.recycle()
                        before.recycle()
                    }
                }

                labels.forEachIndexed { index, label ->
                    tap(label)
                    val expected = (0 until 3).map { it > index }
                    assertEquals("Saved values", expected, listOf(preferences.homeDeviceEnabled.value,
                        preferences.audiusEnabled.value, preferences.youtubeEnabled.value))
                    assertStates(expected)
                }
                val restored = PreferencesStore(context)
                assertFalse(restored.homeDeviceEnabled.value)
                assertFalse(restored.audiusEnabled.value)
                assertFalse(restored.youtubeEnabled.value)
                labels.forEach(::tap)
                assertStates(listOf(true, true, true))
                for (label in listOf(search, settings, localized.getString(R.string.discover_more))) tap(label)
                assertEquals("Every control must respond: $language/$mode", 9, clicks.get())
                Thread.sleep(350) // Capture after the last touch ripple settles.
                val screenshot = requireNotNull(instrumentation.uiAutomation.takeScreenshot())
                File(context.filesDir, "home-hero-$language-${mode.name.lowercase()}.png").outputStream().use {
                    screenshot.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
                }
                screenshot.recycle()
            }
        }
    }
}
