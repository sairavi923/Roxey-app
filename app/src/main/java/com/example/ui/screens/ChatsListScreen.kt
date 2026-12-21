package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.AddComment
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.Conversation
import com.example.data.DirectoryEntry
import com.example.data.UiState
import com.example.ui.RoxyViewModel
import com.example.ui.components.AvatarMonogram
import com.example.ui.components.EncryptionPill
import com.example.ui.components.RoxyEmptyState
import com.example.ui.components.formatTimestampShort

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatsListScreen(
    viewModel: RoxyViewModel,
    onOpenConversation: (String) -> Unit,
) {
    val convState by viewModel.conversationsState.collectAsStateWithLifecycle()
    val dirState by viewModel.directoryState.collectAsStateWithLifecycle()
    val directory = (dirState as? UiState.Success)?.data.orEmpty()
    val blockedState by viewModel.blockedState.collectAsStateWithLifecycle()
    val blockedIds = (blockedState as? UiState.Success)?.data?.map { it.blockedUserId }?.toSet().orEmpty()

    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf("All") }
    var showNewChatSheet by remember { mutableStateOf(false) }
    var showNewGroupSheet by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Roxy Chat",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                },
                actions = {
                    EncryptionPill("E2EE Active")
                    Spacer(Modifier.width(8.dp))
                    IconButton(
                        onClick = { showNewGroupSheet = true },
                        modifier = Modifier.testTag("new_group_button"),
                    ) {
                        Icon(Icons.Rounded.GroupAdd, contentDescription = "Create group")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showNewChatSheet = true },
                containerColor = MaterialTheme.colorScheme.secondary,
                contentColor = androidx.compose.ui.graphics.Color.White,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.testTag("new_chat_fab"),
            ) {
                Icon(Icons.Rounded.AddComment, contentDescription = "Start encrypted chat")
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            // Search input
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search encrypted chats or groups…") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotBlank()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("chats_search_input"),
            )

            // Filter chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf("All", "Direct", "Groups", "Timer").forEach { chip ->
                    FilterChip(
                        selected = selectedFilter == chip,
                        onClick = { selectedFilter = chip },
                        label = { Text(chip) },
                        modifier = Modifier.testTag("chat_filter_$chip"),
                    )
                }
            }

            when (val state = convState) {
                is UiState.Loading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                is UiState.Error -> {
                    RoxyEmptyState(
                        title = "Unable to sync chats",
                        subtitle = state.message,
                        showIllustration = false,
                    )
                }
                is UiState.Success -> {
                    val filtered = state.data.filter { conv ->
                        val peerUid = conv.memberUids.firstOrNull { it != viewModel.currentUserId }
                        val notBlocked = peerUid == null || peerUid !in blockedIds
                        val matchesChip = when (selectedFilter) {
                            "Direct" -> conv.conversationType == "DIRECT"
                            "Groups" -> conv.conversationType == "GROUP"
                            "Timer" -> conv.disappearingSeconds > 0L
                            else -> true
                        }
                        val displayTitle = resolveConversationTitle(conv, directory, viewModel.currentUserId)
                        val matchesSearch = searchQuery.isBlank() ||
                            displayTitle.contains(searchQuery, ignoreCase = true) ||
                            conv.description.contains(searchQuery, ignoreCase = true)
                        notBlocked && matchesChip && matchesSearch
                    }

                    if (filtered.isEmpty()) {
                        RoxyEmptyState(
                            title = if (state.data.isEmpty()) "Your private inbox awaits" else "No matching chats",
                            subtitle = "Start an end-to-end encrypted conversation, create a group, or open your personal Encrypted Vault.",
                            actionLabel = "Start Encrypted Chat",
                            onAction = { showNewChatSheet = true },
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 96.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            items(filtered, key = { it.id }) { conv ->
                                val peer = conv.memberUids
                                    .firstOrNull { it != viewModel.currentUserId }
                                    ?.let { pid -> directory.firstOrNull { it.userId == pid } }
                                val title = resolveConversationTitle(conv, directory, viewModel.currentUserId)
                                val colorHex = if (conv.conversationType == "DIRECT" && peer != null) {
                                    peer.avatarColorHex
                                } else conv.avatarColorHex

                                ConversationRow(
                                    conversation = conv,
                                    displayTitle = title,
                                    colorHex = colorHex,
                                    isOnline = peer?.onlineStatus == "ONLINE",
                                    isTyping = conv.typingUid.isNotBlank() && conv.typingUid != viewModel.currentUserId,
                                    onClick = { onOpenConversation(conv.id) },
                                )
                                HorizontalDivider(
                                    modifier = Modifier.padding(start = 78.dp, end = 16.dp),
                                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewChatSheet) {
        NewChatBottomSheet(
            currentUserId = viewModel.currentUserId,
            directory = directory.filter { it.userId !in blockedIds },
            onDismiss = { showNewChatSheet = false },
            onOpenVault = {
                showNewChatSheet = false
                viewModel.startDirectChat(
                    peerUserId = viewModel.currentUserId,
                    peerName = "Encrypted Vault",
                    peerColorHex = "#9D4EDD",
                    onReady = onOpenConversation,
                )
            },
            onSelectUser = { entry ->
                showNewChatSheet = false
                viewModel.startDirectChat(
                    peerUserId = entry.userId,
                    peerName = entry.displayName,
                    peerColorHex = entry.avatarColorHex,
                    onReady = onOpenConversation,
                )
            },
            onCreateGroupClick = {
                showNewChatSheet = false
                showNewGroupSheet = true
            },
        )
    }

    if (showNewGroupSheet) {
        NewGroupBottomSheet(
            directory = directory.filter { it.userId != viewModel.currentUserId && it.userId !in blockedIds },
            onDismiss = { showNewGroupSheet = false },
            onCreate = { title, desc, members ->
                showNewGroupSheet = false
                viewModel.createGroup(title, desc, members, onOpenConversation)
            },
        )
    }
}

private fun resolveConversationTitle(
    conv: Conversation,
    directory: List<DirectoryEntry>,
    currentUid: String,
): String {
    if (conv.conversationType == "GROUP") return conv.title.ifBlank { "Encrypted Group" }
    val otherUid = conv.memberUids.firstOrNull { it != currentUid }
    if (otherUid == null) return "Encrypted Vault"
    return directory.firstOrNull { it.userId == otherUid }?.displayName ?: conv.title.ifBlank { "Private Chat" }
}

@Composable
private fun ConversationRow(
    conversation: Conversation,
    displayTitle: String,
    colorHex: String,
    isOnline: Boolean,
    isTyping: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("conversation_row_${conversation.id}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AvatarMonogram(
            name = displayTitle,
            colorHex = colorHex,
            size = 52.dp,
            online = conversation.conversationType == "DIRECT" && isOnline,
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = displayTitle,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (conversation.conversationType == "GROUP") {
                        Spacer(Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                        ) {
                            Text(
                                text = "GROUP",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                            )
                        }
                    }
                }
                Text(
                    text = formatTimestampShort(conversation.lastMessageAt ?: conversation.updatedAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(4.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f),
                        modifier = Modifier.size(13.dp),
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = if (isTyping) "typing…" else conversation.lastMessageLabel.ifBlank { "End-to-end encrypted" },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (isTyping) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (conversation.disappearingSeconds > 0L) {
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Rounded.Timer,
                        contentDescription = "Disappearing messages enabled",
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NewChatBottomSheet(
    currentUserId: String,
    directory: List<DirectoryEntry>,
    onDismiss: () -> Unit,
    onOpenVault: () -> Unit,
    onSelectUser: (DirectoryEntry) -> Unit,
    onCreateGroupClick: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            Text("Start Encrypted Chat", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(12.dp))

            // Personal Encrypted Vault
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenVault)
                    .testTag("open_vault_button"),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Rounded.Lock,
                            contentDescription = "Encrypted vault",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("Encrypted Vault (You)", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                        Text("Save private AES-256-GCM notes synced across devices", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            TextButton(onClick = onCreateGroupClick) {
                Icon(Icons.Rounded.GroupAdd, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Create Encrypted Group")
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search directory by name or @roxy_id") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))

            val peers = directory.filter {
                it.userId != currentUserId &&
                    (query.isBlank() || it.displayName.contains(query, true) || it.roxyId.contains(query, true))
            }

            if (peers.isEmpty()) {
                Text(
                    text = "No other searchable contacts yet. Invite another account to Roxy Chat or use Encrypted Vault above.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            } else {
                LazyColumn(modifier = Modifier.height(220.dp)) {
                    items(peers, key = { it.userId }) { entry ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectUser(entry) }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AvatarMonogram(
                                name = entry.displayName,
                                colorHex = entry.avatarColorHex,
                                size = 44.dp,
                                online = entry.onlineStatus == "ONLINE",
                            )
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(entry.displayName, style = MaterialTheme.typography.titleSmall)
                                Text(entry.roxyId, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NewGroupBottomSheet(
    directory: List<DirectoryEntry>,
    onDismiss: () -> Unit,
    onCreate: (String, String, List<String>) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    val selectedUids = remember { mutableStateListOf<String>() }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            Text("New Encrypted Group", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = title,
                onValueChange = { title = it.take(80) },
                label = { Text("Group name") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("group_title_input"),
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = description,
                onValueChange = { description = it.take(240) },
                label = { Text("Description (optional)") },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            if (directory.isNotEmpty()) {
                Text("Add Members", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                LazyColumn(modifier = Modifier.height(150.dp)) {
                    items(directory, key = { it.userId }) { entry ->
                        val checked = entry.userId in selectedUids
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (checked) selectedUids.remove(entry.userId)
                                    else selectedUids.add(entry.userId)
                                }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = {
                                    if (it) selectedUids.add(entry.userId)
                                    else selectedUids.remove(entry.userId)
                                },
                            )
                            AvatarMonogram(entry.displayName, entry.avatarColorHex, size = 36.dp)
                            Spacer(Modifier.width(10.dp))
                            Text(entry.displayName, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Button(
                onClick = { onCreate(title, description, selectedUids.toList()) },
                enabled = title.trim().isNotEmpty(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("create_group_confirm"),
            ) {
                Text("Create Group")
            }
        }
    }
}
