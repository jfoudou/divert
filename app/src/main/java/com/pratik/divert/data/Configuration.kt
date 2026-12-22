package com.pratik.divert.data

data class Configuration(
    val number: String,
    val windowStart: Int,
    val windowEnd: Int,
    val autoOnTime: Int,
    val autoOnDays: Set<Int>,
    val autoOffTime: Int,
    val autoOffDays: Set<Int>,
    val subscriptionId: Int,
    val activateTemplate: String,
    val deactivateCode: String,
    val interrogateCode: String
)

enum class EnableAction { FORWARDING, AUTO_ON, AUTO_OFF, UNLOCK, CUSTOM_CODES }

fun requiresConfigurationSave(
    action: EnableAction,
    saved: Configuration,
    draft: Configuration,
    customCodesEnabled: Boolean
): Boolean {
    val simChanged = saved.subscriptionId != draft.subscriptionId
    val activateChanged = customCodesEnabled && saved.activateTemplate != draft.activateTemplate
    val deactivateChanged = customCodesEnabled && saved.deactivateCode != draft.deactivateCode
    return when (action) {
        EnableAction.FORWARDING ->
            saved.number != draft.number || simChanged || activateChanged
        EnableAction.AUTO_ON ->
            saved.number != draft.number || simChanged || activateChanged ||
                saved.autoOnTime != draft.autoOnTime || saved.autoOnDays != draft.autoOnDays
        EnableAction.AUTO_OFF ->
            simChanged || deactivateChanged ||
                saved.autoOffTime != draft.autoOffTime || saved.autoOffDays != draft.autoOffDays
        EnableAction.UNLOCK ->
            simChanged || deactivateChanged ||
                saved.windowStart != draft.windowStart || saved.windowEnd != draft.windowEnd
        EnableAction.CUSTOM_CODES ->
            saved.activateTemplate != draft.activateTemplate ||
                saved.deactivateCode != draft.deactivateCode ||
                saved.interrogateCode != draft.interrogateCode
    }
}
