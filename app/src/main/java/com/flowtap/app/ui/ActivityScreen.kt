package com.flowtap.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.flowtap.app.model.ActivityLog
import com.flowtap.app.ui.theme.GoogleM3Colors

@Composable
fun ActivityScreen(
    logs: List<ActivityLog>,
    dark: Boolean,
    onClearLogs: () -> Unit,
    onFixPermission: () -> Unit
) {
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Activity", style = MaterialTheme.typography.headlineSmall)
            if (logs.isNotEmpty()) {
                TextButton(onClick = onClearLogs) { Text("Clear all") }
            }
        }
        Spacer(Modifier.height(10.dp))

        if (logs.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Rounded.History, null, tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f), modifier = Modifier.size(44.dp))
                    Spacer(Modifier.height(8.dp))
                    Text("No recent runs", style = MaterialTheme.typography.titleLarge)
                    Text("Run any shortcut to inspect live logs here.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                items(logs, key = { it.id }) { log ->
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
                            val iconBg = if (log.success) {
                                if (dark) GoogleM3Colors.DarkSuccessContainer else GoogleM3Colors.LightSuccessContainer
                            } else {
                                if (dark) GoogleM3Colors.DarkErrorContainer else GoogleM3Colors.LightErrorContainer
                            }
                            val iconFg = if (log.success) {
                                if (dark) GoogleM3Colors.DarkOnSuccessContainer else GoogleM3Colors.LightOnSuccessContainer
                            } else {
                                if (dark) GoogleM3Colors.DarkOnErrorContainer else GoogleM3Colors.LightOnErrorContainer
                            }
                            Box(
                                Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(iconBg),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    if (log.success) Icons.Rounded.Check else Icons.Rounded.WarningAmber,
                                    null,
                                    tint = iconFg,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(log.shortcutTitle, style = MaterialTheme.typography.titleMedium)
                                    Text(log.timestamp, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Spacer(Modifier.height(3.dp))
                                Text(log.detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (log.fixablePermission) {
                                    Spacer(Modifier.height(8.dp))
                                    FilledTonalButton(onClick = onFixPermission) { Text("Fix permission") }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
