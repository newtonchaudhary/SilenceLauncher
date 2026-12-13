package dev.silence.launcher.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.silence.launcher.tools.CachedRates
import dev.silence.launcher.tools.CurrencyRatesClient
import dev.silence.launcher.tools.RetroCalculator
import dev.silence.launcher.tools.TimerAlarmScheduler
import dev.silence.launcher.tools.UnitCategory
import dev.silence.launcher.tools.UnitConverterEngine
import dev.silence.launcher.widgets.CalendarEventSummary
import dev.silence.launcher.widgets.ChecklistItem
import dev.silence.launcher.widgets.HabitItem
import dev.silence.launcher.widgets.HomeBoxModule
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

@Composable
fun HomeBoxWidget(
    activeModules: List<HomeBoxModule>,
    todayKey: String,
    hasCalendarPermission: Boolean,
    calendarEvents: List<CalendarEventSummary>,
    habits: List<HabitItem>,
    checklist: List<ChecklistItem>,
    quickNote: String,
    onToggleModule: (HomeBoxModule) -> Unit,
    onRequestCalendarPermission: () -> Unit,
    onAddHabit: (String) -> Unit,
    onToggleHabit: (String) -> Unit,
    onDeleteHabit: (String) -> Unit,
    onAddChecklist: (String) -> Unit,
    onToggleChecklist: (String) -> Unit,
    onDeleteChecklist: (String) -> Unit,
    onSaveNote: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var configOpen by remember { mutableStateOf(false) }
    var newEntryText by remember { mutableStateOf("") }
    var noteDraft by remember(quickNote) { mutableStateOf(quickNote) }

    Surface(
        shape = RectangleShape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "HOME BOX (${activeModules.size}/2)",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                OutlinedButton(
                    onClick = { configOpen = true },
                    shape = RectangleShape,
                    modifier = Modifier.heightIn(min = 40.dp)
                ) {
                    Text("MODULES")
                }
            }

            if (activeModules.isEmpty()) {
                Text(
                    text = "No modules active. Tap MODULES to choose 1 or 2.",
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            activeModules.forEach { module ->
                when (module) {
                    HomeBoxModule.CALENDAR -> {
                        Text("[CALENDAR]", style = MaterialTheme.typography.labelLarge)
                        if (!hasCalendarPermission) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Calendar permission needed.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedButton(
                                    onClick = onRequestCalendarPermission,
                                    shape = RectangleShape
                                ) {
                                    Text("GRANT")
                                }
                            }
                        } else if (calendarEvents.isEmpty()) {
                            Text("No upcoming events in next 7 days.", style = MaterialTheme.typography.bodyMedium)
                        } else {
                            val fmt = remember { SimpleDateFormat("EEE HH:mm", Locale.getDefault()) }
                            calendarEvents.forEach { ev ->
                                val whenText = if (ev.allDay) "ALL DAY" else fmt.format(Date(ev.startMillis))
                                Text(
                                    text = "• $whenText — ${ev.title}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    HomeBoxModule.HABITS -> {
                        Text("[HABITS]", style = MaterialTheme.typography.labelLarge)
                        habits.take(4).forEach { h ->
                            val done = h.completedDayKey == todayKey
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${if (done) "[X]" else "[ ]"} ${h.title}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { onToggleHabit(h.id) }
                                )
                                TextButton(onClick = { onDeleteHabit(h.id) }) { Text("DEL") }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(
                                value = newEntryText,
                                onValueChange = { newEntryText = it },
                                label = { Text("New habit") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedButton(
                                onClick = {
                                    onAddHabit(newEntryText)
                                    newEntryText = ""
                                },
                                shape = RectangleShape,
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("ADD")
                            }
                        }
                    }

                    HomeBoxModule.CHECKLIST -> {
                        Text("[CHECKLIST]", style = MaterialTheme.typography.labelLarge)
                        checklist.take(4).forEach { item ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${if (item.done) "[X]" else "[ ]"} ${item.text}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { onToggleChecklist(item.id) }
                                )
                                TextButton(onClick = { onDeleteChecklist(item.id) }) { Text("DEL") }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(
                                value = newEntryText,
                                onValueChange = { newEntryText = it },
                                label = { Text("New task") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedButton(
                                onClick = {
                                    onAddChecklist(newEntryText)
                                    newEntryText = ""
                                },
                                shape = RectangleShape,
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("ADD")
                            }
                        }
                    }

                    HomeBoxModule.NOTES -> {
                        Text("[NOTES]", style = MaterialTheme.typography.labelLarge)
                        OutlinedTextField(
                            value = noteDraft,
                            onValueChange = { noteDraft = it },
                            label = { Text("Local scratchpad") },
                            maxLines = 3,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { onSaveNote(noteDraft) },
                                shape = RectangleShape
                            ) {
                                Text("SAVE NOTE")
                            }
                            OutlinedButton(
                                onClick = {
                                    noteDraft = ""
                                    onSaveNote("")
                                },
                                shape = RectangleShape
                            ) {
                                Text("CLEAR")
                            }
                        }
                    }
                }
            }
        }
    }

    if (configOpen) {
        AlertDialog(
            onDismissRequest = { configOpen = false },
            shape = RectangleShape,
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text("HOME BOX MODULES (MAX 2)", style = MaterialTheme.typography.titleLarge)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HomeBoxModule.entries.forEach { mod ->
                        val active = mod in activeModules
                        OutlinedButton(
                            onClick = { onToggleModule(mod) },
                            shape = RectangleShape,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("${if (active) "[ON]" else "[OFF]"} ${mod.label}")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { configOpen = false }) { Text("DONE") }
            }
        )
    }
}

private enum class ToolTab(val label: String) {
    CALC("CALC"),
    UNITS("UNITS"),
    FX("FX"),
    TIMER("TIMER")
}

@Composable
fun ToolsScreen(
    cachedRates: CachedRates?,
    onSaveRates: suspend (CachedRates) -> Unit,
    countdownTitle: String,
    countdownTargetMillis: Long,
    onSaveCountdown: suspend (String, Long) -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
    onBackHome: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var tab by remember { mutableStateOf(ToolTab.CALC) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "TOOLS // PAGER",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary
            )
            OutlinedButton(
                onClick = onBackHome,
                shape = RectangleShape,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("HOME")
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ToolTab.entries.forEach { t ->
                OutlinedButton(
                    onClick = { tab = t },
                    shape = RectangleShape,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Text(if (tab == t) "[${t.label}]" else t.label)
                }
            }
        }

        when (tab) {
            ToolTab.CALC -> {
                var expr by remember { mutableStateOf("") }
                var output by remember { mutableStateOf("0") }
                OutlinedTextField(
                    value = expr,
                    onValueChange = { expr = it },
                    label = { Text("Expression e.g. (12+8)*3/2") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            output = RetroCalculator.evaluate(expr).fold(
                                onSuccess = { v ->
                                    if (v % 1.0 == 0.0) v.toLong().toString() else String.format(Locale.US, "%.6f", v).trimEnd('0').trimEnd('.')
                                },
                                onFailure = { "ERR: ${it.message}" }
                            )
                        },
                        shape = RectangleShape,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("EVALUATE")
                    }
                    OutlinedButton(
                        onClick = { expr = ""; output = "0" },
                        shape = RectangleShape,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("CLEAR")
                    }
                }
                Text("RESULT: $output", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
            }

            ToolTab.UNITS -> {
                var cat by remember { mutableStateOf(UnitCategory.LENGTH) }
                var fromUnit by remember(cat) { mutableStateOf(cat.units[0]) }
                var toUnit by remember(cat) { mutableStateOf(cat.units[1]) }
                var rawVal by remember { mutableStateOf("1") }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    UnitCategory.entries.forEach { c ->
                        OutlinedButton(
                            onClick = { cat = c },
                            shape = RectangleShape,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(c.label)
                        }
                    }
                }
                OutlinedTextField(
                    value = rawVal,
                    onValueChange = { rawVal = it },
                    label = { Text("Value ($fromUnit -> $toUnit)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = {
                            val idx = (cat.units.indexOf(fromUnit) + 1) % cat.units.size
                            fromUnit = cat.units[idx]
                        },
                        shape = RectangleShape
                    ) { Text("FROM: $fromUnit") }
                    OutlinedButton(
                        onClick = {
                            val idx = (cat.units.indexOf(toUnit) + 1) % cat.units.size
                            toUnit = cat.units[idx]
                        },
                        shape = RectangleShape
                    ) { Text("TO: $toUnit") }
                }
                val parsed = rawVal.toDoubleOrNull()
                val convertedText = if (parsed == null) {
                    "Enter a valid number"
                } else {
                    val res = UnitConverterEngine.convert(parsed, fromUnit, toUnit, cat)
                    String.format(Locale.US, "%.4f %s", res, toUnit)
                }
                Text("CONVERTED: $convertedText", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
            }

            ToolTab.FX -> {
                var amountStr by remember { mutableStateOf("10") }
                var fromCode by remember { mutableStateOf("USD") }
                var toCode by remember { mutableStateOf("EUR") }
                var status by remember { mutableStateOf<String?>(null) }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            val next = (CurrencyRatesClient.SupportedCodes.indexOf(fromCode) + 1) %
                                CurrencyRatesClient.SupportedCodes.size
                            fromCode = CurrencyRatesClient.SupportedCodes[next]
                        },
                        shape = RectangleShape
                    ) { Text("FROM: $fromCode") }

                    OutlinedButton(
                        onClick = {
                            val next = (CurrencyRatesClient.SupportedCodes.indexOf(toCode) + 1) %
                                CurrencyRatesClient.SupportedCodes.size
                            toCode = CurrencyRatesClient.SupportedCodes[next]
                        },
                        shape = RectangleShape
                    ) { Text("TO: $toCode") }

                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                status = "Fetching..."
                                CurrencyRatesClient.fetchLatestUsdRates().fold(
                                    onSuccess = {
                                        onSaveRates(it)
                                        status = "Updated."
                                    },
                                    onFailure = {
                                        status = "Offline/error: ${it.message}. Using cached rates."
                                    }
                                )
                            }
                        },
                        shape = RectangleShape
                    ) { Text("REFRESH") }
                }

                OutlinedTextField(
                    value = amountStr,
                    onValueChange = { amountStr = it },
                    label = { Text("Amount in $fromCode") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                val amt = amountStr.toDoubleOrNull()
                val result = if (amt != null && cachedRates != null) {
                    CurrencyRatesClient.convertViaUsd(amt, fromCode, toCode, cachedRates.rates)
                } else null

                Text(
                    text = if (result != null) {
                        String.format(Locale.US, "%.2f %s", result, toCode)
                    } else {
                        "No cached rates yet. Tap REFRESH online."
                    },
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary
                )

                if (cachedRates != null) {
                    val ageHours = (System.currentTimeMillis() - cachedRates.fetchedAtMillis) / 3_600_000L
                    val staleNote = if (ageHours >= 24L) " [STALE >24H]" else ""
                    val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
                        .format(Date(cachedRates.fetchedAtMillis))
                    Text("Cached: $stamp$staleNote (Frankfurter)", style = MaterialTheme.typography.bodyMedium)
                }
                if (status != null) {
                    Text(status!!, style = MaterialTheme.typography.bodyMedium)
                }
            }

            ToolTab.TIMER -> {
                var minutesInput by remember { mutableStateOf("5") }
                var remainingMs by remember { mutableLongStateOf(0L) }
                var running by remember { mutableStateOf(false) }
                var alarmNote by remember { mutableStateOf("") }

                LaunchedEffect(running, remainingMs) {
                    if (running && remainingMs > 0L) {
                        delay(1_000L)
                        remainingMs = (remainingMs - 1_000L).coerceAtLeast(0L)
                        if (remainingMs == 0L) running = false
                    }
                }

                Text("TIMER", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                OutlinedTextField(
                    value = minutesInput,
                    onValueChange = { minutesInput = it.filter(Char::isDigit) },
                    label = { Text("Minutes") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                val secs = remainingMs / 1000L
                Text(
                    text = String.format(Locale.US, "%02d:%02d", secs / 60L, secs % 60L),
                    style = MaterialTheme.typography.titleLarge
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            val mins = minutesInput.toLongOrNull() ?: 0L
                            if (mins > 0L) {
                                val ms = if (remainingMs > 0L) remainingMs else mins * 60_000L
                                remainingMs = ms
                                running = true
                                val exact = TimerAlarmScheduler.scheduleTimer(
                                    context,
                                    System.currentTimeMillis() + ms,
                                    "Timer ($mins min) finished"
                                )
                                alarmNote = if (exact) {
                                    "Scheduled exact alarm."
                                } else {
                                    "Scheduled inexact alarm fallback (exact alarm permission off)."
                                }
                            }
                        },
                        shape = RectangleShape
                    ) { Text("START") }

                    OutlinedButton(
                        onClick = {
                            running = false
                            TimerAlarmScheduler.cancelTimer(context)
                        },
                        shape = RectangleShape
                    ) { Text("PAUSE") }

                    OutlinedButton(
                        onClick = {
                            running = false
                            remainingMs = 0L
                            TimerAlarmScheduler.cancelTimer(context)
                            alarmNote = ""
                        },
                        shape = RectangleShape
                    ) { Text("RESET") }
                }

                if (!TimerAlarmScheduler.canScheduleExact(context)) {
                    OutlinedButton(
                        onClick = onOpenExactAlarmSettings,
                        shape = RectangleShape
                    ) {
                        Text("ALLOW EXACT ALARMS")
                    }
                }
                if (alarmNote.isNotEmpty()) {
                    Text(alarmNote, style = MaterialTheme.typography.bodyMedium)
                }

                Spacer(modifier = Modifier.height(8.dp))
                Text("COUNTDOWN DAYS", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                var titleDraft by remember(countdownTitle) { mutableStateOf(countdownTitle) }
                var daysOffset by remember { mutableStateOf("30") }
                OutlinedTextField(
                    value = titleDraft,
                    onValueChange = { titleDraft = it },
                    label = { Text("Milestone label") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = daysOffset,
                    onValueChange = { daysOffset = it.filter(Char::isDigit) },
                    label = { Text("Days from today") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = {
                        val d = daysOffset.toLongOrNull() ?: 0L
                        val target = System.currentTimeMillis() + TimeUnit.DAYS.toMillis(d)
                        scope.launch { onSaveCountdown(titleDraft, target) }
                    },
                    shape = RectangleShape
                ) { Text("SET COUNTDOWN") }

                if (countdownTargetMillis > 0L) {
                    val diffDays = TimeUnit.MILLISECONDS.toDays(
                        (countdownTargetMillis - System.currentTimeMillis()).coerceAtLeast(0L)
                    )
                    Text("$countdownTitle: $diffDays day(s) left", style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
}
