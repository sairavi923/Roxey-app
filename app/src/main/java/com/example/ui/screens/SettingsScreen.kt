package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardOptions
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ChatWallpaper
import com.example.data.UiState
import com.example.ui.RoxyViewModel
import com.example.ui.auth.signOut
import com.example.ui.components.AvatarMonogram
import com.example.ui.components.RoxySectionHeader
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.RoxyGreenOnline
import com.example.ui.theme.RoxyRed

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: RoxyViewModel,
    onSignedOut: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val privateState by viewModel.privateInfoState.collectAsStateWithLifecycle()
    val localSettings by viewModel.localSettings.collectAsStateWithLifecycle()
    val devicesState by viewModel.devicesState.collectAsStateWithLifecycle()
    val blockedState by viewModel.blockedState.collectAsStateWithLifecycle()
    val reportsState by viewModel.reportsState.collectAsStateWithLifecycle()

    val profile = (profileState as? UiState.Success)?.data
    val privateInfo = (privateState as? UiState.Success)?.data
    val devices = (devicesState as? UiState.Success)?.data.orEmpty()
    val blocked = (blockedState as? UiState.Success)?.data.orEmpty()
    val reports = (reportsState as? UiState.Success)?.data.orEmpty()

    var showEditProfile by remember { mutableStateOf(false) }
    var showPinDialog by remember { mutableStateOf(false) }
    var showAdminDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings", style = MaterialTheme.typography.headlineMedium) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(bottom = 100.dp),
        ) {
            // Profile Card
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .clickable { showEditProfile = true },
                ) {
                    Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        AvatarMonogram(
                            name = profile?.displayName ?: viewModel.userDisplayName.ifBlank { "Roxy" },
                            colorHex = profile?.avatarColorHex ?: "#9D4EDD",
                            size = 58.dp,
                            online = true,
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(profile?.displayName ?: viewModel.userDisplayName.ifBlank { "Roxy Member" }, style = MaterialTheme.typography.titleLarge)
                            Text(
                                text = profile?.roxyId ?: "@roxy",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = profile?.bio ?: "Tap to edit profile & phone number",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(Icons.Rounded.Person, contentDescription = "Edit profile", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            // Appearance & Wallpapers
            item { RoxySectionHeader("APPEARANCE & WALLPAPERS") }
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        SettingSwitchRow(
                            icon = Icons.Rounded.DarkMode,
                            title = "Dark Mode (Obsidian & Violet)",
                            subtitle = "Switch between luxury dark and crisp light mode",
                            checked = localSettings.darkMode,
                            onCheckedChange = { viewModel.setDarkMode(it) },
                        )
                        HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Wallpaper, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(12.dp))
                            Text("Chat Wallpaper", style = MaterialTheme.typography.titleSmall)
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ChatWallpaper.entries.forEach { wall ->
                                FilterChip(
                                    selected = localSettings.wallpaper == wall,
                                    onClick = { viewModel.setWallpaper(wall) },
                                    label = { Text(wall.label.substringBefore(" ")) },
                                )
                            }
                        }
                    }
                }
            }

            // Privacy & Security
            item { RoxySectionHeader("PRIVACY & SECURITY") }
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        SettingSwitchRow(
                            icon = Icons.Rounded.Lock,
                            title = "App Lock (PIN)",
                            subtitle = if (localSettings.appLockEnabled) "Protected with salted SHA-256 PIN" else "Require a 4-digit PIN on launch",
                            checked = localSettings.appLockEnabled,
                            onCheckedChange = { enable ->
                                if (enable) showPinDialog = true else viewModel.disableAppLockPin()
                            },
                        )
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                        SettingSwitchRow(
                            icon = Icons.Rounded.NotificationsOff,
                            title = "Hide Notification Previews",
                            subtitle = "Show 'Encrypted message' instead of body text",
                            checked = privateInfo?.hideNotificationPreviews ?: localSettings.hideNotificationPreviews,
                            onCheckedChange = { hide ->
                                val info = privateInfo
                                viewModel.updatePrivacyAndPhone(
                                    countryCode = info?.countryCode ?: "+1",
                                    phoneNumber = info?.phoneNumber.orEmpty(),
                                    twoStepEnabled = info?.twoStepEnabled ?: false,
                                    hideNotificationPreviews = hide,
                                    disappearingDefaultSeconds = info?.disappearingDefaultSeconds ?: 0L,
                                    wallpaper = localSettings.wallpaper,
                                    darkModeEnabled = localSettings.darkMode,
                                    appLockEnabled = localSettings.appLockEnabled,
                                )
                            },
                        )
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                        SettingSwitchRow(
                            icon = Icons.Rounded.Shield,
                            title = "Two-Step Verification",
                            subtitle = "Extra account verification preference",
                            checked = privateInfo?.twoStepEnabled ?: false,
                            onCheckedChange = { twoStep ->
                                val info = privateInfo
                                viewModel.updatePrivacyAndPhone(
                                    countryCode = info?.countryCode ?: "+1",
                                    phoneNumber = info?.phoneNumber.orEmpty(),
                                    twoStepEnabled = twoStep,
                                    hideNotificationPreviews = info?.hideNotificationPreviews ?: true,
                                    disappearingDefaultSeconds = info?.disappearingDefaultSeconds ?: 0L,
                                    wallpaper = localSettings.wallpaper,
                                    darkModeEnabled = localSettings.darkMode,
                                    appLockEnabled = localSettings.appLockEnabled,
                                )
                            },
                        )
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                        if (profile != null) {
                            SettingSwitchRow(
                                icon = Icons.Rounded.Person,
                                title = "Read Receipts",
                                subtitle = "Let contacts see when you read messages",
                                checked = profile.showReadReceipts,
                                onCheckedChange = { enabled ->
                                    viewModel.updateProfile(
                                        profile.displayName, profile.roxyId, profile.bio,
                                        profile.showLastSeen, profile.showProfilePhoto, enabled, profile.onlineStatus,
                                    )
                                },
                            )
                        }
                    }
                }
            }

            // Active Devices
            item { RoxySectionHeader("ACTIVE DEVICES (${devices.size})") }
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        devices.forEach { dev ->
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                Icon(Icons.Rounded.Devices, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(dev.deviceName, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = if (dev.currentDevice) "${dev.platform} · This device" else dev.platform,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (dev.currentDevice) RoxyGreenOnline else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (!dev.currentDevice) {
                                    IconButton(onClick = { viewModel.removeDevice(dev.id) }) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "Revoke device", tint = RoxyRed)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Blocked Users
            if (blocked.isNotEmpty()) {
                item { RoxySectionHeader("BLOCKED USERS (${blocked.size})") }
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            blocked.forEach { entry ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Block, contentDescription = null, tint = RoxyRed)
                                    Spacer(Modifier.width(10.dp))
                                    Text(entry.blockedName, modifier = Modifier.weight(1f))
                                    TextButton(onClick = { viewModel.unblockUser(entry.blockedUserId) }) {
                                        Text("Unblock")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Admin Moderation Console
            if (viewModel.isAdminUser) {
                item { RoxySectionHeader("ADMINISTRATION") }
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .clickable { showAdminDialog = true }
                            .testTag("open_admin_console"),
                    ) {
                        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Admin Moderation Console", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                Text(
                                    text = "${reports.count { it.status == "OPEN" }} open reports · Admin cannot read E2EE chats",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                        }
                    }
                }
            }

            // Sign Out
            item {
                Spacer(Modifier.height(18.dp))
                OutlinedButton(
                    onClick = { signOut(credentialManager, scope, onSignedOut) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .height(50.dp)
                        .testTag("sign_out_button"),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, tint = RoxyRed)
                    Spacer(Modifier.width(8.dp))
                    Text("Sign Out", color = RoxyRed)
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Roxy Chat v1.0 · ECDH P-256 + AES-256-GCM",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
            }
        }
    }

    if (showEditProfile) {
        var name by remember { mutableStateOf(profile?.displayName ?: viewModel.userDisplayName) }
        var roxyId by remember { mutableStateOf(profile?.roxyId ?: "@roxy") }
        var bio by remember { mutableStateOf(profile?.bio.orEmpty()) }
        var countryCode by remember { mutableStateOf(privateInfo?.countryCode ?: "+1") }
        var phone by remember { mutableStateOf(privateInfo?.phoneNumber.orEmpty()) }

        AlertDialog(
            onDismissRequest = { showEditProfile = false },
            title = { Text("Edit Profile & Phone") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it.take(60) }, label = { Text("Display Name") }, singleLine = true)
                    OutlinedTextField(value = roxyId, onValueChange = { roxyId = it.take(40) }, label = { Text("Unique Roxy ID") }, singleLine = true)
                    OutlinedTextField(value = bio, onValueChange = { bio = it.take(160) }, label = { Text("Bio") })
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = countryCode, onValueChange = { countryCode = it.take(6) }, label = { Text("Code") }, singleLine = true, modifier = Modifier.width(84.dp))
                        OutlinedTextField(
                            value = phone,
                            onValueChange = { phone = it.take(20) },
                            label = { Text("Private Phone") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Text("Your phone number is stored strictly in your private owner-only document.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            dismissButton = { TextButton(onClick = { showEditProfile = false }) { Text("Cancel") } },
            confirmButton = {
                Button(onClick = {
                    viewModel.updateProfile(
                        name, roxyId, bio,
                        profile?.showLastSeen ?: true,
                        profile?.showProfilePhoto ?: true,
                        profile?.showReadReceipts ?: true,
                        profile?.onlineStatus ?: "ONLINE",
                    )
                    viewModel.updatePrivacyAndPhone(
                        countryCode, phone,
                        privateInfo?.twoStepEnabled ?: false,
                        privateInfo?.hideNotificationPreviews ?: true,
                        privateInfo?.disappearingDefaultSeconds ?: 0L,
                        localSettings.wallpaper,
                        localSettings.darkMode,
                        localSettings.appLockEnabled,
                    )
                    showEditProfile = false
                }) { Text("Save") }
            },
        )
    }

    if (showPinDialog) {
        var pin by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text("Set 4-Digit App Lock PIN") },
            text = {
                OutlinedTextField(
                    value = pin,
                    onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) pin = it },
                    label = { Text("4-digit PIN") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                )
            },
            dismissButton = { TextButton(onClick = { showPinDialog = false }) { Text("Cancel") } },
            confirmButton = {
                Button(
                    enabled = pin.length == 4,
                    onClick = {
                        viewModel.enableAppLockPin(pin)
                        showPinDialog = false
                    },
                ) { Text("Enable Lock") }
            },
        )
    }

    if (showAdminDialog) {
        AlertDialog(
            onDismissRequest = { showAdminDialog = false },
            title = { Text("Admin Moderation Console") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(10.dp)) {
                        Text(
                            text = "Zero-access guarantee: Firestore rules block administrators from reading private end-to-end encrypted messages.",
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                    Text("Total Reports: ${reports.size} · Open: ${reports.count { it.status == "OPEN" }}", style = MaterialTheme.typography.titleSmall)
                    if (reports.isEmpty()) {
                        Text("No abuse or spam reports queued.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        reports.take(5).forEach { rep ->
                            Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(10.dp)) {
                                Column(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
                                    Text("${rep.reportedName} · ${rep.reason}", style = MaterialTheme.typography.labelLarge)
                                    Text(rep.details.ifBlank { "No additional details" }, style = MaterialTheme.typography.bodySmall)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text("Status: ${rep.status}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f).align(Alignment.CenterVertically))
                                        TextButton(onClick = { viewModel.moderateReport(rep.id, "REVIEWED") }) { Text("Review") }
                                        TextButton(onClick = { viewModel.moderateReport(rep.id, "ACTIONED") }) { Text("Action") }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showAdminDialog = false }) { Text("Close") } },
        )
    }
}

@Composable
private fun SettingSwitchRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
