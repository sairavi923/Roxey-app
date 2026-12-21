package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.StatusUpdate
import com.example.data.UiState
import com.example.ui.RoxyViewModel
import com.example.ui.components.AvatarMonogram
import com.example.ui.components.RoxyEmptyState
import com.example.ui.components.formatTimestampShort
import com.example.ui.components.parseHexColor

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdatesScreen(
    viewModel: RoxyViewModel,
    onReplyPrivately: (peerUserId: String, peerName: String, peerColor: String) -> Unit,
) {
    val statusesState by viewModel.statusesState.collectAsStateWithLifecycle()
    val profile = viewModel.currentProfile()

    var showCreateSheet by remember { mutableStateOf(false) }
    var viewingStatus by remember { mutableStateOf<StatusUpdate?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Updates", style = MaterialTheme.typography.headlineMedium) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateSheet = true },
                containerColor = MaterialTheme.colorScheme.secondary,
                contentColor = Color.White,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.testTag("add_status_fab"),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Post 24h status")
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            // My Status quick row
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .clickable { showCreateSheet = true },
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box {
                        AvatarMonogram(
                            name = profile?.displayName ?: viewModel.userDisplayName.ifBlank { "You" },
                            colorHex = profile?.avatarColorHex ?: "#9D4EDD",
                            size = 50.dp,
                        )
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .align(Alignment.BottomEnd)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.secondary)
                                .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text("My Status", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Share a text update that disappears after 24 hours",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            when (val state = statusesState) {
                is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                is UiState.Error -> RoxyEmptyState(
                    title = "Couldn't load updates",
                    subtitle = state.message,
                    showIllustration = false,
                )
                is UiState.Success -> {
                    if (state.data.isEmpty()) {
                        RoxyEmptyState(
                            title = "No active stories",
                            subtitle = "Updates automatically expire after 24 hours to protect your privacy.",
                            actionLabel = "Post Status",
                            onAction = { showCreateSheet = true },
                            showIllustration = false,
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(state.data, key = { it.id }) { status ->
                                val viewed = viewModel.currentUserId in status.viewerUids || status.userId == viewModel.currentUserId
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            viewingStatus = status
                                            viewModel.markStatusViewed(status)
                                        },
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        AvatarMonogram(
                                            name = status.authorName,
                                            colorHex = status.authorColorHex,
                                            size = 48.dp,
                                            showRing = !viewed,
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(status.authorName, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                            Text(
                                                text = status.text,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                            )
                                            Text(
                                                text = "${formatTimestampShort(status.createdAt)} · ${status.privacy.lowercase().replaceFirstChar { it.uppercase() }}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Rounded.Visibility, contentDescription = "Views", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(status.viewerUids.size.toString(), style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateSheet) {
        CreateStatusSheet(
            onDismiss = { showCreateSheet = false },
            onPost = { text, bgHex, privacy ->
                showCreateSheet = false
                viewModel.postStatus(text, bgHex, privacy)
            },
        )
    }

    viewingStatus?.let { status ->
        Dialog(
            onDismissRequest = { viewingStatus = null },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(parseHexColor(status.backgroundHex))
                    .padding(24.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter).padding(top = 24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AvatarMonogram(status.authorName, status.authorColorHex, size = 40.dp)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(status.authorName, style = MaterialTheme.typography.titleSmall, color = Color.White)
                            Text(formatTimestampShort(status.createdAt), style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.7f))
                        }
                    }
                    Row {
                        if (status.userId == viewModel.currentUserId) {
                            IconButton(onClick = {
                                viewModel.deleteStatus(status.id)
                                viewingStatus = null
                            }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Delete status", tint = Color.White)
                            }
                        }
                        IconButton(onClick = { viewingStatus = null }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close status", tint = Color.White)
                        }
                    }
                }

                Text(
                    text = status.text,
                    style = MaterialTheme.typography.headlineLarge,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.align(Alignment.Center).padding(horizontal = 16.dp),
                )

                if (status.userId != viewModel.currentUserId) {
                    Button(
                        onClick = {
                            viewingStatus = null
                            onReplyPrivately(status.userId, status.authorName, status.authorColorHex)
                        },
                        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 24.dp),
                        shape = RoundedCornerShape(50),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Reply, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Reply Privately")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateStatusSheet(
    onDismiss: () -> Unit,
    onPost: (String, String, String) -> Unit,
) {
    val colors = listOf("#240046", "#5A189A", "#134E4A", "#701A75", "#1E1B4B")
    var text by remember { mutableStateOf("") }
    var bgHex by remember { mutableStateOf(colors.first()) }
    var privacy by remember { mutableStateOf("EVERYONE") }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surface) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
            Text("Post 24-Hour Status", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(parseHexColor(bgHex))
                    .padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = text.ifBlank { "Type your status update…" },
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White.copy(alpha = if (text.isBlank()) 0.55f else 1f),
                    textAlign = TextAlign.Center,
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                colors.forEach { hex ->
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(parseHexColor(hex))
                            .border(
                                width = if (bgHex == hex) 3.dp else 1.dp,
                                color = if (bgHex == hex) Color.White else Color.Transparent,
                                shape = CircleShape,
                            )
                            .clickable { bgHex = hex }
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.take(400) },
                label = { Text("What's on your mind?") },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("status_text_input"),
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("EVERYONE", "CONTACTS").forEach { option ->
                    FilterChip(
                        selected = privacy == option,
                        onClick = { privacy = option },
                        label = { Text(option.lowercase().replaceFirstChar { it.uppercase() }) },
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Button(
                onClick = { onPost(text, bgHex, privacy) },
                enabled = text.trim().isNotEmpty(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("post_status_button"),
            ) {
                Text("Share Status")
            }
        }
    }
}
