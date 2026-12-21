package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.RadioButtonChecked
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.crypto.RoxyCrypto
import com.example.data.PreferencesManager
import com.example.data.RoxyRepository
import com.example.ui.RoxyViewModel
import com.example.ui.screens.ActiveCallScreen
import com.example.ui.screens.AppLockScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CallsScreen
import com.example.ui.screens.ChatDetailScreen
import com.example.ui.screens.ChatsListScreen
import com.example.ui.screens.CommunitiesScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.UpdatesScreen
import com.example.ui.theme.RoxyChatTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class MainTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
) {
    CHATS("Chats", Icons.Rounded.ChatBubble, Icons.Outlined.ChatBubbleOutline, "nav_chats"),
    UPDATES("Updates", Icons.Rounded.RadioButtonChecked, Icons.Outlined.RadioButtonChecked, "nav_updates"),
    COMMUNITIES("Groups", Icons.Rounded.Groups, Icons.Outlined.Groups, "nav_communities"),
    CALLS("Calls", Icons.Rounded.Call, Icons.Outlined.Call, "nav_calls"),
    SETTINGS("Settings", Icons.Rounded.Settings, Icons.Outlined.Settings, "nav_settings"),
}

private data class ActiveCallSession(
    val peerUserId: String,
    val peerName: String,
    val peerColorHex: String,
    val callType: String,
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            RoxyAppRoot()
        }
    }
}

@Composable
private fun RoxyAppRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        RoxyChatTheme(darkTheme = true) {
            AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
        }
    } else {
        key(user.uid) {
            val viewModel: RoxyViewModel = viewModel(
                key = user.uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        val dbId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(dbId)
                        val crypto = RoxyCrypto(app)
                        val repo = RoxyRepository(db, crypto)
                        val prefs = PreferencesManager(app)
                        val email = user.email.orEmpty()
                        val (countryCode, localPhone) = com.example.ui.auth.splitE164Phone(user.phoneNumber.orEmpty())
                        RoxyViewModel(
                            repository = repo,
                            prefs = prefs,
                            currentUserId = user.uid,
                            userEmail = email,
                            userDisplayName = user.displayName ?: if (localPhone.isNotBlank()) "Roxy ${localPhone.takeLast(4)}" else "Roxy Member",
                            isAdminUser = email.equals("sairavi923@gmail.com", ignoreCase = true) && user.isEmailVerified,
                            userCountryCode = countryCode,
                            userPhoneNumber = localPhone,
                        )
                    }
                }
            )
            RoxyAuthenticatedShell(
                viewModel = viewModel,
                onSignedOut = { currentUser = null },
            )
        }
    }
}

@Composable
private fun RoxyAuthenticatedShell(
    viewModel: RoxyViewModel,
    onSignedOut: () -> Unit,
) {
    val localSettings by viewModel.localSettings.collectAsStateWithLifecycle()
    var unlocked by remember { mutableStateOf(false) }
    var currentTab by remember { mutableStateOf(MainTab.CHATS) }
    var openConversationId by remember { mutableStateOf<String?>(null) }
    var activeCall by remember { mutableStateOf<ActiveCallSession?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.toastEvents.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    RoxyChatTheme(darkTheme = localSettings.darkMode) {
        if (localSettings.appLockEnabled && !unlocked) {
            AppLockScreen(
                onVerify = { pin -> viewModel.verifyPin(pin) },
                onUnlocked = { unlocked = true },
            )
            return@RoxyChatTheme
        }

        val call = activeCall
        if (call != null) {
            ActiveCallScreen(
                peerName = call.peerName,
                peerColorHex = call.peerColorHex,
                callType = call.callType,
                onEndCall = { seconds ->
                    viewModel.recordCall(call.peerUserId, call.peerName, call.peerColorHex, call.callType, seconds)
                    activeCall = null
                },
            )
            return@RoxyChatTheme
        }

        val convId = openConversationId
        if (convId != null) {
            ChatDetailScreen(
                conversationId = convId,
                viewModel = viewModel,
                onBack = { openConversationId = null },
                onStartCall = { peerUid, name, color, type ->
                    activeCall = ActiveCallSession(peerUid, name, color, type)
                },
            )
            return@RoxyChatTheme
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 700.dp

            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                containerColor = MaterialTheme.colorScheme.background,
                bottomBar = {
                    if (!useRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            windowInsets = WindowInsets.navigationBars,
                        ) {
                            MainTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label,
                                        )
                                    },
                                    label = { Text(tab.label) },
                                    modifier = Modifier.testTag(tab.testTag),
                                )
                            }
                        }
                    }
                },
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = innerPadding.calculateBottomPadding()),
                ) {
                    if (useRail) {
                        NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                            MainTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label,
                                        )
                                    },
                                    label = { Text(tab.label) },
                                    modifier = Modifier.testTag(tab.testTag),
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        when (currentTab) {
                            MainTab.CHATS -> ChatsListScreen(
                                viewModel = viewModel,
                                onOpenConversation = { openConversationId = it },
                            )
                            MainTab.UPDATES -> UpdatesScreen(
                                viewModel = viewModel,
                                onReplyPrivately = { peerUid, peerName, peerColor ->
                                    viewModel.startDirectChat(peerUid, peerName, peerColor) { cid ->
                                        openConversationId = cid
                                    }
                                },
                            )
                            MainTab.COMMUNITIES -> CommunitiesScreen(viewModel = viewModel)
                            MainTab.CALLS -> CallsScreen(
                                viewModel = viewModel,
                                onStartCall = { peerUid, name, color, type ->
                                    activeCall = ActiveCallSession(peerUid, name, color, type)
                                },
                            )
                            MainTab.SETTINGS -> SettingsScreen(
                                viewModel = viewModel,
                                onSignedOut = onSignedOut,
                            )
                        }
                    }
                }
            }
        }
    }
}
