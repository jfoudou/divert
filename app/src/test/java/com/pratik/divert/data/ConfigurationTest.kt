package com.pratik.divert.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ConfigurationTest {
    private val saved = Configuration(
        "123", 720, 1020, 570, setOf(2, 3), 1020, setOf(4, 5),
        -1, "*21*{number}#", "##21#", "*#21#"
    )

    @Test
    fun enablingOnlyPromptsForRelevantDraftChanges() {
        val draft = saved.copy(autoOffTime = 1080)
        assertTrue(requiresConfigurationSave(EnableAction.AUTO_OFF, saved, draft, false))
        assertFalse(requiresConfigurationSave(EnableAction.AUTO_ON, saved, draft, false))
        assertFalse(requiresConfigurationSave(EnableAction.UNLOCK, saved, draft, false))
    }

    @Test
    fun enablingForwardingAndSchedulesChecksSharedSettings() {
        val numberDraft = saved.copy(number = "456")
        assertTrue(requiresConfigurationSave(EnableAction.FORWARDING, saved, numberDraft, false))
        assertTrue(requiresConfigurationSave(EnableAction.AUTO_ON, saved, numberDraft, false))
        assertFalse(requiresConfigurationSave(EnableAction.AUTO_OFF, saved, numberDraft, false))
        val simDraft = saved.copy(subscriptionId = 12)
        assertTrue(requiresConfigurationSave(EnableAction.AUTO_ON, saved, simDraft, false))
        assertTrue(requiresConfigurationSave(EnableAction.AUTO_OFF, saved, simDraft, false))
        assertTrue(requiresConfigurationSave(EnableAction.UNLOCK, saved, simDraft, false))
    }

    @Test
    fun customCodeDraftsOnlyAffectFunctionsWhenCustomCodesAreEnabled() {
        val draft = saved.copy(deactivateCode = "##002#")
        assertFalse(requiresConfigurationSave(EnableAction.AUTO_OFF, saved, draft, false))
        assertTrue(requiresConfigurationSave(EnableAction.AUTO_OFF, saved, draft, true))
        assertTrue(requiresConfigurationSave(EnableAction.UNLOCK, saved, draft, true))
        assertTrue(requiresConfigurationSave(EnableAction.CUSTOM_CODES, saved, draft, false))
        assertFalse(requiresConfigurationSave(EnableAction.AUTO_ON, saved, draft, true))
    }

    @Test
    fun weekdayChangesRequireSavingBeforeEnablingTheirSchedule() {
        assertTrue(requiresConfigurationSave(
            EnableAction.AUTO_ON, saved, saved.copy(autoOnDays = emptySet()), false
        ))
        assertTrue(requiresConfigurationSave(
            EnableAction.AUTO_OFF, saved, saved.copy(autoOffDays = setOf(7)), false
        ))
    }
}
