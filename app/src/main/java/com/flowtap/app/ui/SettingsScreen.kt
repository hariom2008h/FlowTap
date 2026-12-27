package com.flowtap.app.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import com.flowtap.app.engine.GeminiClient
import com.flowtap.app.model.PermissionStatus
import com.flowtap.app.model.ThemeMode
import com.flowtap.app.ui.theme.GoogleM3Colors
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    permissions: PermissionStatus,
    themeMode: ThemeMode,
    dark: Boolean,
    geminiApiKey: String,
    geminiModel: String,
    keepAliveEnabled: Boolean,
    onToggleKeepAlive: (Boolean) -> Unit,
    onSaveGeminiConfig: (String, String) -> Unit,
    onRefreshPermissions: () -> Unit,
    onSelectTheme: (ThemeMode) -> Unit,
    onImportJson: (String) -> Boolean,
    onBack: () -> Unit
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var showImportDialog by remember { mutableStateOf(false) }
    var jsonText by remember { mutableStateOf("") }
    var importFeedback by remember { mutableStateOf("") }

    DisposableEffect(ctx) {
        val owner = ctx as? LifecycleOwner
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                onRefreshPermissions()
            }
        }
        owner?.lifecycle?.addObserver(observer)
        onDispose { owner?.lifecycle?.removeObserver(observer) }
    }

    var apiKeyInput by remember(geminiApiKey) { mutableStateOf(geminiApiKey) }
    var modelInput by remember(geminiModel) { mutableStateOf(GeminiClient.normalizeModel(geminiModel)) }
    var showKey by remember { mutableStateOf(false) }
    var testingApi by remember { mutableStateOf(false) }
    var testStatus by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { onRefreshPermissions() }

    val jsonFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val content = runCatching {
                ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull().orEmpty()
            if (content.isBlank()) {
                importFeedback = "Selected file is empty or unreadable."
                showImportDialog = true
            } else if (onImportJson(content)) {
                android.widget.Toast.makeText(ctx, "Shortcut JSON imported!", android.widget.Toast.LENGTH_SHORT).show()
                showImportDialog = false
                jsonText = ""
                importFeedback = ""
            } else {
                jsonText = content
                importFeedback = "Invalid FlowTap JSON format."
                showImportDialog = true
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                title = { Text("Settings & Permissions") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = onRefreshPermissions) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh status")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 32.dp)
        ) {
            // =================================================================
            // GEMINI AI & VOICE SHORTCUTS CONFIG CARD
            // =================================================================
            item {
                val hasKey = geminiApiKey.isNotBlank()
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.AutoAwesome, null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(8.dp))
                                Text("Gemini AI & Voice", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                            Surface(
                                shape = CircleShape,
                                color = if (hasKey) {
                                    if (dark) GoogleM3Colors.DarkSuccessContainer else GoogleM3Colors.LightSuccessContainer
                                } else {
                                    if (dark) GoogleM3Colors.DarkWarningContainer else GoogleM3Colors.LightWarningContainer
                                }
                            ) {
                                Text(
                                    if (hasKey) "Key Saved" else "Setup Needed",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (hasKey) {
                                        if (dark) GoogleM3Colors.DarkOnSuccessContainer else GoogleM3Colors.LightOnSuccessContainer
                                    } else {
                                        if (dark) GoogleM3Colors.DarkOnWarningContainer else GoogleM3Colors.LightOnWarningContainer
                                    },
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Text(
                            "Apni Gemini API key daalo taaki Voice Shortcuts, Ask Gemini, Summarize, Translate aur Smart Reply blocks chal sakein. Key sirf tere phone par locally save hoti hai.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        OutlinedTextField(
                            value = apiKeyInput,
                            onValueChange = { apiKeyInput = it; testStatus = null },
                            label = { Text("Gemini API Key (AIza...)") },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showKey = !showKey }) {
                                    Icon(
                                        if (showKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = "Toggle key visibility"
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )

                        Text("Model", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(GeminiClient.AVAILABLE_MODELS) { (id, label) ->
                                FilterChip(
                                    selected = modelInput == id,
                                    onClick = { modelInput = id; testStatus = null },
                                    label = { Text(label) }
                                )
                            }
                        }

                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    onSaveGeminiConfig(apiKeyInput.trim(), modelInput)
                                    testStatus = true to "Saved locally on device"
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text("Save Key")
                            }
                            FilledTonalButton(
                                onClick = {
                                    val keyToTest = apiKeyInput.trim()
                                    onSaveGeminiConfig(keyToTest, modelInput)
                                    testingApi = true
                                    testStatus = null
                                    scope.launch {
                                        val res = GeminiClient.testConnection(keyToTest, modelInput)
                                        testStatus = res
                                        testingApi = false
                                    }
                                },
                                enabled = !testingApi && apiKeyInput.isNotBlank(),
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text(if (testingApi) "Testing…" else "Test API")
                            }
                        }

                        testStatus?.let { (ok, msg) ->
                            Text(
                                text = if (ok) "✓ $msg" else "✕ $msg",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                            )
                        }

                        TextButton(
                            onClick = {
                                runCatching {
                                    ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://aistudio.google.com/apikey")))
                                }
                            },
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Icon(Icons.Rounded.OpenInNew, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Get free API key from Google AI Studio")
                        }
                    }
                }
            }

            item {
                Text("Appearance", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = themeMode == mode,
                            onClick = { onSelectTheme(mode) },
                            label = { Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            item {
                Text("Live Permissions (${permissions.activeCount}/5 Active)", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            item {
                PermissionCard(
                    title = "Notifications (Android 13+)",
                    subtitle = "Required for Post Notification action blocks",
                    active = permissions.postNotificationsGranted,
                    dark = dark,
                    onSetup = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            onRefreshPermissions()
                        }
                    }
                )
            }

            item {
                PermissionCard(
                    title = "Accessibility Service",
                    subtitle = if (permissions.accessibilityMalfunctioning) {
                        "OS stopped the service ('This service is malfunctioning'). Set Unrestricted Battery + Autostart ON, then toggle Accessibility OFF → ON."
                    } else {
                        "Detects App Open triggers (Instagram, YouTube, etc.)"
                    },
                    active = permissions.accessibilityEnabled,
                    malfunctioning = permissions.accessibilityMalfunctioning,
                    dark = dark,
                    onSetup = {
                        runCatching { ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
                    }
                )
            }

            item {
                PermissionCard(
                    title = "Notification Access",
                    subtitle = "Reads UPI / Bank SMS alerts for OTP & ₹ extraction",
                    active = permissions.notificationListenerEnabled,
                    dark = dark,
                    onSetup = {
                        runCatching { ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
                    }
                )
            }

            item {
                PermissionCard(
                    title = "Do Not Disturb Access",
                    subtitle = "Allows Silent / Vibrate ringer & Ring volume actions",
                    active = permissions.dndAccessGranted,
                    dark = dark,
                    onSetup = {
                        runCatching { ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)) }
                    }
                )
            }

            item {
                PermissionCard(
                    title = "Unrestricted Battery",
                    subtitle = "Prevents Xiaomi/Vivo/Samsung from killing automations",
                    active = permissions.batteryOptimizationIgnored,
                    dark = dark,
                    onSetup = {
                        val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${ctx.packageName}"))
                        runCatching { ctx.startActivity(intent) }.onFailure {
                            runCatching { ctx.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
                        }
                    }
                )
            }

            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("Keep Service Alive (MIUI / HyperOS Fix)", style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    "Silent background lock — phone screen off hone ya Recents clean karne par bhi Accessibility kill nahi hogi.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Switch(checked = keepAliveEnabled, onCheckedChange = onToggleKeepAlive)
                        }
                        Text(
                            "Agar 'This service is malfunctioning' dikhe: 1) Unrestricted Battery = No restrictions  2) Autostart ON  3) Recents me FlowTap Lock karein  4) Accessibility OFF → ON karein.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(
                                onClick = {
                                    val oemIntents = listOf(
                                        Intent().setComponent(android.content.ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity")),
                                        Intent().setComponent(android.content.ComponentName("com.miui.securitycenter", "com.miui.powerkeeper.ui.HiddenAppsConfigActivity")).putExtra("package_name", ctx.packageName).putExtra("package_label", "FlowTap"),
                                        Intent().setComponent(android.content.ComponentName("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity")),
                                        Intent().setComponent(android.content.ComponentName("com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity"))
                                    )
                                    val opened = oemIntents.any { i ->
                                        runCatching { ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
                                    }
                                    if (!opened) {
                                        val appInfo = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", ctx.packageName, null))
                                        runCatching { ctx.startActivity(appInfo) }
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            ) { Text("Autostart") }
                            OutlinedButton(
                                onClick = {
                                    val i = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", ctx.packageName, null))
                                    runCatching { ctx.startActivity(i) }
                                },
                                modifier = Modifier.weight(1f)
                            ) { Text("App Info") }
                        }
                    }
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Android 13–16 Restricted Settings Tip", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "If Accessibility or Notification Access is greyed out after direct APK install: Open App Info → tap ⋮ (top right) → Allow restricted settings.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FilledTonalButton(
                            onClick = {
                                val i = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", ctx.packageName, null))
                                runCatching { ctx.startActivity(i) }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Open FlowTap App Info") }
                    }
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Backup & Share", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Import a FlowTap shortcut from a .json file or pasted JSON text.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    importFeedback = ""
                                    jsonFileLauncher.launch(arrayOf("application/json", "text/*", "*/*"))
                                },
                                modifier = Modifier.weight(1f)
                            ) { Text("Pick .json File") }
                            FilledTonalButton(
                                onClick = { importFeedback = ""; jsonText = ""; showImportDialog = true },
                                modifier = Modifier.weight(1f)
                            ) { Text("Paste JSON") }
                        }
                    }
                }
            }
        }
    }

    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            title = { Text("Import Shortcut JSON") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = jsonText,
                        onValueChange = { jsonText = it },
                        placeholder = { Text("Paste FlowTap JSON here…") },
                        minLines = 4,
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth()
                    )
                    TextButton(
                        onClick = { jsonFileLauncher.launch(arrayOf("application/json", "text/*", "*/*")) },
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Text("Or choose a .json file from storage")
                    }
                    if (importFeedback.isNotBlank()) {
                        Text(importFeedback, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (onImportJson(jsonText)) {
                        android.widget.Toast.makeText(ctx, "Shortcut JSON imported!", android.widget.Toast.LENGTH_SHORT).show()
                        showImportDialog = false
                    } else {
                        importFeedback = "Invalid FlowTap JSON format."
                    }
                }) { Text("Import") }
            },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun PermissionCard(
    title: String,
    subtitle: String,
    active: Boolean,
    malfunctioning: Boolean = false,
    dark: Boolean,
    onSetup: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(2.dp))
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (malfunctioning) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(10.dp))
            when {
                active -> {
                    Surface(
                        shape = CircleShape,
                        color = if (dark) GoogleM3Colors.DarkSuccessContainer else GoogleM3Colors.LightSuccessContainer
                    ) {
                        Text(
                            "Active",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (dark) GoogleM3Colors.DarkOnSuccessContainer else GoogleM3Colors.LightOnSuccessContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
                malfunctioning -> {
                    Button(
                        onClick = onSetup,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp)
                    ) {
                        Text("Restart")
                    }
                }
                else -> {
                    FilledTonalButton(onClick = onSetup, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp)) {
                        Text("Enable")
                    }
                }
            }
        }
    }
}
