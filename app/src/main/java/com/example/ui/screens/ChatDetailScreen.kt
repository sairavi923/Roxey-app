package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.ChatWallpaper
import com.example.data.Conversation
import com.example.data.EncryptedMessage
import com.example.data.UiState
import com.example.ui.RoxyViewModel
import com.example.ui.components.AvatarMonogram
import com.example.ui.components.formatClockTime
import com.example.ui.theme.BubbleIncomingDark
import com.example.ui.theme.BubbleIncomingLight
import com.example.ui.theme.BubbleOutgoingDark
import com.example.ui.theme.BubbleOutgoingLight
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.RoxyAmber
import com.example.ui.theme.RoxyTeal
import com.example.ui.theme.RoxyViolet
import com.example.ui.theme.RoxyVioletDeep

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatDetailScreen(
    conversationId: String,
    viewModel: RoxyViewModel,
    onBack: () -> Unit,
    onStartCall: (peerUserId: String, peerName: String, peerColor: String, callType: String) -> Unit,
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val convState by viewModel.conversationsState.collectAsStateWithLifecycle()
    val dirState by viewModel.directoryState.collectAsStateWithLifecycle()
    val localSettings by viewModel.localSettings.collectAsStateWithLifecycle()
    val messagesFlow = remember(conversationId) { viewModel.observeMessages(conversationId) }
    val messagesState by messagesFlow.collectAsStateWithLifecycle(initialValue = UiState.Loading)

    val conversation = (convState as? UiState.Success)?.data?.firstOrNull { it.id == conversationId }
    val directory = (dirState as? UiState.Success)?.data.orEmpty()
    val peerEntry = conversation?.memberUids
        ?.firstOrNull { it != viewModel.currentUserId }
        ?.let { pid -> directory.firstOrNull { it.userId == pid } }

    val displayTitle = when {
        conversation == null -> "Encrypted Chat"
        conversation.conversationType == "GROUP" -> conversation.title.ifBlank { "Group Chat" }
        peerEntry != null -> peerEntry.displayName
        else -> conversation.title.ifBlank { "Encrypted Vault" }
    }
    val avatarColor = peerEntry?.avatarColorHex ?: conversation?.avatarColorHex ?: "#9D4EDD"

    var draft by remember { mutableStateOf("") }
    var replyTarget by remember { mutableStateOf<Pair<EncryptedMessage, String>?>(null) }
    var editTarget by remember { mutableStateOf<EncryptedMessage?>(null) }
    var activeMessageSheet by remember { mutableStateOf<Pair<EncryptedMessage, String>?>(null) }
    var showMenu by remember { mutableStateOf(false) }
    var showSearch by remember { mutableStateOf(false) }
    var inChatQuery by remember { mutableStateOf("") }
    var showFingerprintDialog by remember { mutableStateOf(false) }
    var showAttachSheet by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }
    var showStarredOnly by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null && conversation != null) {
            viewModel.sendMessage(
                conversation = conversation,
                plaintext = "Shared an encrypted media attachment",
                peerPublicKeyBase64 = peerEntry?.publicKeyBase64,
                messageType = "MEDIA",
                mediaMeta = "Photo · ${uri.lastPathSegment ?: "media"}",
            )
            viewModel.showMessage("Encrypted media envelope sent")
        }
    }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null && conversation != null) {
            viewModel.sendMessage(
                conversation = conversation,
                plaintext = "Shared an encrypted document reference",
                peerPublicKeyBase64 = peerEntry?.publicKeyBase64,
                messageType = "FILE",
                mediaMeta = "Document · ${uri.lastPathSegment ?: "file"}",
            )
            viewModel.showMessage("Encrypted file envelope sent")
        }
    }

    val micPermission = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted && conversation != null) {
            viewModel.sendMessage(
                conversation = conversation,
                plaintext = "Encrypted voice note (0:06)",
                peerPublicKeyBase64 = peerEntry?.publicKeyBase64,
                messageType = "VOICE",
                mediaMeta = "Voice note · 0:06",
            )
            viewModel.showMessage("Encrypted voice note sent")
        } else {
            viewModel.showMessage("Microphone permission denied")
        }
    }

    val messages = (messagesState as? UiState.Success)?.data.orEmpty()
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Custom Chat Wallpaper Background
        if (localSettings.darkMode) {
            when (localSettings.wallpaper) {
                ChatWallpaper.OBSIDIAN -> Image(
                    painter = painterResource(id = R.drawable.img_wallpaper_obsidian_1797807635924),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
                ChatWallpaper.AURORA -> Image(
                    painter = painterResource(id = R.drawable.img_wallpaper_aurora_1797807636486),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
                ChatWallpaper.MINIMAL -> Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
            )
        }

        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                    ),
                    navigationIcon = {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("chat_back_button")) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    },
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clickable { showFingerprintDialog = true },
                        ) {
                            AvatarMonogram(displayTitle, avatarColor, size = 38.dp, online = peerEntry?.onlineStatus == "ONLINE")
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = displayTitle,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(11.dp))
                                    Spacer(Modifier.width(3.dp))
                                    Text(
                                        text = if (conversation?.disappearingSeconds ?: 0L > 0L) "Encrypted · Timer On" else "End-to-end encrypted",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    },
                    actions = {
                        IconButton(onClick = {
                            onStartCall(peerEntry?.userId ?: viewModel.currentUserId, displayTitle, avatarColor, "VOICE")
                        }) {
                            Icon(Icons.Rounded.Call, contentDescription = "Voice call")
                        }
                        IconButton(onClick = {
                            onStartCall(peerEntry?.userId ?: viewModel.currentUserId, displayTitle, avatarColor, "VIDEO")
                        }) {
                            Icon(Icons.Rounded.Videocam, contentDescription = "Video call")
                        }
                        Box {
                            IconButton(onClick = { showMenu = true }) {
                                Icon(Icons.Rounded.MoreVert, contentDescription = "Chat options")
                            }
                            DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                                DropdownMenuItem(
                                    text = { Text("Search messages") },
                                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                                    onClick = { showMenu = false; showSearch = !showSearch },
                                )
                                DropdownMenuItem(
                                    text = { Text(if (showStarredOnly) "Show all messages" else "Starred messages") },
                                    leadingIcon = { Icon(Icons.Rounded.Star, contentDescription = null) },
                                    onClick = { showMenu = false; showStarredOnly = !showStarredOnly },
                                )
                                DropdownMenuItem(
                                    text = { Text("Verify safety code") },
                                    leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
                                    onClick = { showMenu = false; showFingerprintDialog = true },
                                )
                                DropdownMenuItem(
                                    text = { Text("Timer: Off") },
                                    leadingIcon = { Icon(Icons.Rounded.Timer, contentDescription = null) },
                                    onClick = { showMenu = false; conversation?.let { viewModel.setDisappearingTimer(it.id, 0L) } },
                                )
                                DropdownMenuItem(
                                    text = { Text("Timer: 24 Hours") },
                                    leadingIcon = { Icon(Icons.Rounded.Timer, contentDescription = null) },
                                    onClick = { showMenu = false; conversation?.let { viewModel.setDisappearingTimer(it.id, 86400L) } },
                                )
                                if (peerEntry != null) {
                                    DropdownMenuItem(
                                        text = { Text("Block user") },
                                        leadingIcon = { Icon(Icons.Rounded.Block, contentDescription = null) },
                                        onClick = {
                                            showMenu = false
                                            viewModel.blockUser(peerEntry.userId, peerEntry.displayName)
                                            onBack()
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Report user") },
                                        leadingIcon = { Icon(Icons.Rounded.Flag, contentDescription = null) },
                                        onClick = { showMenu = false; showReportDialog = true },
                                    )
                                }
                            }
                        }
                    },
                )
            },
            bottomBar = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.96f))
                        .navigationBarsPadding()
                        .imePadding(),
                ) {
                    AnimatedVisibility(visible = replyTarget != null || editTarget != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = if (editTarget != null) Icons.Rounded.Edit else Icons.AutoMirrored.Rounded.Reply,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (editTarget != null) "Editing encrypted message" else "Replying to: ${replyTarget?.second.orEmpty()}",
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(onClick = {
                                    replyTarget = null
                                    editTarget = null
                                    draft = ""
                                }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Cancel", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        IconButton(onClick = { showAttachSheet = true }) {
                            Icon(Icons.Rounded.AttachFile, contentDescription = "Attach file or media", tint = MaterialTheme.colorScheme.primary)
                        }
                        OutlinedTextField(
                            value = draft,
                            onValueChange = { draft = it },
                            placeholder = { Text("Encrypted message…") },
                            shape = RoundedCornerShape(24.dp),
                            maxLines = 4,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("message_composer_input"),
                        )
                        Spacer(Modifier.width(6.dp))
                        IconButton(
                            onClick = {
                                val conv = conversation ?: return@IconButton
                                val text = draft.trim()
                                if (text.isEmpty()) return@IconButton
                                val editing = editTarget
                                if (editing != null) {
                                    viewModel.editMessage(conv, editing.id, text, peerEntry?.publicKeyBase64)
                                    editTarget = null
                                } else {
                                    viewModel.sendMessage(
                                        conversation = conv,
                                        plaintext = text,
                                        peerPublicKeyBase64 = peerEntry?.publicKeyBase64,
                                        replyToMessageId = replyTarget?.first?.id.orEmpty(),
                                        replyToPreview = replyTarget?.second?.take(80).orEmpty(),
                                    )
                                    replyTarget = null
                                }
                                draft = ""
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(listOf(RoxyViolet, RoxyVioletDeep))
                                )
                                .testTag("send_message_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = "Send encrypted message",
                                tint = Color.White,
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                AnimatedVisibility(visible = showSearch) {
                    OutlinedTextField(
                        value = inChatQuery,
                        onValueChange = { inChatQuery = it },
                        placeholder = { Text("Search decrypted messages locally…") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        trailingIcon = {
                            IconButton(onClick = { showSearch = false; inChatQuery = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Close search")
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }

                // E2EE banner at top
                Box(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .padding(horizontal = 24.dp)
                            .clickable { showFingerprintDialog = true },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(13.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Messages are AES-256-GCM encrypted. Tap to verify.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                val conv = conversation
                if (conv != null) {
                    val decryptedPairs = messages.map { msg ->
                        msg to viewModel.decryptMessage(conv, msg, peerEntry?.publicKeyBase64)
                    }.filter { (msg, text) ->
                        val matchesStar = !showStarredOnly || viewModel.currentUserId in msg.starredBy
                        val matchesQuery = inChatQuery.isBlank() || text.contains(inChatQuery, ignoreCase = true)
                        matchesStar && matchesQuery
                    }

                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(decryptedPairs, key = { it.first.id }) { (msg, text) ->
                            val isMine = msg.senderId == viewModel.currentUserId
                            MessageBubble(
                                msg = msg,
                                decryptedText = text,
                                isMine = isMine,
                                showSenderName = conv.conversationType == "GROUP" && !isMine,
                                isDark = localSettings.darkMode,
                                isStarred = viewModel.currentUserId in msg.starredBy,
                                onClick = { activeMessageSheet = msg to text },
                            )
                        }
                    }
                }
            }
        }
    }

    // Message Actions Sheet
    activeMessageSheet?.let { (msg, text) ->
        ModalBottomSheet(
            onDismissRequest = { activeMessageSheet = null },
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    listOf("❤️", "👍", "🔥", "😂", "🔒", "✨").forEach { emoji ->
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.size(48.dp).clickable {
                                viewModel.toggleReaction(conversationId, msg, emoji)
                                activeMessageSheet = null
                            },
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(emoji, style = MaterialTheme.typography.titleLarge)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                SheetActionRow(Icons.AutoMirrored.Rounded.Reply, "Reply") {
                    replyTarget = msg to text
                    activeMessageSheet = null
                }
                SheetActionRow(
                    if (viewModel.currentUserId in msg.starredBy) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                    if (viewModel.currentUserId in msg.starredBy) "Unstar message" else "Star message",
                ) {
                    viewModel.toggleStar(conversationId, msg)
                    activeMessageSheet = null
                }
                if (msg.senderId == viewModel.currentUserId && !msg.deleted) {
                    SheetActionRow(Icons.Rounded.Edit, "Edit message") {
                        editTarget = msg
                        draft = text
                        activeMessageSheet = null
                    }
                    SheetActionRow(Icons.Rounded.Delete, "Delete message") {
                        viewModel.deleteMessage(conversationId, msg.id)
                        activeMessageSheet = null
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Stored ciphertext (${msg.encryptionAlgorithm}): ${msg.ciphertext.take(36)}…",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    // Attachments Sheet
    if (showAttachSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAttachSheet = false },
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
                Text("Encrypted Attachments", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(12.dp))
                SheetActionRow(Icons.Rounded.Image, "Photo or video (Photo Picker)") {
                    showAttachSheet = false
                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                }
                SheetActionRow(Icons.Rounded.InsertDriveFile, "Document or file") {
                    showAttachSheet = false
                    filePicker.launch(arrayOf("*/*"))
                }
                SheetActionRow(Icons.Rounded.Mic, "Voice note") {
                    showAttachSheet = false
                    val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                    if (granted && conversation != null) {
                        viewModel.sendMessage(
                            conversation = conversation,
                            plaintext = "Encrypted voice note (0:06)",
                            peerPublicKeyBase64 = peerEntry?.publicKeyBase64,
                            messageType = "VOICE",
                            mediaMeta = "Voice note · 0:06",
                        )
                        viewModel.showMessage("Encrypted voice note sent")
                    } else {
                        micPermission.launch(Manifest.permission.RECORD_AUDIO)
                    }
                }
            }
        }
    }

    // Safety Fingerprint Dialog
    if (showFingerprintDialog && conversation != null) {
        val fingerprint = viewModel.safetyFingerprint(conversation, peerEntry?.publicKeyBase64)
        AlertDialog(
            onDismissRequest = { showFingerprintDialog = false },
            title = { Text("Verify Safety Fingerprint") },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "Compare this key fingerprint with $displayTitle to verify end-to-end encryption integrity.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(Modifier.height(14.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text(
                            text = fingerprint,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showFingerprintDialog = false }) { Text("Verified") }
            },
        )
    }

    // Report User Dialog
    if (showReportDialog && peerEntry != null) {
        var reason by remember { mutableStateOf("Spam") }
        var details by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showReportDialog = false },
            title = { Text("Report ${peerEntry.displayName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Private encrypted messages are NEVER attached to moderation reports.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedTextField(value = reason, onValueChange = { reason = it.take(80) }, label = { Text("Reason") }, singleLine = true)
                    OutlinedTextField(value = details, onValueChange = { details = it.take(400) }, label = { Text("Details (optional)") })
                }
            },
            dismissButton = { TextButton(onClick = { showReportDialog = false }) { Text("Cancel") } },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.submitAbuseReport(peerEntry.userId, peerEntry.displayName, reason, details)
                    showReportDialog = false
                }) { Text("Submit Report") }
            },
        )
    }
}

