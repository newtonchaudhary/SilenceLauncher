package dev.silence.launcher.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ThemeAndWallpaperCard(
    selectedTheme: RetroThemeId,
    onSelectTheme: (RetroThemeId) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var wallpaperStatus by remember { mutableStateOf<String?>(null) }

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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "THEME // ${selectedTheme.label}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                OutlinedButton(
                    onClick = {
                        val spec = paletteFor(selectedTheme)
                        scope.launch {
                            wallpaperStatus = "Applying wallpaper..."
                            RetroWallpaperApplier.applySolidColorWallpaper(context, spec.wallpaperColor).fold(
                                onSuccess = { wallpaperStatus = "Wallpaper set to ${selectedTheme.label}." },
                                onFailure = { wallpaperStatus = "Wallpaper not applied: ${it.message}" }
                            )
                        }
                    },
                    shape = RectangleShape,
                    modifier = Modifier.heightIn(min = 38.dp)
                ) {
                    Text("SET WALLPAPER")
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                RetroThemeId.entries.forEach { id ->
                    val active = id == selectedTheme
                    OutlinedButton(
                        onClick = {
                            wallpaperStatus = null
                            onSelectTheme(id)
                        },
                        shape = RectangleShape,
                        modifier = Modifier.heightIn(min = 40.dp)
                    ) {
                        Text(if (active) "[${id.label}]" else id.label)
                    }
                }
            }

            if (wallpaperStatus != null) {
                Text(wallpaperStatus!!, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
