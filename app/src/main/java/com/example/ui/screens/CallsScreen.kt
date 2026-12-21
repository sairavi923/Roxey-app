package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallMade
import androidx.compose.material.icons.automirrored.rounded.CallMissed
import androidx.compose.material.icons.automirrored.rounded.CallReceived
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.CallLog
import com.example.data.UiState
import com.example.ui.RoxyViewModel
import com.example.ui.components.AvatarMonogram
import com.example.ui.components.RoxyEmptyState
import com.example.ui.components.formatCallDuration
import com.example.ui.components.formatTimestampShort
import com.example.ui.theme.ObsidianSurfaceHigh
import com.example.ui.theme.RoxyRed
import com.example.ui.theme.RoxyViolet
import com.example.ui.theme.RoxyVioletDeep
import com.example.ui.theme.VoidBlack
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CallsScreen(
    viewModel: RoxyViewModel,
    onStartCall: (peerUserId: String, peerName: String, peerColor: String, callType: String) -> Unit,
) {
    val callsState by viewModel.callsState.collectAsStateWithLifecycle()
    val dirState by viewModel.directoryState.collectAsStateWithLifecycle()
    val directory = (dirState as? UiState.Success)?.data.orEmpty().filter { it.userId != viewModel.currentUserId }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Calls", style = MaterialTheme.typography.headlineMedium) },
                actions = {
                    IconButton(onClick = {
                        onStartCall(viewModel.currentUserId, "Group Room", "#7B2CBF", "GROUP_VIDEO")
                    }) {
                        Icon(Icons.Rounded.Videocam, contentDescription = "Start group video call")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Quick WebRTC readiness banner
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "Encrypted voice & HD video call controls. Connect a WebRTC signaling/TURN server for live cross-device media relay.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
            }

            if (directory.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(4.dp))
                    Text("Quick Call Contacts", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
                items(directory.take(4), key = { "qc_${it.userId}" }) { contact ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            AvatarMonogram(contact.displayName, contact.avatarColorHex, size = 44.dp, online = contact.onlineStatus == "ONLINE")
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(contact.displayName, style = MaterialTheme.typography.titleSmall)
                                Text(contact.roxyId, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { onStartCall(contact.userId, contact.displayName, contact.avatarColorHex, "VOICE") }) {
                                Icon(Icons.Rounded.Call, contentDescription = "Voice call", tint = MaterialTheme.colorScheme.primary)
                            }
                            IconButton(onClick = { onStartCall(contact.userId, contact.displayName, contact.avatarColorHex, "VIDEO") }) {
                                Icon(Icons.Rounded.Videocam, contentDescription = "Video call", tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }

            item {
                Spacer(Modifier.height(4.dp))
                Text("Recent History", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }

            when (val state = callsState) {
                is UiState.Loading -> item {
                    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                is UiState.Error -> item {
                    RoxyEmptyState("Couldn't load call history", state.message, showIllustration = false)
                }
                is UiState.Success -> {
                    if (state.data.isEmpty()) {
                        item {
                            RoxyEmptyState(
                                title = "No calls yet",
                                subtitle = "Start a voice or HD video call from any encrypted chat or tap the camera icon above.",
                                showIllustration = false,
                            )
                        }
                    } else {
                        items(state.data, key = { it.id }) { call ->
                            CallHistoryRow(
                                call = call,
                                onRedial = { onStartCall(call.peerUserId, call.peerName, call.peerColorHex, call.callType) },
                                onDelete = { viewModel.deleteCall(call.id) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CallHistoryRow(
    call: CallLog,
    onRedial: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            AvatarMonogram(call.peerName, call.peerColorHex, size = 46.dp)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(call.peerName, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    val icon = when (call.direction) {
                        "INCOMING" -> Icons.AutoMirrored.Rounded.CallReceived
                        "MISSED" -> Icons.AutoMirrored.Rounded.CallMissed
                        else -> Icons.AutoMirrored.Rounded.CallMade
                    }
                    Icon(
                        icon,
                        contentDescription = call.direction,
                        tint = if (call.direction == "MISSED") RoxyRed else MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = "${call.callType.replace("_", " ")} · ${formatCallDuration(call.durationSeconds)} · ${formatTimestampShort(call.createdAt)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            IconButton(onClick = onRedial) {
                Icon(
                    if (call.callType == "VOICE") Icons.Rounded.Call else Icons.Rounded.Videocam,
                    contentDescription = "Redial",
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Rounded.Delete, contentDescription = "Delete log", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun ActiveCallScreen(
    peerName: String,
    peerColorHex: String,
    callType: String,
    onEndCall: (durationSeconds: Long) -> Unit,
) {
    var elapsedSeconds by remember { mutableLongStateOf(0L) }
    var muted by remember { mutableStateOf(false) }
    var speakerOn by remember { mutableStateOf(callType != "VOICE") }
    var frontCamera by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            elapsedSeconds++
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(RoxyVioletDeep.copy(alpha = 0.55f), VoidBlack, VoidBlack))
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(28.dp),
    ) {
        Column(
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 48.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.Lock, contentDescription = null, tint = Color(0xFFE0AAFF), modifier = Modifier.size(14.dp))
                Text(
                    text = "End-to-end encrypted ${callType.lowercase().replace("_", " ")} call",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFFE0AAFF),
                )
            }
            Spacer(Modifier.height(36.dp))
            AvatarMonogram(peerName, peerColorHex, size = 104.dp, showRing = true)
            Spacer(Modifier.height(20.dp))
            Text(peerName, style = MaterialTheme.typography.headlineLarge, color = Color.White)
            Spacer(Modifier.height(6.dp))
            Text(
                text = formatCallDuration(elapsedSeconds),
                style = MaterialTheme.typography.titleMedium,
                color = Color.White.copy(alpha = 0.78f),
            )
            Spacer(Modifier.height(14.dp))
            Surface(color = ObsidianSurfaceHigh.copy(alpha = 0.8f), shape = RoundedCornerShape(12.dp)) {
                Text(
                    text = "Call timer & controls active · Media relay awaits WebRTC TURN config",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.7f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }

        Row(
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = { muted = !muted },
                modifier = Modifier.size(56.dp).clip(CircleShape).background(if (muted) RoxyViolet else ObsidianSurfaceHigh),
            ) {
                Icon(if (muted) Icons.Rounded.MicOff else Icons.Rounded.Mic, contentDescription = "Toggle mute", tint = Color.White)
            }
            IconButton(
                onClick = { speakerOn = !speakerOn },
                modifier = Modifier.size(56.dp).clip(CircleShape).background(if (speakerOn) RoxyViolet else ObsidianSurfaceHigh),
            ) {
                Icon(Icons.Rounded.VolumeUp, contentDescription = "Toggle speaker", tint = Color.White)
            }
            if (callType != "VOICE") {
                IconButton(
                    onClick = { frontCamera = !frontCamera },
                    modifier = Modifier.size(56.dp).clip(CircleShape).background(ObsidianSurfaceHigh),
                ) {
                    Icon(Icons.Rounded.Cameraswitch, contentDescription = "Switch camera", tint = Color.White)
                }
            }
            IconButton(
                onClick = { onEndCall(elapsedSeconds) },
                modifier = Modifier.size(64.dp).clip(CircleShape).background(RoxyRed),
            ) {
                Icon(Icons.Rounded.CallEnd, contentDescription = "End call", tint = Color.White, modifier = Modifier.size(28.dp))
            }
        }
    }
}