@Composable
private fun MessageBubble(
    msg: EncryptedMessage,
    decryptedText: String,
    isMine: Boolean,
    showSenderName: Boolean,
    isDark: Boolean,
    isStarred: Boolean,
    onClick: () -> Unit,
) {
    val bgColor = when {
        isMine && isDark -> BubbleOutgoingDark
        isMine -> BubbleOutgoingLight
        isDark -> BubbleIncomingDark
        else -> BubbleIncomingLight
    }
    val textColor = when {
        isMine -> Color.White
        isDark -> Color(0xFFF5F2FA)
        else -> Color(0xFF160E24)
    }
    val shape = RoundedCornerShape(
        topStart = 18.dp,
        topEnd = 18.dp,
        bottomStart = if (isMine) 18.dp else 4.dp,
        bottomEnd = if (isMine) 4.dp else 18.dp,
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isMine) Alignment.End else Alignment.Start,
    ) {
        Surface(
            color = bgColor,
            shape = shape,
            tonalElevation = if (isMine) 2.dp else 1.dp,
            modifier = Modifier
                .widthIn(max = 300.dp)
                .clickable(onClick = onClick),
        ) {
            Column(modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp)) {
                if (showSenderName) {
                    Text(
                        text = msg.senderName,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.height(2.dp))
                }
                if (msg.replyToPreview.isNotBlank()) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.22f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.padding(bottom = 5.dp),
                    ) {
                        Text(
                            text = msg.replyToPreview,
                            style = MaterialTheme.typography.bodySmall,
                            color = textColor.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
                if (msg.mediaMeta.isNotBlank()) {
                    Text(
                        text = msg.mediaMeta,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (isMine) Color(0xFFE0AAFF) else MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.height(2.dp))
                }
                Text(
                    text = decryptedText,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontStyle = if (msg.deleted) FontStyle.Italic else FontStyle.Normal,
                    ),
                    color = if (msg.deleted) textColor.copy(alpha = 0.6f) else textColor,
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (isStarred) {
                        Icon(Icons.Rounded.Star, contentDescription = "Starred", tint = RoxyAmber, modifier = Modifier.size(12.dp))
                    }
                    if (msg.edited && !msg.deleted) {
                        Text("edited", style = MaterialTheme.typography.labelSmall, color = textColor.copy(alpha = 0.65f))
                    }
                    Text(
                        text = formatClockTime(msg.createdAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = textColor.copy(alpha = 0.7f),
                    )
                    if (isMine) {
                        Icon(
                            imageVector = Icons.Rounded.DoneAll,
                            contentDescription = "Delivered",
                            tint = if (msg.readBy.size > 1) RoxyTeal else textColor.copy(alpha = 0.65f),
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
        }
        if (msg.reactions.isNotEmpty()) {
            val grouped = msg.reactions.map { it.substringBefore(":") }.groupingBy { it }.eachCount()
            Row(
                modifier = Modifier.padding(top = 2.dp, start = 6.dp, end = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                grouped.forEach { (emoji, count) ->
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ) {
                        Text(
                            text = if (count > 1) "$emoji $count" else emoji,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SheetActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(14.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}
