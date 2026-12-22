@file:OptIn(ExperimentalMaterial3Api::class)

package com.pratik.divert.ui

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.pratik.divert.alarm.AlarmScheduler
import com.pratik.divert.data.Configuration
import com.pratik.divert.data.EnableAction
import com.pratik.divert.data.EventLog
import com.pratik.divert.data.Settings
import com.pratik.divert.data.requiresConfigurationSave
import com.pratik.divert.service.ServiceControl
import com.pratik.divert.telephony.ForwardingController
import com.pratik.divert.telephony.SimOption
import com.pratik.divert.telephony.Telephony
import com.pratik.divert.widget.DivertWidget
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.time.format.DateTimeFormatter

private val TIME_FMT = DateTimeFormatter.ofPattern("h:mm a")
private fun fmt(minutes: Int): String =
    LocalTime.of((minutes / 60) % 24, minutes % 60).format(TIME_FMT)

private val WEEKDAYS = listOf(
    "Mon" to 2, "Tue" to 3, "Wed" to 4, "Thu" to 5, "Fri" to 6, "Sat" to 7, "Sun" to 1
)

private fun daysSummary(days: Set<Int>): String =
    WEEKDAYS.filter { it.second in days }.joinToString(", ") { it.first }
        .ifEmpty { "No days selected" }

private val configurationSaver = listSaver<Configuration, Any>(
    save = {
        listOf(
            it.number, it.windowStart, it.windowEnd, it.autoOnTime, ArrayList(it.autoOnDays),
            it.autoOffTime, ArrayList(it.autoOffDays), it.subscriptionId,
            it.activateTemplate, it.deactivateCode, it.interrogateCode
        )
    },
    restore = {
        @Suppress("UNCHECKED_CAST")
        Configuration(
            it[0] as String, it[1] as Int, it[2] as Int, it[3] as Int,
            (it[4] as ArrayList<Int>).toSet(), it[5] as Int,
            (it[6] as ArrayList<Int>).toSet(), it[7] as Int,
            it[8] as String, it[9] as String, it[10] as String
        )
    }
)

