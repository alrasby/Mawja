package com.mawja.player.data.radio

import android.content.Context
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.mawja.player.data.resolveRadioCountry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RadioLocationTest {
    @Test
    @Suppress("DEPRECATION")
    fun releaseDoesNotRequestLocation() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val permissions = context.packageManager
            .getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
            .requestedPermissions.orEmpty()
        assertFalse(permissions.any { it.endsWith("_LOCATION") })
    }

    @Test
    fun manualCountryTakesPrecedenceOverDeviceHints() {
        assertEquals("OM", resolveRadioCountry("om", listOf("US", "GB")))
        assertEquals("GB", resolveRadioCountry(null, listOf("", "gb", "US")))
        assertNull(resolveRadioCountry(null, listOf("", "001")))
    }
}
