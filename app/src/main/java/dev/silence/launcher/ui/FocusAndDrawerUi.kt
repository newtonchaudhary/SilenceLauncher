package dev.silence.launcher.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import dev.silence.launcher.core.AvailableGlyphs
import dev.silence.launcher.core.LaunchableApp
import dev.silence.launcher.core.PinnedAppItem
import dev.silence.launcher.focus.FocusCodeManager

@Composable
fun SilenceHomeScreen(
    pinnedItems: List<PinnedAppItem>,
    installedApps: List<LaunchableApp>,
    focusEnabled: Boolean,
    statusMessage: String?,
    onLaunchPinned: (PinnedAppItem) -> Unit,
    onReorderPinned: (fromIndex: Int, toIndex: Int) -> Unit,
    onEditPinnedItem: (PinnedAppItem, String, String?) -> Unit,
    onUnpinApp: (String) -> Unit,
    onOpenDrawer: () -> Unit,
    onOpenFocusSetup: () -> Unit,
    onRefreshApps: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val appsByUid = remember(installedApps) { installedApps.associateBy { it.uidKey } }
    val appsByPkg = remember(installedApps) { installedApps.associateBy { it.packageName } }
    var editingItem by remember { mutableStateOf<PinnedAppItem?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "SILENCE // LCD-07",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onOpenFocusSetup()
                    },
                    shape = RectangleShape,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(if (focusEnabled) "FOCUS:ON" else "FOCUS")
                }
                OutlinedButton(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onRefreshApps()
                    },
                    shape = RectangleShape,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("SYNC")
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (statusMessage != null) {
            Surface(
                shape = RectangleShape,
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = statusMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(10.dp)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
        }

        if (pinnedItems.isEmpty()) {
            Surface(
                shape = RectangleShape,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "[ NO PINNED APPS ]",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Open APPS below and pin essential tools to Home. Use UP/DN to order them.",
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 4.dp)
            ) {
                itemsIndexed(pinnedItems, key = { _, item -> item.uidKey }) { index, pinned ->
                    val resolvedApp = appsByUid[pinned.uidKey] ?: appsByPkg[pinned.packageName]
                    val badge = resolvedApp?.profileBadge?.let { " [$it]" }.orEmpty()
                    val displayLabel = (
                        pinned.customLabel
                            ?: resolvedApp?.label
                            ?: "${pinned.packageName} (UNAVAILABLE)"
                        ) + badge

                    Surface(
                        shape = RectangleShape,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onLaunchPinned(pinned)
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RectangleShape,
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clickable {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        editingItem = pinned
                                    }
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = pinned.glyph,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "GLYPH",
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(10.dp))

                            Text(
                                text = displayLabel,
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )

                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                TextButton(
                                    onClick = {
                                        if (index > 0) {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onReorderPinned(index, index - 1)
                                        }
                                    },
                                    enabled = index > 0,
                                    modifier = Modifier.heightIn(min = 36.dp)
                                ) {
                                    Text("UP")
                                }
                                TextButton(
                                    onClick = {
                                        if (index < pinnedItems.lastIndex) {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onReorderPinned(index, index + 1)
                                        }
                                    },
                                    enabled = index < pinnedItems.lastIndex,
                                    modifier = Modifier.heightIn(min = 36.dp)
                                ) {
                                    Text("DN")
                                }
                            }

                            TextButton(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onUnpinApp(pinned.uidKey)
                                },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("UNPIN")
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Button(
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onOpenDrawer()
            },
            shape = RectangleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
        ) {
            Text(
                text = "ALL APPS (${installedApps.size})",
                style = MaterialTheme.typography.labelLarge
            )
        }
    }

    editingItem?.let { current ->
        var selectedGlyph by remember(current) { mutableStateOf(current.glyph) }
        var labelInput by remember(current) { mutableStateOf(current.customLabel.orEmpty()) }

        AlertDialog(
            onDismissRequest = { editingItem = null },
            shape = RectangleShape,
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = "GLYPH & LABEL",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Launcher glyph & custom label only (does not alter the real app icon):",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    AvailableGlyphs.chunked(4).forEach { rowGlyphs ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            rowGlyphs.forEach { glyph ->
                                val picked = glyph == selectedGlyph
                                Surface(
                                    shape = RectangleShape,
                                    color = if (picked) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceVariant,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 44.dp)
                                        .clickable { selectedGlyph = glyph }
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Text(
                                            text = glyph,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (picked) MaterialTheme.colorScheme.onPrimary
                                            else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                    OutlinedTextField(
                        value = labelInput,
                        onValueChange = { labelInput = it },
                        label = { Text("Custom Home Label (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onEditPinnedItem(current, selectedGlyph, labelInput.ifBlank { null })
                        editingItem = null
                    }
                ) {
                    Text("SAVE")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingItem = null }) {
                    Text("CANCEL")
                }
            }
        )
    }
}

