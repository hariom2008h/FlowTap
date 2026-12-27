package com.flowtap.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.flowtap.app.model.ShortcutFlow
import com.flowtap.app.util.SystemIntegration
import com.flowtap.app.ui.theme.GoogleM3Colors

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    state: FlowUiState,
    dark: Boolean,
    onSearch: (String) -> Unit,
    onFilter: (String) -> Unit,
    onToggleAuto: (ShortcutFlow) -> Unit,
    onQuickRun: (ShortcutFlow) -> Unit,
    onOpenEditor: (String) -> Unit,
    onDuplicate: (ShortcutFlow) -> Unit,
    onCopyJson: (ShortcutFlow) -> Unit,
    onDelete: (ShortcutFlow) -> Unit,
    onPinHome: (ShortcutFlow) -> Unit,
    onBindTile: (Int, ShortcutFlow, String) -> Unit,
    onSetSingleWidget: (ShortcutFlow) -> Unit,
    onPinWidget: (String) -> Unit,
    onOpenSettings: () -> Unit
) {
    val visible = state.shortcuts.filter { sc ->
        val mFilter = when (state.homeFilter) {
            "Automations" -> sc.isAutomation
            "1-Tap" -> !sc.isAutomation
            "Active" -> sc.isAutomation && sc.enabled
            else -> true
        }
        val mQ = state.homeQuery.isBlank() ||
            sc.title.contains(state.homeQuery, true) ||
            sc.triggerLabel.contains(state.homeQuery, true)
        mFilter && mQ
    }

    var tileTarget by remember { mutableStateOf<ShortcutFlow?>(null) }
    var showWidgetsSheet by remember { mutableStateOf(false) }
    val activeAutos = state.shortcuts.count { it.isAutomation && it.enabled }
    val permCount = state.permissions.activeCount

    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(8.dp))

        GoogleSearchPill(
            query = state.homeQuery,
            onQueryChange = onSearch,
            placeholder = "Search shortcuts & actions",
            trailingContent = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.secondaryContainer)
                            .clickable { showWidgetsSheet = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.Widgets,
                            contentDescription = "Widgets",
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                            .clickable(onClick = onOpenSettings),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.Tune,
                            contentDescription = "Settings",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        )

        Spacer(Modifier.height(12.dp))

        // Live Status Summary Strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.weight(1f)
            ) {
                Row(
                    Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.AutoMode, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text("$activeAutos Active", style = MaterialTheme.typography.labelLarge)
                        Text("${state.shortcuts.size} total flows", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            val allReady = permCount >= 3
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = if (allReady) {
                    if (dark) GoogleM3Colors.DarkSuccessContainer else GoogleM3Colors.LightSuccessContainer
                } else {
                    if (dark) GoogleM3Colors.DarkWarningContainer else GoogleM3Colors.LightWarningContainer
                },
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(20.dp))
                    .clickable(onClick = onOpenSettings)
            ) {
                val contentTint = if (allReady) {
                    if (dark) GoogleM3Colors.DarkOnSuccessContainer else GoogleM3Colors.LightOnSuccessContainer
                } else {
                    if (dark) GoogleM3Colors.DarkOnWarningContainer else GoogleM3Colors.LightOnWarningContainer
                }
                Row(
                    Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        if (allReady) Icons.Rounded.VerifiedUser else Icons.Rounded.AdminPanelSettings,
                        null,
                        tint = contentTint,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text("$permCount/5 Ready", style = MaterialTheme.typography.labelLarge, color = contentTint)
                        Text("Permissions", style = MaterialTheme.typography.labelSmall, color = contentTint.copy(alpha = 0.8f))
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(listOf("All", "1-Tap", "Automations", "Active")) { filter ->
                FilterChip(
                    selected = state.homeFilter == filter,
                    onClick = { onFilter(filter) },
                    label = { Text(filter) },
                    leadingIcon = if (state.homeFilter == filter) {
                        { Icon(Icons.Rounded.Check, null, Modifier.size(16.dp)) }
                    } else null,
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        selectedLeadingIconColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        if (visible.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Rounded.Bolt,
                        null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.size(44.dp)
                    )
                    Spacer(Modifier.height(8.dp))
                    Text("No shortcuts found", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Tap + Create or switch filter to view all.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 92.dp)
            ) {
                items(visible, key = { it.id }) { sc ->
                    val isRunning = state.runningShortcutId == sc.id
                    val isActiveTone = sc.isAutomation && sc.enabled
                    val bg = if (isActiveTone) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer
                    val fg = if (isActiveTone) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                    var menuOpen by remember { mutableStateOf(false) }

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(152.dp)
                            .clip(RoundedCornerShape(26.dp))
                            .clickable { onOpenEditor(sc.id) },
                        color = bg,
                        shape = RoundedCornerShape(26.dp),
                        tonalElevation = 0.dp
                    ) {
                        Column(
                            Modifier
                                .fillMaxSize()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(
                                            if (isActiveTone) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                            else MaterialTheme.colorScheme.surfaceContainerLowest
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = iconForKey(sc.iconKey),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }

                                if (sc.isAutomation) {
                                    Switch(
                                        checked = sc.enabled,
                                        onCheckedChange = { onToggleAuto(sc) },
                                        thumbContent = if (sc.enabled) {
                                            { Icon(Icons.Rounded.Check, null, Modifier.size(14.dp)) }
                                        } else null
                                    )
                                } else {
                                    FilledTonalIconButton(
                                        onClick = { onQuickRun(sc) },
                                        modifier = Modifier.size(36.dp),
                                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                                            contentColor = MaterialTheme.colorScheme.primary
                                        )
                                    ) {
                                        if (isRunning) {
                                            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                                        } else {
                                            Icon(Icons.Rounded.PlayArrow, contentDescription = "Run", modifier = Modifier.size(20.dp))
                                        }
                                    }
                                }
                            }

                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = sc.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = fg,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Box {
                                        Icon(
                                            Icons.Rounded.MoreVert,
                                            contentDescription = "Options",
                                            tint = fg.copy(alpha = 0.65f),
                                            modifier = Modifier
                                                .size(20.dp)
                                                .clip(CircleShape)
                                                .clickable { menuOpen = true }
                                        )
                                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                            DropdownMenuItem(
                                                text = { Text("Run now") },
                                                leadingIcon = { Icon(Icons.Rounded.PlayArrow, null) },
                                                onClick = { menuOpen = false; onQuickRun(sc) }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Add to Home Screen") },
                                                leadingIcon = { Icon(Icons.Rounded.AddToHomeScreen, null) },
                                                onClick = { menuOpen = false; onPinHome(sc) }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Quick Tile (1–6) & Icon") },
                                                leadingIcon = { Icon(Icons.Rounded.Widgets, null) },
                                                onClick = { menuOpen = false; tileTarget = sc }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Pin as 1-Tap Widget") },
                                                leadingIcon = { Icon(Icons.Rounded.Bolt, null) },
                                                onClick = { menuOpen = false; onSetSingleWidget(sc) }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Edit flow") },
                                                leadingIcon = { Icon(Icons.Rounded.Edit, null) },
                                                onClick = { menuOpen = false; onOpenEditor(sc.id) }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Duplicate") },
                                                leadingIcon = { Icon(Icons.Rounded.ContentCopy, null) },
                                                onClick = { menuOpen = false; onDuplicate(sc) }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Copy JSON") },
                                                leadingIcon = { Icon(Icons.Rounded.DataObject, null) },
                                                onClick = { menuOpen = false; onCopyJson(sc) }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                                                leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null, tint = MaterialTheme.colorScheme.error) },
                                                onClick = { menuOpen = false; onDelete(sc) }
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = "${sc.steps.size} steps • ${sc.triggerLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = fg.copy(alpha = 0.72f),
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

    // Quick Tile (1-6) & Custom Icon Picker Sheet
    tileTarget?.let { target ->
        var selectedSlot by remember(target.id) { mutableStateOf(1) }
        var selectedIcon by remember(target.id) { mutableStateOf(target.iconKey) }

        ModalBottomSheet(onDismissRequest = { tileTarget = null }) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
                Text("Quick Tile & Custom Icon", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Assign '${target.title}' to any Notification Shade tile (1–6) with your chosen icon.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(14.dp))
                Text("1. Choose Tile Slot (1–6)", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    (1..6).forEach { slot ->
                        FilterChip(
                            selected = selectedSlot == slot,
                            onClick = { selectedSlot = slot },
                            label = { Text("Tile $slot") }
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text("2. Choose Tile Icon (No app logo!)", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SystemIntegration.TILE_ICON_CHOICES.forEach { (key, label) ->
                        FilterChip(
                            selected = selectedIcon == key,
                            onClick = { selectedIcon = key },
                            leadingIcon = { Icon(iconForKey(key), null, Modifier.size(18.dp)) },
                            label = { Text(label) }
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = {
                        onBindTile(selectedSlot, target, selectedIcon)
                        tileTarget = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Save to Quick Tile $selectedSlot")
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    // Home Screen Widgets Sheet (1-Tap Pin)
    if (showWidgetsSheet) {
        ModalBottomSheet(onDismissRequest = { showWidgetsSheet = false }) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Home Screen Widgets", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Add 1-tap FlowTap widgets directly onto your phone wallpaper.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                listOf(
                    Triple("single", "1-Tap Single Pill (2×1)", "Compact pill with custom icon for your #1 shortcut"),
                    Triple("deck4", "4-Button Quick Deck (4×2)", "Top 4 shortcuts in a clean 2×2 Material 3 card"),
                    Triple("grid6", "6-Tile Automation Deck (4×3)", "Top 6 shortcuts in a 2×3 full control panel")
                ).forEach { (kind, title, desc) ->
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .clickable {
                                onPinWidget(kind)
                                showWidgetsSheet = false
                            }
                    ) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Widgets, null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(title, style = MaterialTheme.typography.titleMedium)
                                Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text("Add", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}
