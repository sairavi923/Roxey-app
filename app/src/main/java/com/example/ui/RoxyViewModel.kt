package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AbuseReport
import com.example.data.BlockedUser
import com.example.data.CallLog
import com.example.data.ChatWallpaper
import com.example.data.Community
import com.example.data.Conversation
import com.example.data.DeviceSession
import com.example.data.DirectoryEntry
import com.example.data.EncryptedMessage
import com.example.data.LocalAppSettings
import com.example.data.PreferencesManager
import com.example.data.RoxyRepository
import com.example.data.StatusUpdate
import com.example.data.UiState
import com.example.data.UserPrivateInfo
import com.example.data.UserProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class RoxyViewModel(
    private val repository: RoxyRepository,
    private val prefs: PreferencesManager,
    val currentUserId: String,
    val userEmail: String,
    val userDisplayName: String,
    val isAdminUser: Boolean,
    val userCountryCode: String = "+91",
    val userPhoneNumber: String = "",
) : ViewModel() {

    private val _toastEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastEvents = _toastEvents.asSharedFlow()

    private val _bootstrapped = MutableStateFlow(false)
    val bootstrapped: StateFlow<Boolean> = _bootstrapped.asStateFlow()

    val localSettings: StateFlow<LocalAppSettings> = prefs.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), LocalAppSettings())

    val profileState: StateFlow<UiState<UserProfile?>> =
        repository.observeProfile(currentUserId).asUiState("Failed to load profile")

    val privateInfoState: StateFlow<UiState<UserPrivateInfo?>> =
        repository.observePrivateInfo(currentUserId).asUiState("Failed to load privacy settings")

    val directoryState: StateFlow<UiState<List<DirectoryEntry>>> =
        repository.observeDirectory(currentUserId).asUiState("Failed to load directory")

    val devicesState: StateFlow<UiState<List<DeviceSession>>> =
        repository.observeDevices(currentUserId).asUiState("Failed to load devices")

    val blockedState: StateFlow<UiState<List<BlockedUser>>> =
        repository.observeBlockedUsers(currentUserId).asUiState("Failed to load blocked list")

    val callsState: StateFlow<UiState<List<CallLog>>> =
        repository.observeCalls(currentUserId).asUiState("Failed to load call history")

    val conversationsState: StateFlow<UiState<List<Conversation>>> =
        repository.observeConversations(currentUserId).asUiState("Failed to load conversations")

    val statusesState: StateFlow<UiState<List<StatusUpdate>>> =
        repository.observeStatuses(currentUserId).asUiState("Failed to load status updates")

    val communitiesState: StateFlow<UiState<List<Community>>> =
        repository.observeCommunities(currentUserId).asUiState("Failed to load communities")

    val reportsState: StateFlow<UiState<List<AbuseReport>>> =
        repository.observeReports(currentUserId, isAdminUser).asUiState("Failed to load reports")

    init {
        viewModelScope.launch {
            val result = repository.ensureUserInitialized(
                displayNameFallback = userDisplayName,
                emailFallback = userEmail,
                countryCodeFallback = userCountryCode,
                phoneNumberFallback = userPhoneNumber,
            )
            _bootstrapped.value = true
            result.onFailure {
                _toastEvents.tryEmit("Account setup warning: ${it.localizedMessage ?: "Retry shortly"}")
            }
        }
    }

    private fun <T> Flow<T>.asUiState(errorFallback: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w("RoxyVM", errorFallback, root)
                emit(UiState.Error(root.localizedMessage ?: errorFallback))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading,
            )

    fun observeMessages(conversationId: String): Flow<UiState<List<EncryptedMessage>>> =
        repository.observeMessages(currentUserId, conversationId)
            .map<List<EncryptedMessage>, UiState<List<EncryptedMessage>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                emit(UiState.Error(root.localizedMessage ?: "Failed to observe messages"))
            }

    fun decryptMessage(
        conversation: Conversation,
        msg: EncryptedMessage,
        peerPublicKeyBase64: String?,
    ): String = repository.decryptMessageForDisplay(currentUserId, conversation, msg, peerPublicKeyBase64)

    fun safetyFingerprint(conversation: Conversation, peerPublicKeyBase64: String?): String =
        repository.getSafetyFingerprint(currentUserId, peerPublicKeyBase64, conversation.id)

    fun currentProfile(): UserProfile? = (profileState.value as? UiState.Success)?.data
    fun currentPrivateInfo(): UserPrivateInfo? = (privateInfoState.value as? UiState.Success)?.data

    fun startDirectChat(
        peerUserId: String,
        peerName: String,
        peerColorHex: String,
        onReady: (String) -> Unit,
    ) {
        viewModelScope.launch {
            val defaultTimer = currentPrivateInfo()?.disappearingDefaultSeconds ?: 0L
            repository.createDirectConversation(peerUserId, peerName, peerColorHex, defaultTimer)
                .onSuccess { convId -> onReady(convId) }
                .onFailure { _toastEvents.tryEmit(it.localizedMessage ?: "Could not open chat") }
        }
    }

    fun createGroup(
        title: String,
        description: String,
        memberUids: List<String>,
        onReady: (String) -> Unit,
    ) {
        viewModelScope.launch {
            repository.createGroupConversation(title, description, memberUids)
                .onSuccess { convId ->
                    _toastEvents.tryEmit("Encrypted group created")
                    onReady(convId)
                }
                .onFailure { _toastEvents.tryEmit(it.localizedMessage ?: "Could not create group") }
        }
    }

    fun sendMessage(
        conversation: Conversation,
        plaintext: String,
        peerPublicKeyBase64: String?,
        messageType: String = "TEXT",
        mediaMeta: String = "",
        replyToMessageId: String = "",
        replyToPreview: String = "",
        forwarded: Boolean = false,
    ) {
        viewModelScope.launch {
            val senderName = currentProfile()?.displayName ?: userDisplayName.ifBlank { "Roxy Member" }
            repository.sendEncryptedMessage(
                conversation = conversation,
                senderName = senderName,
                plaintext = plaintext,
                peerPublicKeyBase64 = peerPublicKeyBase64,
                messageType = messageType,
                mediaMeta = mediaMeta,
                replyToMessageId = replyToMessageId,
                replyToPreview = replyToPreview,
                forwarded = forwarded,
            ).onFailure {
                _toastEvents.tryEmit(it.localizedMessage ?: "Failed to send encrypted message")
            }
        }
    }

    fun editMessage(
        conversation: Conversation,
        messageId: String,
        newText: String,
        peerPublicKeyBase64: String?,
    ) {
        viewModelScope.launch {
            repository.editMessage(conversation, messageId, newText, peerPublicKeyBase64)
                .onSuccess { _toastEvents.tryEmit("Message edited") }
                .onFailure { _toastEvents.tryEmit(it.localizedMessage ?: "Could not edit message") }
        }
    }

    fun deleteMessage(conversationId: String, messageId: String) {
        viewModelScope.launch {
            repository.softDeleteMessage(conversationId, messageId)
                .onSuccess { _toastEvents.tryEmit("Message deleted") }
                .onFailure { _toastEvents.tryEmit(it.localizedMessage ?: "Could not delete message") }
        }
    }

    fun toggleStar(conversationId: String, msg: EncryptedMessage) {
        viewModelScope.launch {
            repository.toggleStarMessage(conversationId, msg)
                .onFailure { _toastEvents.tryEmit("Could not update star") }
        }
    }

    fun toggleReaction(conversationId: String, msg: EncryptedMessage, emoji: String) {
        viewModelScope.launch {
            repository.toggleReaction(conversationId, msg, emoji)
                .onFailure { _toastEvents.tryEmit("Could not react") }
        }
    }

    fun setDisappearingTimer(conversationId: String, seconds: Long) {
        viewModelScope.launch {
            repository.updateConversationDisappearing(conversationId, seconds)
                .onSuccess {
                    val label = if (seconds == 0L) "Off" else if (seconds == 86400L) "24h" else "7d"
                    _toastEvents.tryEmit("Disappearing messages: $label")
                }
                .onFailure { _toastEvents.tryEmit("Could not update timer") }
        }
    }

    fun postStatus(text: String, backgroundHex: String, privacy: String) {
        viewModelScope.launch {
            val profile = currentProfile()
            repository.postStatus(
                authorName = profile?.displayName ?: userDisplayName.ifBlank { "Roxy Member" },
                authorColorHex = profile?.avatarColorHex ?: "#9D4EDD",
                text = text,
                backgroundHex = backgroundHex,
                privacy = privacy,
            ).onSuccess { _toastEvents.tryEmit("Status posted (24h)") }
                .onFailure { _toastEvents.tryEmit(it.localizedMessage ?: "Could not post status") }
        }
    }

    fun markStatusViewed(status: StatusUpdate) {
        viewModelScope.launch { repository.markStatusViewed(status) }
    }

    fun deleteStatus(statusId: String) {
        viewModelScope.launch {
            repository.deleteStatus(statusId)
                .onSuccess { _toastEvents.tryEmit("Status deleted") }
        }
    }

    fun createCommunity(name: String, description: String, category: String, announcement: String) {
        viewModelScope.launch {
            repository.createCommunity(name, description, category, announcement)
                .onSuccess { _toastEvents.tryEmit("Community created") }
                .onFailure { _toastEvents.tryEmit(it.localizedMessage ?: "Could not create community") }
        }
    }

    fun toggleJoinCommunity(community: Community) {
        viewModelScope.launch {
            repository.toggleCommunityMembership(community)
                .onSuccess {
                    val joined = currentUserId !in community.memberUids
                    _toastEvents.tryEmit(if (joined) "Joined ${community.name}" else "Left ${community.name}")
                }
        }
    }

    fun recordCall(peerUserId: String, peerName: String, peerColorHex: String, callType: String, durationSeconds: Long) {
        viewModelScope.launch {
            repository.logCall(peerUserId, peerName, peerColorHex, callType, "OUTGOING", durationSeconds)
        }
    }

    fun deleteCall(callId: String) {
        viewModelScope.launch { repository.deleteCallLog(callId) }
    }

    fun updateProfile(
        displayName: String,
        roxyId: String,
        bio: String,
        showLastSeen: Boolean,
        showProfilePhoto: Boolean,
        showReadReceipts: Boolean,
        onlineStatus: String,
    ) {
        viewModelScope.launch {
            repository.updateProfile(displayName, roxyId, bio, showLastSeen, showProfilePhoto, showReadReceipts, onlineStatus)
                .onSuccess { _toastEvents.tryEmit("Profile saved") }
                .onFailure { _toastEvents.tryEmit(it.localizedMessage ?: "Could not save profile") }
        }
    }

    fun updatePrivacyAndPhone(
        countryCode: String,
        phoneNumber: String,
        twoStepEnabled: Boolean,
        hideNotificationPreviews: Boolean,
        disappearingDefaultSeconds: Long,
        wallpaper: ChatWallpaper,
        darkModeEnabled: Boolean,
        appLockEnabled: Boolean,
    ) {
        viewModelScope.launch {
            prefs.setDarkMode(darkModeEnabled)
            prefs.setWallpaper(wallpaper)
            prefs.setHideNotificationPreviews(hideNotificationPreviews)
            repository.updatePrivateInfo(
                countryCode = countryCode,
                phoneNumber = phoneNumber,
                twoStepEnabled = twoStepEnabled,
                hideNotificationPreviews = hideNotificationPreviews,
                disappearingDefaultSeconds = disappearingDefaultSeconds,
                wallpaperKey = wallpaper.name,
                darkModeEnabled = darkModeEnabled,
                appLockEnabled = appLockEnabled,
            ).onSuccess { _toastEvents.tryEmit("Settings updated") }
                .onFailure { _toastEvents.tryEmit(it.localizedMessage ?: "Failed to sync settings") }
        }
    }

    fun setDarkMode(enabled: Boolean) {
        viewModelScope.launch {
            prefs.setDarkMode(enabled)
            currentPrivateInfo()?.let { info ->
                repository.updatePrivateInfo(
                    info.countryCode, info.phoneNumber, info.twoStepEnabled,
                    info.hideNotificationPreviews, info.disappearingDefaultSeconds,
                    info.wallpaperKey, enabled, info.appLockEnabled,
                )
            }
        }
    }

    fun setWallpaper(wallpaper: ChatWallpaper) {
        viewModelScope.launch {
            prefs.setWallpaper(wallpaper)
            currentPrivateInfo()?.let { info ->
                repository.updatePrivateInfo(
                    info.countryCode, info.phoneNumber, info.twoStepEnabled,
                    info.hideNotificationPreviews, info.disappearingDefaultSeconds,
                    wallpaper.name, info.darkModeEnabled, info.appLockEnabled,
                )
            }
            _toastEvents.tryEmit("Wallpaper: ${wallpaper.label}")
        }
    }

    fun enableAppLockPin(pin: String) {
        viewModelScope.launch {
            prefs.setAppLockPin(pin)
            _toastEvents.tryEmit("App Lock PIN enabled")
        }
    }

    fun disableAppLockPin() {
        viewModelScope.launch {
            prefs.disableAppLock()
            _toastEvents.tryEmit("App Lock disabled")
        }
    }

    fun verifyPin(pin: String): Boolean = prefs.verifyPin(pin, localSettings.value)

    fun setDirectorySearchable(searchable: Boolean) {
        viewModelScope.launch {
            repository.updateDirectorySearchable(searchable)
                .onSuccess { _toastEvents.tryEmit(if (searchable) "Discoverable in directory" else "Hidden from directory") }
        }
    }

    fun removeDevice(deviceId: String) {
        viewModelScope.launch {
            repository.removeDevice(deviceId)
                .onSuccess { _toastEvents.tryEmit("Device revoked") }
        }
    }

    fun blockUser(targetUid: String, targetName: String) {
        viewModelScope.launch {
            repository.blockUser(targetUid, targetName)
                .onSuccess { _toastEvents.tryEmit("$targetName blocked") }
        }
    }

    fun unblockUser(targetUid: String) {
        viewModelScope.launch {
            repository.unblockUser(targetUid)
                .onSuccess { _toastEvents.tryEmit("User unblocked") }
        }
    }

    fun submitAbuseReport(reportedUserId: String, reportedName: String, reason: String, details: String) {
        viewModelScope.launch {
            repository.submitReport(reportedUserId, reportedName, reason, details)
                .onSuccess { _toastEvents.tryEmit("Report submitted without private message content") }
                .onFailure { _toastEvents.tryEmit(it.localizedMessage ?: "Report failed") }
        }
    }

    fun moderateReport(reportId: String, status: String) {
        viewModelScope.launch {
            repository.updateReportStatus(reportId, status)
                .onSuccess { _toastEvents.tryEmit("Report marked $status") }
                .onFailure { _toastEvents.tryEmit(it.localizedMessage ?: "Action denied") }
        }
    }

    fun showMessage(msg: String) {
        _toastEvents.tryEmit(msg)
    }
}
