package dev.silence.launcher.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.unit.dp
import dev.silence.launcher.health.HealthStatusKind
import dev.silence.launcher.health.MovementSnapshot
import dev.silence.launcher.media.MediaNowPlaying
import dev.silence.launcher.weather.BundledCities
import dev.silence.launcher.weather.CachedWeather
import dev.silence.launcher.weather.OpenMeteoClient
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun WeatherHealthMediaStrip(
    weatherEnabled: Boolean,
    selectedCityId: String,
    cachedWeather: CachedWeather?,
    weatherStatusNote: String?,
    onToggleWeather: (Boolean) -> Unit,
    onCycleCity: (String) -> Unit,
    onRefreshWeather: suspend () -> Unit,
    healthEnabled: Boolean,
    movementSnapshot: MovementSnapshot,
    onToggleHealth: (Boolean) -> Unit,
    onRequestHealthPermissions: () -> Unit,
    mediaEnabled: Boolean,
    nowPlaying: MediaNowPlaying,
    onToggleMedia: (Boolean) -> Unit,
    onPlayPause: () -> Unit,
    onSkipPrev: () -> Unit,
    onSkipNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()

    Surface(
        shape = RectangleShape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "WX / MOVE / MEDIA",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("WEATHER", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = { onToggleWeather(!weatherEnabled) },
                        shape = RectangleShape,
                        modifier = Modifier.heightIn(min = 38.dp)
                    ) { Text(if (weatherEnabled) "ON" else "OFF") }
                    if (weatherEnabled) {
                        OutlinedButton(
                            onClick = {
                                val list = BundledCities.cities
                                val idx = list.indexOfFirst { it.id == selectedCityId }
                                val next = list[(idx + 1).mod(list.size)]
                                onCycleCity(next.id)
                            },
                            shape = RectangleShape,
                            modifier = Modifier.heightIn(min = 38.dp)
                        ) { Text(BundledCities.byId(selectedCityId).name.uppercase()) }
                        OutlinedButton(
                            onClick = { scope.launch { onRefreshWeather() } },
                            shape = RectangleShape,
                            modifier = Modifier.heightIn(min = 38.dp)
                        ) { Text("SYNC") }
                    }
                }
            }
            if (weatherEnabled) {
                if (cachedWeather != null) {
                    val ageHours = (System.currentTimeMillis() - cachedWeather.fetchedAtMillis) / 3_600_000L
                    val staleTag = if (ageHours >= 6L) " [STALE]" else ""
                    val stamp = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(cachedWeather.fetchedAtMillis))
                    Text(
                        text = "${cachedWeather.cityName}: ${cachedWeather.temperatureC}C ${OpenMeteoClient.describeCode(cachedWeather.weatherCode)} wind ${cachedWeather.windKmh}km/h ($stamp$staleTag) · Open-Meteo CC-BY-4.0",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                if (weatherStatusNote != null) {
                    Text(weatherStatusNote, style = MaterialTheme.typography.bodyMedium)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("MOVEMENT", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = { onToggleHealth(!healthEnabled) },
                        shape = RectangleShape,
                        modifier = Modifier.heightIn(min = 38.dp)
                    ) { Text(if (healthEnabled) "ON" else "OFF") }
                    if (healthEnabled && movementSnapshot.status == HealthStatusKind.PERMISSION_NEEDED) {
                        OutlinedButton(
                            onClick = onRequestHealthPermissions,
                            shape = RectangleShape,
                            modifier = Modifier.heightIn(min = 38.dp)
                        ) { Text("PERMS") }
                    }
                }
            }
            if (healthEnabled) {
                when (movementSnapshot.status) {
                    HealthStatusKind.READY -> {
                        val stepsText = movementSnapshot.stepsToday?.toString() ?: "n/a"
                        val kcalText = movementSnapshot.caloriesKcalToday?.let {
                            String.format(Locale.US, "%.0f kcal", it)
                        } ?: "n/a"
                        Text(
                            text = "Steps: $stepsText | Calories: $kcalText (${movementSnapshot.detail})",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    else -> Text(movementSnapshot.detail, style = MaterialTheme.typography.bodyMedium)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("MEDIA", style = MaterialTheme.typography.labelLarge)
                OutlinedButton(
                    onClick = { onToggleMedia(!mediaEnabled) },
                    shape = RectangleShape,
                    modifier = Modifier.heightIn(min = 38.dp)
                ) { Text(if (mediaEnabled) "ON" else "OFF") }
            }
            if (mediaEnabled) {
                if (!nowPlaying.hasActiveSession) {
                    Text(
                        text = nowPlaying.note ?: "No active media session.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                } else {
                    val line = listOfNotNull(nowPlaying.title, nowPlaying.artist).joinToString(" - ")
                    Text(text = line, style = MaterialTheme.typography.bodyMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (nowPlaying.canSkipPrevious) {
                            OutlinedButton(
                                onClick = onSkipPrev,
                                shape = RectangleShape,
                                modifier = Modifier.heightIn(min = 38.dp)
                            ) { Text("PREV") }
                        }
                        if (nowPlaying.canPauseOrPlay) {
                            OutlinedButton(
                                onClick = onPlayPause,
                                shape = RectangleShape,
                                modifier = Modifier.heightIn(min = 38.dp)
                            ) { Text(if (nowPlaying.isPlaying) "PAUSE" else "PLAY") }
                        }
                        if (nowPlaying.canSkipNext) {
                            OutlinedButton(
                                onClick = onSkipNext,
                                shape = RectangleShape,
                                modifier = Modifier.heightIn(min = 38.dp)
                            ) { Text("NEXT") }
                        }
                    }
                }
            }
        }
    }
}