@Composable
fun DivertScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings = remember { Settings.get(context) }
    val snackbar = remember { SnackbarHostState() }
    var saved by remember { mutableStateOf(settings.configuration()) }
    var draft by rememberSaveable(stateSaver = configurationSaver) {
        mutableStateOf(settings.configuration())
    }
    val dirty = draft != saved

    var active by remember { mutableStateOf(settings.isForwardingActive) }
    var forwardingBusy by remember { mutableStateOf(false) }
    var autoOn by remember { mutableStateOf(settings.autoOnEnabled) }
    var autoOff by remember { mutableStateOf(settings.autoOffScheduledEnabled) }
    var unlock by remember { mutableStateOf(settings.autoOffOnUnlock) }
    var customCodes by remember { mutableStateOf(settings.customCodesEnabled) }
    var numberExpanded by rememberSaveable { mutableStateOf(false) }
    var onExpanded by rememberSaveable { mutableStateOf(false) }
    var offExpanded by rememberSaveable { mutableStateOf(false) }
    var unlockExpanded by rememberSaveable { mutableStateOf(false) }
    var simExpanded by rememberSaveable { mutableStateOf(false) }
    var codesExpanded by rememberSaveable { mutableStateOf(false) }
    var diagnosticsExpanded by rememberSaveable { mutableStateOf(false) }
    var pendingEnable by remember { mutableStateOf<EnableAction?>(null) }
    var hasPhone by remember { mutableStateOf(Telephony.hasPhonePermission(context)) }
    var sims by remember { mutableStateOf(Telephony.simOptions(context)) }
    var refreshKey by remember { mutableIntStateOf(0) }
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                active = settings.isForwardingActive
                hasPhone = Telephony.hasPhonePermission(context)
                refreshKey++
                kotlinx.coroutines.delay(2000)
            }
        }
    }

    val perms = remember {
        buildList {
            add(Manifest.permission.CALL_PHONE)
            add(Manifest.permission.READ_PHONE_STATE)
            if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
        }.toTypedArray()
    }
    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        hasPhone = Telephony.hasPhonePermission(context)
        sims = Telephony.simOptions(context)
    }

    fun snack(message: String) {
        scope.launch { snackbar.showSnackbar(message) }
    }

    fun applyAutomation() {
        AlarmScheduler.scheduleAll(context)
        if (settings.autoOffOnUnlock && settings.isWithinWindow()) ServiceControl.start(context)
        else ServiceControl.stop(context)
    }

    fun save(requireCustomCodes: Boolean = customCodes): Boolean {
        if (requireCustomCodes && listOf(
                draft.activateTemplate, draft.deactivateCode, draft.interrogateCode
            ).any { it.isBlank() }
        ) {
            codesExpanded = true
            snack("Custom carrier codes cannot be blank.")
            return false
        }
        settings.saveConfiguration(draft)
        saved = settings.configuration()
        draft = saved
        applyAutomation()
        DivertWidget.refresh(context)
        snack("Settings saved and applied")
        return true
    }

    fun toggleForwarding() {
        if (!hasPhone) {
            permLauncher.launch(perms)
            return
        }
        forwardingBusy = true
        ForwardingController.toggle(context) { _, message ->
            active = settings.isForwardingActive
            forwardingBusy = false
            DivertWidget.refresh(context)
            snack(message)
        }
    }

    fun enable(action: EnableAction) {
        when (action) {
            EnableAction.FORWARDING -> toggleForwarding()
            EnableAction.AUTO_ON -> {
                if (settings.forwardingNumber.isBlank()) {
                    numberExpanded = true
                    snack("Set and save a forwarding number first.")
                    return
                }
                settings.autoOnEnabled = true
                autoOn = true
                onExpanded = true
                AlarmScheduler.scheduleAll(context)
            }
            EnableAction.AUTO_OFF -> {
                settings.autoOffScheduledEnabled = true
                autoOff = true
                offExpanded = true
                AlarmScheduler.scheduleAll(context)
            }
            EnableAction.UNLOCK -> {
                settings.autoOffOnUnlock = true
                unlock = true
                unlockExpanded = true
                applyAutomation()
            }
            EnableAction.CUSTOM_CODES -> {
                if (listOf(saved.activateTemplate, saved.deactivateCode, saved.interrogateCode)
                        .any { it.isBlank() }) {
                    codesExpanded = true
                    snack("Enter and save all custom carrier codes first.")
                    return
                }
                settings.customCodesEnabled = true
                customCodes = true
                codesExpanded = true
            }
        }
    }

    fun requestEnable(action: EnableAction) {
        if (requiresConfigurationSave(action, saved, draft, customCodes)) {
            pendingEnable = action
        } else {
            enable(action)
        }
    }

    if (pendingEnable != null) {
        AlertDialog(
            onDismissRequest = { pendingEnable = null },
            title = { Text("Save changes first?") },
            text = { Text("This function needs your edited settings. Save and apply all pending changes before enabling it?") },
            confirmButton = {
                TextButton(onClick = {
                    val action = pendingEnable
                    pendingEnable = null
                    if (action != null && save(customCodes || action == EnableAction.CUSTOM_CODES)) enable(action)
                }) { Text("Save & enable") }
            },
            dismissButton = {
                TextButton(onClick = { pendingEnable = null }) { Text("Cancel") }
            }
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            Column(
                Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)
                    .navigationBarsPadding().imePadding()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                if (dirty) {
                    Text("Unsaved changes", color = MaterialTheme.colorScheme.primary, fontSize = 12.sp)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            if (!hasPhone) permLauncher.launch(perms)
                            else queryStatus(context) { snack(it) }
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("Check Status", maxLines = 1) }
                    Button(onClick = { save() }, enabled = dirty, modifier = Modifier.weight(1f)) {
                        Text("Save & Apply", maxLines = 1)
                    }
                }
            }
        }
    ) { inner ->
        Column(
            Modifier.padding(inner).verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Text("Divert", fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Text("Call-forwarding autopilot", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (!hasPhone) PermissionBanner { permLauncher.launch(perms) }

            Card(colors = CardDefaults.cardColors(
                containerColor = if (active) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surface
            )) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionIcon(Icons.Default.Call)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Call forwarding", fontWeight = FontWeight.SemiBold)
                        Caption(if (active) "ON · ${saved.number.ifBlank { "Number not set" }}"
                            else "OFF · ${saved.number.ifBlank { "Number not set" }}")
                    }
                    Switch(
                        checked = active,
                        enabled = !forwardingBusy,
                        modifier = Modifier.semantics { contentDescription = "Call forwarding" },
                        onCheckedChange = { if (it) requestEnable(EnableAction.FORWARDING) else toggleForwarding() }
                    )
                }
            }

            CompactSection(
                icon = Icons.Default.AccountCircle,
                title = "Forwarding number",
                summary = draft.number.ifBlank { "Not set" } + if (draft.number != saved.number) " (unsaved)" else "",
                expanded = numberExpanded,
                onExpand = { numberExpanded = !numberExpanded }
            ) {
                OutlinedTextField(
                    value = draft.number,
                    onValueChange = { value -> draft = draft.copy(number = value.filter { it.isDigit() || it == '+' }) },
                    singleLine = true,
                    label = { Text("Forwarding number") },
                    placeholder = { Text("e.g. office landline") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            CompactSection(
                icon = Icons.Default.DateRange,
                title = "Auto-enable on schedule",
                summary = if (!autoOn) "Function not enabled"
                    else "${fmt(draft.autoOnTime)} · ${daysSummary(draft.autoOnDays)}" +
                        if (draft.autoOnTime != saved.autoOnTime || draft.autoOnDays != saved.autoOnDays) " (unsaved)" else "",
                expanded = onExpanded, onExpand = { onExpanded = !onExpanded },
                checked = autoOn,
                onCheckedChange = {
                    if (it) requestEnable(EnableAction.AUTO_ON) else {
                        settings.autoOnEnabled = false; autoOn = false; onExpanded = false
                        AlarmScheduler.scheduleAll(context)
                    }
                }
            ) {
                ScheduleEditor(draft.autoOnTime, draft.autoOnDays, "Enable at",
                    onTime = { draft = draft.copy(autoOnTime = it) },
                    onDays = { draft = draft.copy(autoOnDays = it) })
            }

            CompactSection(
                icon = Icons.Default.DateRange,
                title = "Auto-disable on schedule",
                summary = if (!autoOff) "Function not enabled"
                    else "${fmt(draft.autoOffTime)} · ${daysSummary(draft.autoOffDays)}" +
                        if (draft.autoOffTime != saved.autoOffTime || draft.autoOffDays != saved.autoOffDays) " (unsaved)" else "",
                expanded = offExpanded, onExpand = { offExpanded = !offExpanded },
                checked = autoOff,
                onCheckedChange = {
                    if (it) requestEnable(EnableAction.AUTO_OFF) else {
                        settings.autoOffScheduledEnabled = false; autoOff = false; offExpanded = false
                        AlarmScheduler.scheduleAll(context)
                    }
                }
            ) {
                ScheduleEditor(draft.autoOffTime, draft.autoOffDays, "Disable at",
                    onTime = { draft = draft.copy(autoOffTime = it) },
                    onDays = { draft = draft.copy(autoOffDays = it) })
            }

            CompactSection(
                icon = Icons.Default.Lock,
                title = "Auto-cancel on unlock",
                summary = if (!unlock) "Function not enabled" else "${fmt(draft.windowStart)} – ${fmt(draft.windowEnd)}" +
                    if (draft.windowStart != saved.windowStart || draft.windowEnd != saved.windowEnd) " (unsaved)" else "",
                expanded = unlockExpanded, onExpand = { unlockExpanded = !unlockExpanded },
                checked = unlock,
                onCheckedChange = {
                    if (it) requestEnable(EnableAction.UNLOCK) else {
                        settings.autoOffOnUnlock = false; unlock = false; unlockExpanded = false
                        applyAutomation()
                    }
                }
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TimeField("From", draft.windowStart, Modifier.weight(1f)) { draft = draft.copy(windowStart = it) }
                    TimeField("To", draft.windowEnd, Modifier.weight(1f)) { draft = draft.copy(windowEnd = it) }
                }
            }

            CompactSection(
                icon = Icons.Default.Settings,
                title = "SIM",
                summary = (if (draft.subscriptionId < 0) "System default"
                    else sims.find { it.subscriptionId == draft.subscriptionId }?.label
                        ?: "Selected SIM unavailable") +
                    if (draft.subscriptionId != saved.subscriptionId) " (unsaved)" else "",
                expanded = simExpanded, onExpand = { simExpanded = !simExpanded }
            ) {
                SimSelector(sims, draft.subscriptionId) { draft = draft.copy(subscriptionId = it) }
                if (!Telephony.hasReadPhoneState(context)) {
                    TextButton(onClick = { permLauncher.launch(perms) }) { Text("Grant phone access") }
                }
            }

            CompactSection(
                icon = Icons.Default.Build,
                title = "Advanced (carrier codes)",
                summary = if (!customCodes) "Function not enabled" else
                    "${draft.activateTemplate} · ${draft.deactivateCode} · ${draft.interrogateCode}" +
                    if (draft.activateTemplate != saved.activateTemplate || draft.deactivateCode != saved.deactivateCode ||
                        draft.interrogateCode != saved.interrogateCode) " (unsaved)" else "",
                expanded = codesExpanded, onExpand = { codesExpanded = !codesExpanded },
                checked = customCodes,
                onCheckedChange = {
                    if (it) requestEnable(EnableAction.CUSTOM_CODES) else {
                        settings.customCodesEnabled = false; customCodes = false; codesExpanded = false
                    }
                }
            ) {
                if (!customCodes) Caption("Default codes are in use. Custom codes are retained.")
                CodeField("Activate (use {number})", draft.activateTemplate) { draft = draft.copy(activateTemplate = it) }
                CodeField("Deactivate", draft.deactivateCode) { draft = draft.copy(deactivateCode = it) }
                CodeField("Check status", draft.interrogateCode) { draft = draft.copy(interrogateCode = it) }
            }

            CompactSection(
                icon = Icons.Default.Notifications,
                title = "Reliability & activity",
                summary = "Alarms · Battery · Activity log",
                expanded = diagnosticsExpanded, onExpand = { diagnosticsExpanded = !diagnosticsExpanded }
            ) {
                DiagnosticsContent(refreshKey) { refreshKey++ }
            }
            Caption("Status reflects what this app last set. Add the widget for one-tap toggling.")
        }
    }
}

