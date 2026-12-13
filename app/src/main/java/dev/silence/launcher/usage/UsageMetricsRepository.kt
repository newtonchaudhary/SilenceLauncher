package dev.silence.launcher.usage

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Process
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar

data class AppUsageSummary(
    val packageName: String,
    val foregroundMillis: Long,
    val sessionCount: Int
)

data class UsageSnapshot(
    val hasUsageAccess: Boolean,
    val totalForegroundMillis: Long,
    val hourlyMillis: Map<Int, Long>,
    val topApps: List<AppUsageSummary>,
    val note: String
)

class UsageMetricsRepository(private val context: Context) {

    fun hasUsageStatsPermission(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = appOps.unsafeCheckOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            context.packageName
        )
        return mode == AppOpsManager.MODE_ALLOWED
    }

    suspend fun loadTodayUsage(): UsageSnapshot = withContext(Dispatchers.IO) {
        if (!hasUsageStatsPermission()) {
            return@withContext UsageSnapshot(
                hasUsageAccess = false,
                totalForegroundMillis = 0L,
                hourlyMillis = emptyMap(),
                topApps = emptyList(),
                note = "Usage access off. Enable in Settings for best-effort estimates."
            )
        }

        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return@withContext UsageSnapshot(
                hasUsageAccess = true,
                totalForegroundMillis = 0L,
                hourlyMillis = emptyMap(),
                topApps = emptyList(),
                note = "UsageStatsManager unavailable on this device."
            )

        val now = System.currentTimeMillis()
        val startOfDay = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val activeStarts = mutableMapOf<String, Long>()
        val appTotals = mutableMapOf<String, Long>()
        val appSessions = mutableMapOf<String, Int>()
        val hourlyTotals = mutableMapOf<Int, Long>()

        val events = runCatching { usm.queryEvents(startOfDay, now) }.getOrNull()
        if (events != null) {
            val event = UsageEvents.Event()
            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                val pkg = event.packageName ?: continue
                when (event.eventType) {
                    UsageEvents.Event.ACTIVITY_RESUMED -> {
                        if (!activeStarts.containsKey(pkg)) {
                            activeStarts[pkg] = event.timeStamp
                        }
                    }
                    UsageEvents.Event.ACTIVITY_PAUSED,
                    UsageEvents.Event.ACTIVITY_STOPPED -> {
                        val start = activeStarts.remove(pkg) ?: continue
                        val end = event.timeStamp.coerceAtLeast(start)
                        val duration = (end - start).coerceAtMost(6L * 3600_000L)
                        if (duration > 0L) {
                            addDurationAcrossHours(start, end, hourlyTotals)
                            appTotals[pkg] = (appTotals[pkg] ?: 0L) + duration
                            appSessions[pkg] = (appSessions[pkg] ?: 0) + 1
                        }
                    }
                }
            }
        }

        val totalMillis = appTotals.values.sum()
        val topApps = appTotals.entries
            .sortedByDescending { it.value }
            .take(5)
            .map { (pkg, ms) ->
                AppUsageSummary(
                    packageName = pkg,
                    foregroundMillis = ms,
                    sessionCount = appSessions[pkg] ?: 0
                )
            }

        UsageSnapshot(
            hasUsageAccess = true,
            totalForegroundMillis = totalMillis,
            hourlyMillis = hourlyTotals,
            topApps = topApps,
            note = "Estimated from UsageEvents since 00:00; gaps possible across reboots or pauses."
        )
    }

    private fun addDurationAcrossHours(startMs: Long, endMs: Long, buckets: MutableMap<Int, Long>) {
        var cursor = startMs
        val cal = Calendar.getInstance()
        while (cursor < endMs) {
            cal.timeInMillis = cursor
            val hour = cal.get(Calendar.HOUR_OF_DAY)
            cal.set(Calendar.MINUTE, 59)
            cal.set(Calendar.SECOND, 59)
            cal.set(Calendar.MILLISECOND, 999)
            val nextSliceEnd = minOf(endMs, cal.timeInMillis + 1L)
            val slice = (nextSliceEnd - cursor).coerceAtLeast(0L)
            buckets[hour] = (buckets[hour] ?: 0L) + slice
            cursor = nextSliceEnd
        }
    }
}
