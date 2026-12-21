package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val roxyId: String = "",
    val displayName: String = "",
    val bio: String = "",
    val avatarColorHex: String = "#9D4EDD",
    val publicKeyBase64: String = "",
    val onlineStatus: String = "ONLINE",
    val showLastSeen: Boolean = true,
    val showProfilePhoto: Boolean = true,
    val showReadReceipts: Boolean = true,
    @ServerTimestamp val lastSeenAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class UserPrivateInfo(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val countryCode: String = "+1",
    val phoneNumber: String = "",
    val twoStepEnabled: Boolean = false,
    val hideNotificationPreviews: Boolean = true,
    val disappearingDefaultSeconds: Long = 0L,
    val wallpaperKey: String = "OBSIDIAN",
    val darkModeEnabled: Boolean = true,
    val appLockEnabled: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class DirectoryEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val roxyId: String = "",
    val displayName: String = "",
    val bio: String = "",
    val avatarColorHex: String = "#9D4EDD",
    val publicKeyBase64: String = "",
    val onlineStatus: String = "ONLINE",
    val searchable: Boolean = true,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class DeviceSession(
    @DocumentId val id: String = "",
    val userId: String = "",
    val deviceName: String = "",
    val platform: String = "ANDROID",
    val currentDevice: Boolean = false,
    @ServerTimestamp val lastActiveAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class BlockedUser(
    @DocumentId val id: String = "",
    val userId: String = "",
    val blockedUserId: String = "",
    val blockedName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val conversationType: String = "DIRECT",
    val title: String = "",
    val description: String = "",
    val avatarColorHex: String = "#7B2CBF",
    val memberUids: List<String> = emptyList(),
    val adminUids: List<String> = emptyList(),
    val createdBy: String = "",
    val lastMessageLabel: String = "",
    val lastMessageSenderId: String = "",
    @ServerTimestamp val lastMessageAt: Timestamp? = null,
    val disappearingSeconds: Long = 0L,
    val onlyAdminsCanMessage: Boolean = false,
    val typingUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class EncryptedMessage(
    @DocumentId val id: String = "",
    val conversationId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val memberUids: List<String> = emptyList(),
    val messageType: String = "TEXT",
    val ciphertext: String = "",
    val iv: String = "",
    val encryptionAlgorithm: String = "ECDH-P256-AES256GCM",
    val keyFingerprint: String = "",
    val mediaMeta: String = "",
    val replyToMessageId: String = "",
    val replyToPreview: String = "",
    val forwarded: Boolean = false,
    val edited: Boolean = false,
    val deleted: Boolean = false,
    val starredBy: List<String> = emptyList(),
    val readBy: List<String> = emptyList(),
    val reactions: List<String> = emptyList(),
    val expiresAtMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class StatusUpdate(
    @DocumentId val id: String = "",
    val userId: String = "",
    val authorName: String = "",
    val authorColorHex: String = "#9D4EDD",
    val contentType: String = "TEXT",
    val text: String = "",
    val backgroundHex: String = "#240046",
    val privacy: String = "EVERYONE",
    val viewerUids: List<String> = emptyList(),
    val expiresAtMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Community(
    @DocumentId val id: String = "",
    val name: String = "",
    val description: String = "",
    val category: String = "General",
    val avatarColorHex: String = "#7B2CBF",
    val creatorId: String = "",
    val memberUids: List<String> = emptyList(),
    val announcementText: String = "",
    val visibility: String = "PUBLIC",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CallLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val peerUserId: String = "",
    val peerName: String = "",
    val peerColorHex: String = "#7B2CBF",
    val callType: String = "VOICE",
    val direction: String = "OUTGOING",
    val durationSeconds: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AbuseReport(
    @DocumentId val id: String = "",
    val reporterId: String = "",
    val reportedUserId: String = "",
    val reportedName: String = "",
    val reason: String = "",
    val details: String = "",
    val status: String = "OPEN",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