@Composable
private fun SectionIcon(icon: ImageVector) {
    Box(
        Modifier.size(36.dp).clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(21.dp))
    }
}

@Composable
private fun CompactSection(
    icon: ImageVector,
    title: String,
    summary: String,
    expanded: Boolean,
    onExpand: () -> Unit,
    checked: Boolean? = null,
    onCheckedChange: ((Boolean) -> Unit)? = null,
    content: @Composable () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SectionIcon(icon)
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f).clickable(onClick = onExpand).padding(vertical = 6.dp)) {
                    Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 2)
                    Text(summary, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                if (checked != null && onCheckedChange != null) {
                    Switch(checked = checked, onCheckedChange = onCheckedChange,
                        modifier = Modifier.semantics { contentDescription = title })
                }
                IconButton(onClick = onExpand, modifier = Modifier.size(40.dp)) {
                    Icon(
                        if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        contentDescription = if (expanded) "Collapse $title" else "Expand $title"
                    )
                }
            }
            AnimatedVisibility(visible = expanded) {
                Column(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    content()
                }
            }
        }
    }
}

@Composable
private fun ScheduleEditor(
    time: Int,
    days: Set<Int>,
    label: String,
    onTime: (Int) -> Unit,
    onDays: (Set<Int>) -> Unit
) {
    TimeField(label, time, Modifier.fillMaxWidth(), onTime)
    // Two rows keep each chip usable on narrow screens and at larger font sizes.
    WEEKDAYS.chunked(4).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            row.forEach { (name, day) ->
                FilterChip(
                    selected = day in days,
                    onClick = { onDays(if (day in days) days - day else days + day) },
                    label = { Text(name, fontSize = 12.sp) }
                )
            }
        }
    }
    if (days.isEmpty()) Caption("Select at least one day for the schedule.")
}

