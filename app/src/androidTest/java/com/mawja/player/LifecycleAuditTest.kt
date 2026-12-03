package com.mawja.player

import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.lang.ref.WeakReference
import java.lang.ref.ReferenceQueue
import java.lang.ref.Reference
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LifecycleAuditTest {
    @Test fun destroyedActivitiesAreReclaimedAndUiPollingStops() {
        val references = mutableListOf<WeakReference<MainActivity>>()
        val queue = ReferenceQueue<MainActivity>()
        repeat(6) {
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                scenario.onActivity { activity -> references += WeakReference(activity, queue) }
                scenario.moveToState(Lifecycle.State.CREATED)
                InstrumentationRegistry.getInstrumentation().runOnMainSync {
                    val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as MawjaApp
                    val field = app.container.player.javaClass.getDeclaredField("pollJob").apply { isAccessible = true }
                    assertNull("Position polling survived onStop", field.get(app.container.player))
                }
                scenario.moveToState(Lifecycle.State.RESUMED)
            }
        }
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
        val deadline = android.os.SystemClock.elapsedRealtime() + 12_000L
        // Never dereference targets between GCs: ART can retain a temporary get()
        // result in a live interpreter register, contaminating the experiment.
        val collected = mutableSetOf<Reference<out MainActivity>>()
        while (collected.size < references.size && android.os.SystemClock.elapsedRealtime() < deadline) {
            System.gc(); System.runFinalization(); Thread.sleep(200)
            var reference = queue.poll()
            while (reference != null) { collected += reference; reference = queue.poll() }
        }
        val retained = references.mapIndexedNotNull { index, ref -> if (ref !in collected) index else null }
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        java.io.File(context.filesDir, "lifecycle-retained.txt").writeText("retained=$retained / ${references.size}")
        if (retained.isNotEmpty()) android.os.Debug.dumpHprofData(java.io.File(context.filesDir, "lifecycle.hprof").absolutePath)
        assertTrue("Destroyed MainActivity retained after GC: $retained", retained.isEmpty())
    }
}
