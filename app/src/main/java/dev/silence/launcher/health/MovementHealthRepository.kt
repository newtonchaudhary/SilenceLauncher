package dev.silence.launcher.health

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.time.TimeRangeFilter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

enum class HealthStatusKind {
    UNAVAILABLE,
    PERMISSION_NEEDED,
    READY,
    ERROR
}

data class MovementSnapshot(
    val status: HealthStatusKind,
    val stepsToday: Long? = null,
    val caloriesKcalToday: Double? = null,
    val detail: String
)

class MovementHealthRepository(private val context: Context) {

    val requiredPermissions: Set<String> = setOf(
        HealthPermission.getReadPermission(StepsRecord::class),
        HealthPermission.getReadPermission(ActiveCaloriesBurnedRecord::class),
        HealthPermission.getReadPermission(TotalCaloriesBurnedRecord::class)
    )

    fun availabilityStatus(): Int {
        return runCatching {
            HealthConnectClient.getSdkStatus(context)
        }.getOrDefault(HealthConnectClient.SDK_UNAVAILABLE)
    }

    suspend fun readTodayMovement(): MovementSnapshot = withContext(Dispatchers.IO) {
        val sdkStatus = availabilityStatus()
        if (sdkStatus != HealthConnectClient.SDK_AVAILABLE) {
            return@withContext MovementSnapshot(
                status = HealthStatusKind.UNAVAILABLE,
                detail = "Health Connect unavailable on this device."
            )
        }

        val client = HealthConnectClient.getOrCreate(context)
        val granted = runCatching {
            client.permissionController.getGrantedPermissions()
        }.getOrDefault(emptySet())

        val hasSteps = granted.contains(HealthPermission.getReadPermission(StepsRecord::class))
        val hasActiveCal = granted.contains(HealthPermission.getReadPermission(ActiveCaloriesBurnedRecord::class))
        val hasTotalCal = granted.contains(HealthPermission.getReadPermission(TotalCaloriesBurnedRecord::class))

        if (!hasSteps && !hasActiveCal && !hasTotalCal) {
            return@withContext MovementSnapshot(
                status = HealthStatusKind.PERMISSION_NEEDED,
                detail = "Grant steps or calories permission to show movement."
            )
        }

        runCatching {
            val zone = ZoneId.systemDefault()
            val start = LocalDate.now(zone).atStartOfDay(zone).toInstant()
            val end = Instant.now()

            val metrics = mutableSetOf<androidx.health.connect.client.aggregate.AggregateMetric<*>>()
            if (hasSteps) metrics.add(StepsRecord.COUNT_TOTAL)
            if (hasActiveCal) metrics.add(ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL)
            if (hasTotalCal) metrics.add(TotalCaloriesBurnedRecord.ENERGY_TOTAL)

            val response = client.aggregate(
                AggregateRequest(
                    metrics = metrics,
                    timeRangeFilter = TimeRangeFilter.between(start, end)
                )
            )

            val steps = if (hasSteps) response[StepsRecord.COUNT_TOTAL] else null
            val kcal: Double? = when {
                hasTotalCal -> response[TotalCaloriesBurnedRecord.ENERGY_TOTAL]?.inKilocalories
                hasActiveCal -> response[ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL]?.inKilocalories
                else -> null
            }

            MovementSnapshot(
                status = HealthStatusKind.READY,
                stepsToday = steps,
                caloriesKcalToday = kcal,
                detail = "Health Connect (local)"
            )
        }.getOrElse { err ->
            MovementSnapshot(
                status = HealthStatusKind.ERROR,
                detail = "Health read error: ${err.message ?: "unavailable"}"
            )
        }
    }
}
