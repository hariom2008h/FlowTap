package com.flowtap.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.flowtap.app.model.GalleryTemplate

@Composable
fun GalleryScreen(
    state: FlowUiState,
    onSearch: (String) -> Unit,
    onCategory: (String) -> Unit,
    onTryNow: (GalleryTemplate) -> Unit,
    onImport: (GalleryTemplate) -> Unit
) {
    val filtered = state.gallery.filter { g ->
        (state.galleryCat == "All" || g.category == state.galleryCat) &&
            (state.galleryQuery.isBlank() || g.title.contains(state.galleryQuery, true) || g.description.contains(state.galleryQuery, true))
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(8.dp))
        GoogleSearchPill(query = state.galleryQuery, onQueryChange = onSearch, placeholder = "Search 14 pro templates")
        Spacer(Modifier.height(10.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(listOf("All", "Apps", "Finance", "Web & API", "Study", "Device", "Utility")) { cat ->
                FilterChip(
                    selected = state.galleryCat == cat,
                    onClick = { onCategory(cat) },
                    label = { Text(cat) }
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            items(filtered, key = { it.id }) { tpl ->
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(iconForKey(tpl.iconKey), null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(tpl.title, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${tpl.category} • ${tpl.flow.steps.size} blocks",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(tpl.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { onTryNow(tpl) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.PlayArrow, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Try live")
                            }
                            Button(
                                onClick = { onImport(tpl) },
                                modifier = Modifier.weight(1f)
                            ) { Text("Add to My Flows") }
                        }
                    }
                }
            }
        }
    }
}
