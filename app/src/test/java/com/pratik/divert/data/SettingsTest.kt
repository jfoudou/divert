package com.pratik.divert.data

import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class SettingsTest {
    @Test
    fun customCodesMigrateAndRemainSavedWhileDefaultsAreActive() {
        val context: Context = RuntimeEnvironment.getApplication()
        val prefs = context.getSharedPreferences("divert_prefs", Context.MODE_PRIVATE)
        prefs.edit().clear().apply()
        val settings = Settings.get(context)
        assertFalse(settings.customCodesEnabled)
        settings.saveConfiguration(settings.configuration().copy(number = "123"))
        assertFalse(settings.customCodesEnabled)
        assertEquals("*21*123#", settings.activateCode())

        prefs.edit().clear().apply()
        prefs.edit().putString("activate", "*61*{number}#")
            .putString("deactivate", "##002#").putString("interrogate", "*#61#").apply()
        settings.forwardingNumber = "123"
        assertTrue(settings.customCodesEnabled)
        assertEquals("*61*123#", settings.activateCode())
        assertEquals("##002#", settings.effectiveDeactivateCode)
        assertEquals("*#61#", settings.effectiveInterrogateCode)

        settings.customCodesEnabled = false
        assertEquals("*21*123#", settings.activateCode())
        assertEquals(Settings.DEFAULT_DEACTIVATE, settings.effectiveDeactivateCode)
        assertEquals(Settings.DEFAULT_INTERROGATE, settings.effectiveInterrogateCode)
        val draft = settings.configuration().copy(autoOffTime = 600, deactivateCode = "##004#")
        assertEquals("##002#", settings.deactivateCode)
        settings.saveConfiguration(draft)
        assertFalse(settings.customCodesEnabled)
        assertEquals("##004#", settings.deactivateCode)
        assertEquals(600, settings.autoOffTime)

        settings.customCodesEnabled = true
        assertEquals("*61*123#", settings.activateCode())
        assertEquals("##004#", settings.effectiveDeactivateCode)
        assertEquals("*#61#", settings.effectiveInterrogateCode)
    }
}
