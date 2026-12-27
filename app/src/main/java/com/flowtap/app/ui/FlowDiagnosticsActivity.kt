package com.flowtap.app.ui

import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.flowtap.app.MainActivity
import com.flowtap.app.service.FlowHealthTracker
import com.flowtap.app.service.FlowKeepAliveService
import com.flowtap.app.service.HealthSnapshot
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class FlowDiagnosticsActivity : ComponentActivity() {

    private var snapshotState by mutableStateOf<HealthSnapshot?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        refreshSnapshot()
        setContent {
            val dark = isSystemInDarkTheme()
            val scheme = when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && dark -> dynamicDarkColorScheme(this)
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> dynamicLightColorScheme(this)
                dark -> darkColorScheme()
                else -> lightColorScheme()
            }
            MaterialTheme(colorScheme = scheme) {
                val snap = snapshotState ?: FlowHealthTracker.snapshot(this)
                DiagnosticsScreen(
                    snap = snap,
                    onBack = { finish() },
                    onRefresh = {
                        FlowKeepAliveService.sync(this)
                        refreshSnapshot()
                    },
                    onOpenHome = {
                        startActivity(Intent(this, MainActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP
                        })
                    },
                    onClearLogs = {
                        FlowHealthTracker.clearLogs(this)
                        refreshSnapshot()
                    }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        FlowKeepAliveService.sync(this)
        refreshSnapshot()
    }

    private fun refreshSnapshot() {
        snapshotState = FlowHealthTracker.snapshot(this)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DiagnosticsScreen(
    snap: HealthSnapshot,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onOpenHome: () -> Unit,
    onClearLogs: () -> Unit
) {
    val ctx = LocalContext.current
    val scroll = rememberScrollState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Service Health & Fix", fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { FlowHealthTracker.copyReportToClipboard(ctx) }) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy report")
                    }
                    IconButton(onClick = onRefresh) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(scroll)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StatusHeroCard(snap = snap, onOpenHome = onOpenHome)

            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        "One-Tap Anti-Kill Setup",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        if (snap.isXiaomiDevice)
                            "Xiaomi / HyperOS detected. OS power killer triggers 'This service is malfunctioning.' if any step below is off."
                        else
                            "Allow these exemptions so Android does not kill FlowTap in the background.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    ChecklistRow(
                        icon = Icons.Rounded.Security,
                        title = "1. Accessibility Service",
                        subtitle = when {
                            snap.accessibilityConnected -> "Connected & active"
                            snap.accessibilityMalfunctioning -> "Malfunctioning: Tap button, turn OFF then ON once"
                            else -> "Currently OFF in system Accessibility settings"
                        },
                        ok = snap.accessibilityConnected,
                        buttonLabel = "Open",
                        onClick = { FlowHealthTracker.openAccessibilitySettings(ctx) }
                    )

                    ChecklistRow(
                        icon = Icons.Rounded.BatteryChargingFull,
                        title = "2. Unrestricted Battery (Android)",
                        subtitle = if (snap.batteryUnrestricted)
                            "Granted · Exempt from background limits"
                        else
                            "Required! Allows background triggers & FGS guard",
                        ok = snap.batteryUnrestricted,
                        buttonLabel = if (snap.batteryUnrestricted) "Done" else "Fix",
                        onClick = { FlowHealthTracker.openBatteryOptimizationDialog(ctx) }
                    )

                    if (snap.isXiaomiDevice) {
                        ChecklistRow(
                            icon = Icons.Rounded.BatteryChargingFull,
                            title = "3. MIUI / HyperOS Battery Saver",
                            subtitle = "Open App Battery Saver & select 'No restrictions'",
                            ok = snap.batteryUnrestricted,
                            buttonLabel = "Open",
                            onClick = { FlowHealthTracker.openXiaomiBatterySaver(ctx) }
                        )

                        ChecklistRow(
                            icon = Icons.Rounded.PlayArrow,
                            title = "4. Background Autostart (HyperOS)",
                            subtitle = "Security > Autostart > Enable FlowTap (cannot be auto-read by Android)",
                            ok = null,
                            buttonLabel = "Open",
                            onClick = { FlowHealthTracker.openXiaomiAutostart(ctx) }
                        )
                    }

                    ChecklistRow(
                        icon = Icons.Rounded.NotificationsActive,
                        title = "5. Notifications (Guard Icon)",
                        subtitle = if (snap.notificationsEnabled)
                            "Enabled · Guard running: ${snap.keepAliveRunning}"
                        else
                            "Denied · Enable so HyperOS keeps Background Guard alive",
                        ok = snap.notificationsEnabled,
                        buttonLabel = "Fix",
                        onClick = { FlowHealthTracker.openNotificationSettings(ctx) }
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            "Tip: Open Recent Apps, long-press FlowTap, and tap the Lock icon so 'Clear all' cannot kill it.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "OS Process Exit & Crash Log",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        IconButton(onClick = onClearLogs) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Clear logs")
                        }
                    }

                    Text(
                        "Standby Bucket: ${snap.standbyBucketLabel} · Bg Restricted: ${snap.backgroundRestricted} · Keep-Alive: ${snap.keepAliveRunning}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )

                    if (snap.lastCrash.isNotBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    "Last Uncaught App Crash",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    snap.lastCrash,
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }

                    if (snap.lastError.isNotBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    "Last Service Warning",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                                Text(
                                    snap.lastError,
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Text(
                        "Android Exit History (Why OS last stopped FlowTap)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (snap.exitHistory.isEmpty()) {
                        Text(
                            "No previous process kills recorded yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        val fmt = SimpleDateFormat("MM-dd HH:mm:ss", Locale.getDefault())
                        snap.exitHistory.take(5).forEach { exit ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                            ) {
                                Text(
                                    "${fmt.format(Date(exit.timestampMs))} · ${exit.reasonLabel}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    "${exit.likelyCause} (${exit.importanceLabel})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    if (snap.recentEvents.isNotEmpty()) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        Text(
                            "Recent Service Events",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            snap.recentEvents.take(10).joinToString("\n"),
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { FlowHealthTracker.copyReportToClipboard(ctx) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Copy Report")
                        }
                        FilledTonalButton(
                            onClick = { FlowHealthTracker.openAppDetails(ctx) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("App Info")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusHeroCard(
    snap: HealthSnapshot,
    onOpenHome: () -> Unit
) {
    val ctx = LocalContext.current
    val (bg, fg, icon, title, subtitle) = when {
        snap.accessibilityConnected -> HeroStyle(
            bg = MaterialTheme.colorScheme.primaryContainer,
            fg = MaterialTheme.colorScheme.onPrimaryContainer,
            icon = Icons.Rounded.CheckCircle,
            title = "FlowTap App Triggers: Healthy",
            subtitle = "Service is actively bound & listening cleanly."
        )
        snap.accessibilityMalfunctioning -> HeroStyle(
            bg = MaterialTheme.colorScheme.errorContainer,
            fg = MaterialTheme.colorScheme.onErrorContainer,
            icon = Icons.Rounded.ErrorOutline,
            title = "Service Malfunctioning Detected",
            subtitle = "System still shows ON, but binder died earlier. Complete steps 2–5 below, then toggle FlowTap App Triggers OFF -> ON once to clear Android's crash flag."
        )
        else -> HeroStyle(
            bg = MaterialTheme.colorScheme.secondaryContainer,
            fg = MaterialTheme.colorScheme.onSecondaryContainer,
            icon = Icons.Rounded.WarningAmber,
            title = "App Triggers Turned Off",
            subtitle = "Enable FlowTap App Triggers in Accessibility settings for App Open & Shake triggers."
        )
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = bg)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(28.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = fg)
            }
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = fg)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { FlowHealthTracker.openAccessibilitySettings(ctx) }) {
                    Text(if (snap.accessibilityConnected) "Accessibility Settings" else "Fix in Accessibility")
                }
                OutlinedButton(onClick = onOpenHome) {
                    Icon(Icons.Rounded.Home, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("FlowTap Home")
                }
            }
        }
    }
}

private data class HeroStyle(
    val bg: Color,
    val fg: Color,
    val icon: ImageVector,
    val title: String,
    val subtitle: String
)

@Composable
private fun ChecklistRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    ok: Boolean?,
    buttonLabel: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        val tint = when (ok) {
            true -> Color(0xFF2E7D32)
            false -> MaterialTheme.colorScheme.error
            null -> MaterialTheme.colorScheme.primary
        }
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        FilledTonalButton(onClick = onClick) {
            Text(buttonLabel)
        }
    }
}
