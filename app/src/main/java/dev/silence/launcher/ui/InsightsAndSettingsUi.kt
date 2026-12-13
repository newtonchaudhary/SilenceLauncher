package dev.silence.launcher.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.unit.dp
import dev.silence.launcher.notifications.NotificationBucket
import dev.silence.launcher.notifications.NotificationStatsSnapshot
import dev.silence.launcher.usage.UsageSnapshot

@Composable
fun InsightsStrip(
    unlockEnabled: Boolean,
    unlockCount: Int,
    usageEnabled: Boolean,
    usageSnapshot: UsageSnapshot,
    notifEnabled: Boolean,
    notifStats: NotificationStatsSnapshot,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hasAny = unlockEnabled || usageEnabled || notifEnabled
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
                    text = "TELEMETRY // LOCAL",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                OutlinedButton(
                    onClick = onOpenSettings,
                    shape = RectangleShape,
                    modifier = Modifier.heightIn(min = 40.dp)
                ) {
                    Text("ACCESS")
                }
            }

            if (!hasAny) {
                Text(
                    text = "Optional counters off. Open ACCESS to enable unlock, usage, or notification counts.",
                    style = MaterialTheme.typography.bodyMedium
                )
            } else {
                if (unlockEnabled) {
                    Text(
                        text = "UNLOCKS (EST): $unlockCount today",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                if (usageEnabled) {
                    val mins = usageSnapshot.totalForegroundMillis / 60_000L
                    val peakHour = usageSnapshot.hourlyMillis.maxByOrNull { it.value }?.key
                    val peakText = peakHour?.let { " | peak ${it}:00" }.orEmpty()
                    Text(
                        text = if (usageSnapshot.hasUsageAccess) {
                            "SCREEN (EST): ${mins}m$peakText"
                        } else {
                            "SCREEN: permission needed in ACCESS"
                        },
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                if (notifEnabled) {
                    val dndTag = if (notifStats.isDndActive) " [DND]" else ""
                    val topBuckets = NotificationBucket.entries
                        .mapNotNull { b ->
                            val c = notifStats.countsByBucket[b] ?: 0
                            if (c > 0) "${b.label}:$c" else null
                        }
                        .joinToString(" ")
                        .ifEmpty { "none" }
                    Text(
                        text = "NOTIFS$dndTag: ${notifStats.totalCounted} ($topBuckets)",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }
}

@Composable
fun AccessAndCountersScreen(
    unlockEnabled: Boolean,
    unlockCount: Int,
    usageEnabled: Boolean,
    hasUsagePermission: Boolean,
    usageSnapshot: UsageSnapshot,
    notifEnabled: Boolean,
    notifStats: NotificationStatsSnapshot,
    onToggleUnlock: (Boolean) -> Unit,
    onToggleUsageAndOpenSettings: (Boolean) -> Unit,
    onOpenUsageSettings: () -> Unit,
    onToggleNotifAndOpenSettings: (Boolean) -> Unit,
    onOpenNotifSettings: () -> Unit,
    onBackHome: () -> Unit,
    modifier: Modifier = Modifier
) {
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
                text = "ACCESS & COUNTERS",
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

        Surface(
            shape = RectangleShape,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("1. UNLOCK COUNTER (BEST-EFFORT)", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Text(
                    text = "What it enables: Counts device unlocks while Silence is running.\nData accessed: Only a daily count on-device (no content or history).\nStorage: Local DataStore only. May miss unlocks if the process is stopped.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text("Today (est.): $unlockCount", style = MaterialTheme.typography.bodyLarge)
                OutlinedButton(
                    onClick = { onToggleUnlock(!unlockEnabled) },
                    shape = RectangleShape,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(if (unlockEnabled) "DISABLE UNLOCK COUNT" else "ENABLE UNLOCK COUNT")
                }
            }
        }

        Surface(
            shape = RectangleShape,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("2. USAGE ACCESS (SCREEN TIME)", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Text(
                    text = "What it enables: Estimates foreground app time and hourly activity.\nData accessed: App foreground/background event timestamps from UsageStatsManager.\nStorage: Computed locally on-device; never uploaded. Estimates may have gaps.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "Permission status: ${if (hasUsagePermission) "GRANTED" else "NOT GRANTED"}",
                    style = MaterialTheme.typography.bodyMedium
                )
                if (usageSnapshot.topApps.isNotEmpty()) {
                    Text(
                        text = usageSnapshot.topApps.joinToString("\n") {
                            "${it.packageName}: ${it.foregroundMillis / 60_000L}m (${it.sessionCount}x)"
                        },
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { onToggleUsageAndOpenSettings(!usageEnabled) },
                        shape = RectangleShape,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(if (usageEnabled) "TURN OFF" else "ENABLE")
                    }
                    OutlinedButton(
                        onClick = onOpenUsageSettings,
                        shape = RectangleShape,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("USAGE SETTINGS")
                    }
                }
            }
        }

        Surface(
            shape = RectangleShape,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("3. NOTIFICATION ACCESS (COUNTS ONLY)", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Text(
                    text = "What it enables: Counts active notifications by category (MSG, CALL, MISS, MAIL, SOC, PROMO, OTHER) and notes DND.\nData accessed: Notification metadata/categories/keys; notification text is not stored for counting. Note: Android notification access can expose sensitive info to listening apps.\nStorage: Kept in memory/local counts only; never uploaded.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "Active counted: ${notifStats.totalCounted} | DND: ${if (notifStats.isDndActive) "ON" else "OFF"}",
                    style = MaterialTheme.typography.bodyMedium
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { onToggleNotifAndOpenSettings(!notifEnabled) },
                        shape = RectangleShape,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(if (notifEnabled) "TURN OFF" else "ENABLE")
                    }
                    OutlinedButton(
                        onClick = onOpenNotifSettings,
                        shape = RectangleShape,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("NOTIF SETTINGS")
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
    }
}