@Composable
private fun TimeField(label: String, minutes: Int, modifier: Modifier = Modifier, onPicked: (Int) -> Unit) {
    var show by remember { mutableStateOf(false) }
    Column(
        modifier.clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable { show = true }.padding(horizontal = 12.dp, vertical = 7.dp)
    ) {
        Caption(label)
        Text(fmt(minutes), fontWeight = FontWeight.SemiBold)
    }
    if (show) {
        val state = rememberTimePickerState(initialHour = minutes / 60, initialMinute = minutes % 60, is24Hour = false)
        AlertDialog(
            onDismissRequest = { show = false },
            title = { Text("Pick a time") },
            text = { Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { TimePicker(state = state) } },
            confirmButton = { TextButton(onClick = { show = false; onPicked(state.hour * 60 + state.minute) }) { Text("Set") } },
            dismissButton = { TextButton(onClick = { show = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun SimSelector(sims: List<SimOption>, selected: Int, onSelect: (Int) -> Unit) {
    val options = listOf(SimOption(-1, "System default")) + sims
    options.forEach { sim ->
        Row(Modifier.fillMaxWidth().clickable { onSelect(sim.subscriptionId) },
            verticalAlignment = Alignment.CenterVertically) {
            RadioButton(selected = selected == sim.subscriptionId, onClick = { onSelect(sim.subscriptionId) })
            Text(sim.label, fontSize = 14.sp)
        }
    }
}

@Composable
private fun CodeField(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(value = value, onValueChange = onChange, label = { Text(label) },
        singleLine = true, modifier = Modifier.fillMaxWidth())
}

@Composable
private fun PermissionBanner(onGrant: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text("Phone access is needed to send carrier codes.", Modifier.weight(1f), fontSize = 12.sp)
            TextButton(onClick = onGrant) { Text("Grant") }
        }
    }
}

@Composable
private fun Caption(text: String) {
    Text(text, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

private fun queryStatus(context: Context, onResult: (String) -> Unit) {
    val settings = Settings.get(context)
    val tm = Telephony.telephonyFor(context, settings.subscriptionId)
    val handler = android.os.Handler(android.os.Looper.getMainLooper())
    try {
        tm.sendUssdRequest(settings.effectiveInterrogateCode,
            object : android.telephony.TelephonyManager.UssdResponseCallback() {
                override fun onReceiveUssdResponse(t: android.telephony.TelephonyManager, request: String, response: CharSequence) =
                    onResult(response.toString().ifBlank { "No response" })

                override fun onReceiveUssdResponseFailed(t: android.telephony.TelephonyManager, request: String, failureCode: Int) =
                    onResult("Status check failed (code $failureCode)")
            }, handler)
    } catch (e: Exception) {
        onResult(e.message ?: "Status check failed")
    }
}

private val CLOCK_FMT = DateTimeFormatter.ofPattern("h:mm:ss a")
private val STAMP_FMT = DateTimeFormatter.ofPattern("EEE h:mm a")
private fun fmtClock(ts: Long): String =
    java.time.Instant.ofEpochMilli(ts).atZone(java.time.ZoneId.systemDefault()).toLocalTime().format(CLOCK_FMT)
private fun fmtStamp(ts: Long): String =
    java.time.Instant.ofEpochMilli(ts).atZone(java.time.ZoneId.systemDefault()).format(STAMP_FMT)

@Composable
private fun DiagnosticsContent(refreshKey: Int, onRefresh: () -> Unit) {
    val context = LocalContext.current
    val exactOk = remember(refreshKey) {
        if (Build.VERSION.SDK_INT >= 31)
            context.getSystemService(AlarmManager::class.java)?.canScheduleExactAlarms() == true
        else true
    }
    val batteryOk = remember(refreshKey) {
        context.getSystemService(PowerManager::class.java)?.isIgnoringBatteryOptimizations(context.packageName) == true
    }
    val nextAuto = remember(refreshKey) { AlarmScheduler.nextAutoOn(context) }
    val nextAutoOff = remember(refreshKey) { AlarmScheduler.nextAutoOff(context) }
    val entries = remember(refreshKey) { EventLog.entries(context) }

    StatusRow(exactOk, "Alarms & reminders",
        if (exactOk) "Allowed — scheduling is reliable" else "Off — scheduled alarms may not fire on time",
        if (exactOk) null else "Allow") {
        if (Build.VERSION.SDK_INT >= 31) {
            try {
                context.startActivity(Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                    Uri.parse("package:${context.packageName}")))
            } catch (e: android.content.ActivityNotFoundException) {
                EventLog.add(context, "Cannot open alarm settings: ${e.message}")
            }
        }
    }
    StatusRow(batteryOk, "Battery unrestricted",
        if (batteryOk) "Exempt — background work won't be delayed" else "Restricted — unlock & alarms may be missed",
        if (batteryOk) null else "Fix") {
        try {
            context.startActivity(Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                Uri.parse("package:${context.packageName}")))
        } catch (e: android.content.ActivityNotFoundException) {
            EventLog.add(context, "Cannot open battery settings: ${e.message}")
        }
    }
    if (nextAuto != null) Caption("Next auto-enable scheduled for ${fmtStamp(nextAuto)}")
    if (nextAutoOff != null) Caption("Next auto-disable scheduled for ${fmtStamp(nextAutoOff)}")
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("Activity log", Modifier.weight(1f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        TextButton(onClick = onRefresh) { Text("Refresh") }
        TextButton(onClick = { EventLog.clear(context); onRefresh() }) { Text("Clear") }
    }
    if (entries.isEmpty()) Caption("No events yet. Unlocks and alarm activity will show up here.")
    else entries.take(14).forEach { (ts, msg) ->
        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
            Text(fmtClock(ts), fontSize = 11.sp, color = MaterialTheme.colorScheme.primary, modifier = Modifier.width(72.dp))
            Spacer(Modifier.width(8.dp))
            Text(msg, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun StatusRow(ok: Boolean, label: String, sub: String, actionLabel: String?, onAction: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("●", color = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(label, fontSize = 14.sp)
            Caption(sub)
        }
        if (actionLabel != null) TextButton(onClick = onAction) { Text(actionLabel) }
    }
}