@Composable
fun AppDrawerScreen(
    installedApps: List<LaunchableApp>,
    pinnedUidKeys: Set<String>,
    focusEnabled: Boolean,
    onLaunchApp: (LaunchableApp) -> Unit,
    onTogglePin: (LaunchableApp) -> Unit,
    onBackHome: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    var query by remember { mutableStateOf("") }

    val filtered = remember(installedApps, query) {
        if (query.isBlank()) {
            installedApps
        } else {
            val q = query.trim().lowercase()
            installedApps.filter {
                it.label.lowercase().contains(q) ||
                    it.packageName.lowercase().contains(q) ||
                    (it.profileBadge?.lowercase()?.contains(q) == true)
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (focusEnabled) "DRAWER // FOCUS" else "DRAWER // INDEX",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary
            )
            OutlinedButton(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onBackHome()
                },
                shape = RectangleShape,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("HOME")
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("Search apps or WORK / ALT") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(10.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(filtered, key = { it.uidKey }) { app ->
                val isPinned = app.uidKey in pinnedUidKeys
                val lockedByFocus = focusEnabled && !isPinned
                val bitmap = remember(app.icon, app.uidKey) {
                    app.icon?.toBitmap(width = 72, height = 72)?.asImageBitmap()
                }

                Surface(
                    shape = RectangleShape,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onLaunchApp(app)
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (bitmap != null) {
                            Image(
                                bitmap = bitmap,
                                contentDescription = app.label,
                                modifier = Modifier.size(32.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            val titleWithBadge = app.profileBadge?.let { "${app.label} [$it]" } ?: app.label
                            Text(
                                text = titleWithBadge,
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (lockedByFocus) {
                                Text(
                                    text = "FOCUS CODE REQUIRED",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        OutlinedButton(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onTogglePin(app)
                            },
                            shape = RectangleShape,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(if (isPinned) "PINNED" else "PIN")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FocusCodePromptDialog(
    targetAppName: String,
    storedHashRecord: String?,
    onUnlocked: () -> Unit,
    onDismiss: () -> Unit
) {
    var entered by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RectangleShape,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = "FOCUS GATE",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Enter code (4, 6, or 8 digits) to open $targetAppName from Silence.",
                    style = MaterialTheme.typography.bodyMedium
                )
                OutlinedTextField(
                    value = entered,
                    onValueChange = { next ->
                        if (next.length <= 8 && next.all { it.isDigit() }) {
                            entered = next
                            errorText = null
                        }
                    },
                    label = { Text("Focus Code") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth()
                )
                if (errorText != null) {
                    Text(
                        text = errorText!!,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (FocusCodeManager.verifyCode(entered, storedHashRecord)) {
                        entered = ""
                        onUnlocked()
                    } else {
                        entered = ""
                        errorText = "Code did not match."
                    }
                }
            ) {
                Text("UNLOCK")
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    entered = ""
                    onDismiss()
                }
            ) {
                Text("CANCEL")
            }
        }
    )
}

@Composable
fun FocusSettingsDialog(
    focusEnabled: Boolean,
    hasStoredCode: Boolean,
    onSaveNewCode: (String) -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onResetCode: () -> Unit,
    onDismiss: () -> Unit
) {
    var codeInput by remember { mutableStateOf("") }
    var feedback by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RectangleShape,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = "FOCUS MODE",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Requires a 4, 6, or 8-digit code for non-pinned apps launched in Silence. Only a salted hash is stored on-device; cannot block launches outside this launcher.",
                    style = MaterialTheme.typography.bodyMedium
                )
                OutlinedTextField(
                    value = codeInput,
                    onValueChange = { next ->
                        if (next.length <= 8 && next.all { it.isDigit() }) {
                            codeInput = next
                            feedback = null
                        }
                    },
                    label = { Text("Set/Replace 4, 6, or 8-digit code") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth()
                )
                if (feedback != null) {
                    Text(
                        text = feedback!!,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (hasStoredCode) {
                        OutlinedButton(
                            onClick = { onToggleEnabled(!focusEnabled) },
                            shape = RectangleShape
                        ) {
                            Text(if (focusEnabled) "PAUSE FOCUS" else "ENABLE FOCUS")
                        }
                        OutlinedButton(
                            onClick = {
                                codeInput = ""
                                onResetCode()
                                feedback = "Focus code cleared."
                            },
                            shape = RectangleShape
                        ) {
                            Text("RESET")
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (!FocusCodeManager.isValidCodeFormat(codeInput)) {
                        feedback = "Use 4, 6, or 8 digits only."
                    } else {
                        val hash = FocusCodeManager.createSaltedHash(codeInput)
                        codeInput = ""
                        onSaveNewCode(hash)
                        onDismiss()
                    }
                }
            ) {
                Text("SAVE CODE")
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    codeInput = ""
                    onDismiss()
                }
            ) {
                Text("CLOSE")
            }
        }
    )
}
