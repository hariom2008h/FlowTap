package com.flowtap.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.flowtap.app.model.ExecutionResult
import com.flowtap.app.model.ThemeMode
import com.flowtap.app.ui.theme.GoogleM3Colors

val availableIcons = listOf(
    "bolt" to "Bolt",
    "flash" to "Torch",
    "moon" to "Night",
    "rupee" to "UPI",
    "battery" to "Battery",
    "cloud" to "API",
    "chat" to "Chat",
    "link" to "Link",
    "music" to "Music",
    "wifi" to "Wi-Fi",
    "volume" to "Sound",
    "notify" to "Alert",
    "calculate" to "Math",
    "apps" to "Apps",
    "text" to "Text",
    "timer" to "Timer"
)

fun iconForKey(key: String): ImageVector = when (key) {
    "flash" -> Icons.Rounded.FlashlightOn
    "moon" -> Icons.Rounded.DarkMode
    "rupee" -> Icons.Rounded.CurrencyRupee
    "chat" -> Icons.Rounded.ChatBubbleOutline
    "battery" -> Icons.Rounded.BatteryChargingFull
    "link" -> Icons.Rounded.Link
    "cloud" -> Icons.Rounded.CloudSync
    "music" -> Icons.Rounded.MusicNote
    "wifi" -> Icons.Rounded.Wifi
    "volume" -> Icons.Rounded.VolumeUp
    "notify" -> Icons.Rounded.NotificationsActive
    "calculate" -> Icons.Rounded.Calculate
    "apps" -> Icons.Rounded.Apps
    "text" -> Icons.Rounded.TextFields
    "timer" -> Icons.Rounded.Timer
    "vibrate" -> Icons.Rounded.Vibration
    "speak" -> Icons.Rounded.RecordVoiceOver
    "logic" -> Icons.Rounded.AccountTree
    "regex" -> Icons.Rounded.FindInPage
    "copy" -> Icons.Rounded.ContentCopy
    "share" -> Icons.Rounded.Share
    else -> Icons.Rounded.Bolt
}

@Composable
fun isAppDark(mode: ThemeMode): Boolean = when (mode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

@Composable
fun GoogleSearchPill(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    trailingContent: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(start = 16.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.width(12.dp))
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart
        ) {
            if (query.isEmpty()) {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (query.isNotEmpty()) {
            IconButton(
                onClick = { onQueryChange("") },
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    Icons.Rounded.Close,
                    contentDescription = "Clear",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        if (trailingContent != null) {
            Spacer(Modifier.width(4.dp))
            trailingContent()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExecutionConsoleSheet(
    title: String,
    result: ExecutionResult,
    dark: Boolean,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleLarge)
                    Text(
                        if (result.success) "Executed ${result.traces.size} steps cleanly" else "Completed with warnings",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = if (result.success) {
                        if (dark) GoogleM3Colors.DarkSuccessContainer else GoogleM3Colors.LightSuccessContainer
                    } else {
                        if (dark) GoogleM3Colors.DarkErrorContainer else GoogleM3Colors.LightErrorContainer
                    }
                ) {
                    Text(
                        text = if (result.success) "PASS" else "ISSUE",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (result.success) {
                            if (dark) GoogleM3Colors.DarkOnSuccessContainer else GoogleM3Colors.LightOnSuccessContainer
                        } else {
                            if (dark) GoogleM3Colors.DarkOnErrorContainer else GoogleM3Colors.LightOnErrorContainer
                        },
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            LazyColumn(
                modifier = Modifier.heightIn(max = 320.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(result.traces) { trace ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = when {
                                    trace.skipped -> Icons.Rounded.SkipNext
                                    trace.success -> Icons.Rounded.CheckCircle
                                    else -> Icons.Rounded.Error
                                },
                                contentDescription = null,
                                tint = when {
                                    trace.skipped -> MaterialTheme.colorScheme.onSurfaceVariant
                                    trace.success -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.error
                                },
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${trace.stepIndex + 1}. ${trace.badge}", style = MaterialTheme.typography.labelLarge)
                                    Text("${trace.durationMs}ms", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(trace.output, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }

            if (result.variables.isNotEmpty()) {
                Spacer(Modifier.height(14.dp))
                Text("Live Variables", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        result.variables.entries.take(5).forEach { (k, v) ->
                            Text(
                                text = "$k = ${v.take(64)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
