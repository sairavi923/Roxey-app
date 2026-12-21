package com.example.data

import android.content.Context
import android.os.Build
import com.example.R
import com.example.crypto.RoxyCrypto
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.Firebase
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class RoxyRepository(
    private val db: FirebaseFirestore,
    private val crypto: RoxyCrypto,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        crypto = RoxyCrypto(context.applicationContext),
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Roxy Chat.")

    private fun sanitizeId(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(100)

    private fun <T> Flow<T>.guardFirestore(
        uid: String,
        operation: OperationType,
        path: String,
    ): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val ex = firestoreError ?: (error as? Exception)
        if (ex != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(ex, operation, path)
        }
        throw error
    }

    // --- Identity & Profile Bootstrap ---

    suspend fun ensureUserInitialized(
        displayNameFallback: String,
        emailFallback: String,
        countryCodeFallback: String = "+91",
        phoneNumberFallback: String = "",
    ): Result<UserProfile> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val userRef = db.collection("users").document(uid)
            path = userRef.path
            val publicKeyB64 = crypto.getPublicKeyBase64(uid)
            val snapshot = userRef.get().await()

            val profile = if (!snapshot.exists()) {
                val safeName = displayNameFallback.trim().ifBlank { "Roxy Member" }.take(60)
                val shortId = uid.take(6).lowercase()
                val roxyId = "@roxy_$shortId"
                val color = AVATAR_PALETTE[kotlin.math.abs(uid.hashCode()) % AVATAR_PALETTE.size]
                val payload = mapOf(
                    "userId" to uid,
                    "roxyId" to roxyId,
                    "displayName" to safeName,
                    "bio" to "Encrypted on Roxy Chat",
                    "avatarColorHex" to color,
                    "publicKeyBase64" to publicKeyB64,
                    "onlineStatus" to "ONLINE",
                    "showLastSeen" to true,
                    "showProfilePhoto" to true,
                    "showReadReceipts" to true,
                    "lastSeenAt" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                userRef.set(payload).await()
                UserProfile(
                    id = uid,
                    userId = uid,
                    roxyId = roxyId,
                    displayName = safeName,
                    bio = "Encrypted on Roxy Chat",
                    avatarColorHex = color,
                    publicKeyBase64 = publicKeyB64,
                    onlineStatus = "ONLINE",
                )
            } else {
                val existing = snapshot.toObject(
                    UserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                ) ?: UserProfile(id = uid, userId = uid, displayName = displayNameFallback.ifBlank { "Roxy Member" })
                userRef.update(
                    mapOf(
                        "publicKeyBase64" to publicKeyB64,
                        "lastSeenAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
                existing.copy(publicKeyBase64 = publicKeyB64)
            }

            // Ensure private PII doc exists
            val privateRef = userRef.collection("private").document("info")
            val privateSnap = privateRef.get().await()
            if (!privateSnap.exists()) {
                privateRef.set(
                    mapOf(
                        "userId" to uid,
                        "email" to emailFallback.take(120),
                        "countryCode" to countryCodeFallback.take(8).ifBlank { "+91" },
                        "phoneNumber" to phoneNumberFallback.take(24),
                        "twoStepEnabled" to false,
                        "hideNotificationPreviews" to true,
                        "disappearingDefaultSeconds" to 0L,
                        "wallpaperKey" to "OBSIDIAN",
                        "darkModeEnabled" to true,
                        "appLockEnabled" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else if (phoneNumberFallback.isNotBlank()) {
                privateRef.update(
                    mapOf(
                        "countryCode" to countryCodeFallback.take(8).ifBlank { "+91" },
                        "phoneNumber" to phoneNumberFallback.take(24),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }

            // Ensure directory opt-in entry exists (ZERO PII)
            val dirRef = db.collection("directory").document(uid)
            val dirSnap = dirRef.get().await()
            if (!dirSnap.exists()) {
                dirRef.set(
                    mapOf(
                        "userId" to uid,
                        "roxyId" to profile.roxyId,
                        "displayName" to profile.displayName,
                        "bio" to profile.bio,
                        "avatarColorHex" to profile.avatarColorHex,
                        "publicKeyBase64" to publicKeyB64,
                        "onlineStatus" to profile.onlineStatus,
                        "searchable" to true,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                dirRef.update(
                    mapOf(
                        "publicKeyBase64" to publicKeyB64,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }

            // Register current Android device session
            val deviceId = sanitizeId("android_${Build.MODEL}_${uid.take(6)}")
            val devRef = userRef.collection("devices").document(deviceId)
            val devSnap = devRef.get().await()
            val modelName = "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}".take(80)
            if (!devSnap.exists()) {
                devRef.set(
                    mapOf(
                        "userId" to uid,
                        "deviceName" to modelName,
                        "platform" to "ANDROID",
                        "currentDevice" to true,
                        "lastActiveAt" to FieldValue.serverTimestamp(),
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                devRef.update(
                    mapOf(
                        "deviceName" to modelName,
                        "currentDevice" to true,
                        "lastActiveAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }

            Result.success(profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- Real-time Observers ---

    fun observeProfile(uid: String): Flow<UserProfile?> = flow {
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    else null
                }
                .guardFirestore(uid, OperationType.GET, path)
        )
    }

    fun observePrivateInfo(uid: String): Flow<UserPrivateInfo?> = flow {
        val path = "users/$uid/private/info"
        emitAll(
            db.collection("users").document(uid).collection("private").document("info")
                .snapshots()
                .map { snap ->
                    if (snap.exists()) snap.toObject(UserPrivateInfo::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    else null
                }
                .guardFirestore(uid, OperationType.GET, path)
        )
    }

    fun observeDirectory(uid: String): Flow<List<DirectoryEntry>> = flow {
        val path = "directory"
        emitAll(
            db.collection("directory")
                .whereEqualTo("searchable", true)
                .snapshots()
                .map { snap ->
                    snap.toObjects(DirectoryEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.displayName.lowercase() }
                }
                .guardFirestore(uid, OperationType.LIST, path)
        )
    }

    fun observeDevices(uid: String): Flow<List<DeviceSession>> = flow {
        val path = "users/$uid/devices"
        emitAll(
            db.collection("users").document(uid).collection("devices")
                .snapshots()
                .map { snap ->
                    snap.toObjects(DeviceSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.currentDevice }
                }
                .guardFirestore(uid, OperationType.LIST, path)
        )
    }

    fun observeBlockedUsers(uid: String): Flow<List<BlockedUser>> = flow {
        val path = "users/$uid/blocked"
        emitAll(
            db.collection("users").document(uid).collection("blocked")
                .snapshots()
                .map { snap ->
                    snap.toObjects(BlockedUser::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .guardFirestore(uid, OperationType.LIST, path)
        )
    }

    fun observeCalls(uid: String): Flow<List<CallLog>> = flow {
        val path = "users/$uid/calls"
        emitAll(
            db.collection("users").document(uid).collection("calls")
                .snapshots()
                .map { snap ->
                    snap.toObjects(CallLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .guardFirestore(uid, OperationType.LIST, path)
        )
    }

    fun observeConversations(uid: String): Flow<List<Conversation>> = flow {
        val path = "conversations"
        emitAll(
            db.collection("conversations")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { (it.lastMessageAt ?: it.updatedAt ?: it.createdAt)?.toDate()?.time ?: 0L }
                }
                .guardFirestore(uid, OperationType.LIST, path)
        )
    }

    fun observeMessages(uid: String, conversationId: String): Flow<List<EncryptedMessage>> = flow {
        val path = "conversations/$conversationId/messages"
        emitAll(
            db.collection("conversations").document(conversationId).collection("messages")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    val nowMs = System.currentTimeMillis()
                    snap.toObjects(EncryptedMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.expiresAtMs == 0L || it.expiresAtMs > nowMs }
                        .sortedBy { it.createdAt?.toDate()?.time ?: 0L }
                }
                .guardFirestore(uid, OperationType.LIST, path)
        )
    }

    fun observeStatuses(uid: String): Flow<List<StatusUpdate>> {
        val publicFlow = db.collection("statuses")
            .whereEqualTo("privacy", "EVERYONE")
            .snapshots()
            .map { snap -> snap.toObjects(StatusUpdate::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .guardFirestore(uid, OperationType.LIST, "statuses")
        val ownFlow = db.collection("statuses")
            .whereEqualTo("userId", uid)
            .snapshots()
            .map { snap -> snap.toObjects(StatusUpdate::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .guardFirestore(uid, OperationType.LIST, "statuses")
        return combine(publicFlow, ownFlow) { pub, own ->
            val nowMs = System.currentTimeMillis()
            (pub + own)
                .distinctBy { it.id }
                .filter { it.expiresAtMs > nowMs }
                .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
        }
    }

    fun observeCommunities(uid: String): Flow<List<Community>> {
        val publicFlow = db.collection("communities")
            .whereEqualTo("visibility", "PUBLIC")
            .snapshots()
            .map { snap -> snap.toObjects(Community::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .guardFirestore(uid, OperationType.LIST, "communities")
        val memberFlow = db.collection("communities")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap -> snap.toObjects(Community::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .guardFirestore(uid, OperationType.LIST, "communities")
        return combine(publicFlow, memberFlow) { pub, mem ->
            (pub + mem)
                .distinctBy { it.id }
                .sortedByDescending { it.memberUids.size }
        }
    }

    fun observeReports(uid: String, adminAccess: Boolean): Flow<List<AbuseReport>> = flow {
        val path = "reports"
        val query = if (adminAccess) {
            db.collection("reports")
        } else {
            db.collection("reports").whereEqualTo("reporterId", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(AbuseReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .guardFirestore(uid, OperationType.LIST, path)
        )
    }

    // --- Profile & Privacy Mutations ---

    suspend fun updateProfile(
        displayName: String,
        roxyId: String,
        bio: String,
        showLastSeen: Boolean,
        showProfilePhoto: Boolean,
        showReadReceipts: Boolean,
        onlineStatus: String,
    ): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val cleanName = displayName.trim().take(60)
            val cleanId = roxyId.trim().let { if (it.startsWith("@")) it else "@$it" }.take(40)
            val cleanBio = bio.trim().take(160)
            require(cleanName.isNotBlank()) { "Display name cannot be empty" }
            require(cleanId.length >= 3) { "Roxy ID must be at least 3 characters" }
            val safeStatus = if (onlineStatus in listOf("ONLINE", "AWAY", "HIDDEN")) onlineStatus else "ONLINE"

            path = "users/$uid"
            db.collection("users").document(uid).update(
                mapOf(
                    "displayName" to cleanName,
                    "roxyId" to cleanId,
                    "bio" to cleanBio,
                    "showLastSeen" to showLastSeen,
                    "showProfilePhoto" to showProfilePhoto,
                    "showReadReceipts" to showReadReceipts,
                    "onlineStatus" to safeStatus,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            db.collection("directory").document(uid).update(
                mapOf(
                    "displayName" to cleanName,
                    "roxyId" to cleanId,
                    "bio" to cleanBio,
                    "onlineStatus" to safeStatus,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePrivateInfo(
        countryCode: String,
        phoneNumber: String,
        twoStepEnabled: Boolean,
        hideNotificationPreviews: Boolean,
        disappearingDefaultSeconds: Long,
        wallpaperKey: String,
        darkModeEnabled: Boolean,
        appLockEnabled: Boolean,
    ): Result<Unit> {
        var path = "users/private"
        return try {
            val uid = requireUserId()
            path = "users/$uid/private/info"
            val safeWall = if (wallpaperKey in listOf("OBSIDIAN", "AURORA", "MINIMAL")) wallpaperKey else "OBSIDIAN"
            db.collection("users").document(uid).collection("private").document("info").update(
                mapOf(
                    "countryCode" to countryCode.trim().take(8),
                    "phoneNumber" to phoneNumber.trim().take(24),
                    "twoStepEnabled" to twoStepEnabled,
                    "hideNotificationPreviews" to hideNotificationPreviews,
                    "disappearingDefaultSeconds" to disappearingDefaultSeconds.coerceIn(0L, 7776000L),
                    "wallpaperKey" to safeWall,
                    "darkModeEnabled" to darkModeEnabled,
                    "appLockEnabled" to appLockEnabled,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateDirectorySearchable(searchable: Boolean): Result<Unit> {
        var path = "directory"
        return try {
            val uid = requireUserId()
            path = "directory/$uid"
            db.collection("directory").document(uid).update(
                mapOf(
                    "searchable" to searchable,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun removeDevice(deviceId: String): Result<Unit> {
        var path = "users/devices"
        return try {
            val uid = requireUserId()
            path = "users/$uid/devices/$deviceId"
            db.collection("users").document(uid).collection("devices").document(deviceId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun blockUser(blockedUserId: String, blockedName: String): Result<Unit> {
        var path = "users/blocked"
        return try {
            val uid = requireUserId()
            val cleanTarget = sanitizeId(blockedUserId)
            path = "users/$uid/blocked/$cleanTarget"
            db.collection("users").document(uid).collection("blocked").document(cleanTarget).set(
                mapOf(
                    "userId" to uid,
                    "blockedUserId" to blockedUserId.take(128),
                    "blockedName" to blockedName.take(60),
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun unblockUser(blockedUserId: String): Result<Unit> {
        var path = "users/blocked"
        return try {
            val uid = requireUserId()
            val cleanTarget = sanitizeId(blockedUserId)
            path = "users/$uid/blocked/$cleanTarget"
            db.collection("users").document(uid).collection("blocked").document(cleanTarget).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Conversations & E2EE Messaging ---

    suspend fun createDirectConversation(
        peerUserId: String,
        peerDisplayName: String,
        peerColorHex: String,
        defaultDisappearingSeconds: Long = 0L,
    ): Result<String> {
        var path = "conversations"
        return try {
            val uid = requireUserId()
            val members = if (peerUserId == uid) listOf(uid) else listOf(uid, peerUserId).sorted()
            val convId = if (peerUserId == uid) {
                sanitizeId("vault_$uid")
            } else {
                sanitizeId("dm_${members[0].take(18)}_${members[1].take(18)}")
            }
            val ref = db.collection("conversations").document(convId)
            path = ref.path
            val snap = ref.get().await()
            if (!snap.exists()) {
                val title = if (peerUserId == uid) "Encrypted Vault" else peerDisplayName.take(80)
                ref.set(
                    mapOf(
                        "conversationType" to "DIRECT",
                        "title" to title,
                        "description" to if (peerUserId == uid) "Private encrypted notes synced to your devices" else "",
                        "avatarColorHex" to peerColorHex.take(10).ifBlank { "#9D4EDD" },
                        "memberUids" to members,
                        "adminUids" to members,
                        "createdBy" to uid,
                        "lastMessageLabel" to "End-to-end encrypted",
                        "lastMessageSenderId" to uid,
                        "lastMessageAt" to FieldValue.serverTimestamp(),
                        "disappearingSeconds" to defaultDisappearingSeconds.coerceIn(0L, 7776000L),
                        "onlyAdminsCanMessage" to false,
                        "typingUid" to "",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(convId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun createGroupConversation(
        title: String,
        description: String,
        memberUids: List<String>,
        avatarColorHex: String = "#7B2CBF",
    ): Result<String> {
        var path = "conversations"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(80)
            require(cleanTitle.isNotBlank()) { "Group name is required" }
            val convId = sanitizeId("grp_${UUID.randomUUID().toString().replace("-", "").take(20)}")
            val members = (memberUids + uid).distinct().take(50)
            val ref = db.collection("conversations").document(convId)
            path = ref.path
            ref.set(
                mapOf(
                    "conversationType" to "GROUP",
                    "title" to cleanTitle,
                    "description" to description.trim().take(240),
                    "avatarColorHex" to avatarColorHex.take(10),
                    "memberUids" to members,
                    "adminUids" to listOf(uid),
                    "createdBy" to uid,
                    "lastMessageLabel" to "Group created · Encrypted",
                    "lastMessageSenderId" to uid,
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "disappearingSeconds" to 0L,
                    "onlyAdminsCanMessage" to false,
                    "typingUid" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(convId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun sendEncryptedMessage(
        conversation: Conversation,
        senderName: String,
        plaintext: String,
        peerPublicKeyBase64: String?,
        messageType: String = "TEXT",
        mediaMeta: String = "",
        replyToMessageId: String = "",
        replyToPreview: String = "",
        forwarded: Boolean = false,
    ): Result<Unit> {
        var path = "conversations/${conversation.id}/messages"
        return try {
            val uid = requireUserId()
            val body = plaintext.trim()
            require(body.isNotEmpty()) { "Message cannot be empty" }
            val safeType = if (messageType in listOf("TEXT", "VOICE", "MEDIA", "FILE", "SYSTEM")) messageType else "TEXT"

            val encrypted = crypto.encryptForDirectOrGroup(
                userId = uid,
                conversationId = conversation.id,
                plaintext = body.take(1800),
                peerPublicKeyBase64 = if (conversation.conversationType == "DIRECT") peerPublicKeyBase64 else null,
            )

            val msgId = sanitizeId("m_${UUID.randomUUID().toString().replace("-", "").take(20)}")
            val expiresMs = if (conversation.disappearingSeconds > 0L) {
                System.currentTimeMillis() + (conversation.disappearingSeconds * 1000L)
            } else {
                0L
            }

            val payload = mapOf(
                "conversationId" to conversation.id,
                "senderId" to uid,
                "senderName" to senderName.take(60),
                "memberUids" to conversation.memberUids.take(50),
                "messageType" to safeType,
                "ciphertext" to encrypted.ciphertextBase64,
                "iv" to encrypted.ivBase64,
                "encryptionAlgorithm" to encrypted.algorithm,
                "keyFingerprint" to encrypted.fingerprint.take(64),
                "mediaMeta" to mediaMeta.take(240),
                "replyToMessageId" to replyToMessageId.take(128),
                "replyToPreview" to replyToPreview.take(120),
                "forwarded" to forwarded,
                "edited" to false,
                "deleted" to false,
                "starredBy" to emptyList<String>(),
                "readBy" to listOf(uid),
                "reactions" to emptyList<String>(),
                "expiresAtMs" to expiresMs,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )

            val msgRef = db.collection("conversations").document(conversation.id).collection("messages").document(msgId)
            path = msgRef.path
            msgRef.set(payload).await()

            val summaryLabel = when (safeType) {
                "VOICE" -> "Encrypted voice note"
                "MEDIA" -> "Encrypted photo/media"
                "FILE" -> "Encrypted document"
                else -> "Encrypted message"
            }
            db.collection("conversations").document(conversation.id).update(
                mapOf(
                    "lastMessageLabel" to summaryLabel,
                    "lastMessageSenderId" to uid,
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "typingUid" to "",
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun decryptMessageForDisplay(
        uid: String,
        conversation: Conversation,
        msg: EncryptedMessage,
        peerPublicKeyBase64: String?,
    ): String {
        if (msg.deleted) return "This message was deleted"
        return crypto.decryptMessage(
            userId = uid,
            conversationId = conversation.id,
            ciphertextBase64 = msg.ciphertext,
            ivBase64 = msg.iv,
            algorithm = msg.encryptionAlgorithm,
            peerPublicKeyBase64 = if (conversation.conversationType == "DIRECT") peerPublicKeyBase64 else null,
        )
    }

    fun getSafetyFingerprint(uid: String, peerPublicKeyBase64: String?, conversationId: String): String {
        return if (!peerPublicKeyBase64.isNullOrBlank()) {
            crypto.computeFingerprint(crypto.getPublicKeyBase64(uid), peerPublicKeyBase64)
        } else {
            crypto.computeFingerprint(conversationId)
        }
    }

    suspend fun editMessage(
        conversation: Conversation,
        messageId: String,
        newPlaintext: String,
        peerPublicKeyBase64: String?,
    ): Result<Unit> {
        var path = "conversations/${conversation.id}/messages/$messageId"
        return try {
            val uid = requireUserId()
            val encrypted = crypto.encryptForDirectOrGroup(
                userId = uid,
                conversationId = conversation.id,
                plaintext = newPlaintext.trim().take(1800),
                peerPublicKeyBase64 = if (conversation.conversationType == "DIRECT") peerPublicKeyBase64 else null,
            )
            db.collection("conversations").document(conversation.id)
                .collection("messages").document(messageId)
                .update(
                    mapOf(
                        "ciphertext" to encrypted.ciphertextBase64,
                        "iv" to encrypted.ivBase64,
                        "edited" to true,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun softDeleteMessage(conversationId: String, messageId: String): Result<Unit> {
        var path = "conversations/$conversationId/messages/$messageId"
        return try {
            requireUserId()
            db.collection("conversations").document(conversationId)
                .collection("messages").document(messageId)
                .update(
                    mapOf(
                        "ciphertext" to "REVOKED",
                        "iv" to "REVOKED",
                        "deleted" to true,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleStarMessage(conversationId: String, msg: EncryptedMessage): Result<Unit> {
        val path = "conversations/$conversationId/messages/${msg.id}"
        return try {
            val uid = requireUserId()
            val next = if (uid in msg.starredBy) msg.starredBy - uid else (msg.starredBy + uid).distinct().take(50)
            db.collection("conversations").document(conversationId)
                .collection("messages").document(msg.id)
                .update(
                    mapOf(
                        "starredBy" to next,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleReaction(conversationId: String, msg: EncryptedMessage, emoji: String): Result<Unit> {
        val path = "conversations/$conversationId/messages/${msg.id}"
        return try {
            val uid = requireUserId()
            val token = "$emoji:$uid"
            val next = if (token in msg.reactions) {
                msg.reactions - token
            } else {
                (msg.reactions.filterNot { it.endsWith(":$uid") } + token).take(50)
            }
            db.collection("conversations").document(conversationId)
                .collection("messages").document(msg.id)
                .update(
                    mapOf(
                        "reactions" to next,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateTypingStatus(conversationId: String, typing: Boolean): Result<Unit> {
        val path = "conversations/$conversationId"
        return try {
            val uid = requireUserId()
            db.collection("conversations").document(conversationId)
                .update(
                    mapOf(
                        "typingUid" to if (typing) uid else "",
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateConversationDisappearing(conversationId: String, seconds: Long): Result<Unit> {
        val path = "conversations/$conversationId"
        return try {
            requireUserId()
            db.collection("conversations").document(conversationId)
                .update(
                    mapOf(
                        "disappearingSeconds" to seconds.coerceIn(0L, 7776000L),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Statuses / Stories (24h) ---

    suspend fun postStatus(
        authorName: String,
        authorColorHex: String,
        text: String,
        backgroundHex: String,
        privacy: String = "EVERYONE",
    ): Result<Unit> {
        var path = "statuses"
        return try {
            val uid = requireUserId()
            val cleanText = text.trim().take(400)
            require(cleanText.isNotBlank()) { "Status text cannot be empty" }
            val statusId = sanitizeId("st_${UUID.randomUUID().toString().replace("-", "").take(18)}")
            val ref = db.collection("statuses").document(statusId)
            path = ref.path
            ref.set(
                mapOf(
                    "userId" to uid,
                    "authorName" to authorName.take(60).ifBlank { "Roxy Member" },
                    "authorColorHex" to authorColorHex.take(10),
                    "contentType" to "TEXT",
                    "text" to cleanText,
                    "backgroundHex" to backgroundHex.take(10),
                    "privacy" to if (privacy == "CONTACTS") "CONTACTS" else "EVERYONE",
                    "viewerUids" to emptyList<String>(),
                    "expiresAtMs" to (System.currentTimeMillis() + 86_400_000L),
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun markStatusViewed(status: StatusUpdate): Result<Unit> {
        val path = "statuses/${status.id}"
        return try {
            val uid = requireUserId()
            if (uid in status.viewerUids || status.userId == uid) return Result.success(Unit)
            val next = (status.viewerUids + uid).distinct().take(100)
            db.collection("statuses").document(status.id).update(mapOf("viewerUids" to next)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteStatus(statusId: String): Result<Unit> {
        val path = "statuses/$statusId"
        return try {
            requireUserId()
            db.collection("statuses").document(statusId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Communities ---

    suspend fun createCommunity(
        name: String,
        description: String,
        category: String,
        announcementText: String,
        visibility: String = "PUBLIC",
    ): Result<Unit> {
        var path = "communities"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(80)
            require(cleanName.isNotBlank()) { "Community name required" }
            val id = sanitizeId("cm_${UUID.randomUUID().toString().replace("-", "").take(18)}")
            val ref = db.collection("communities").document(id)
            path = ref.path
            val color = AVATAR_PALETTE[kotlin.math.abs(cleanName.hashCode()) % AVATAR_PALETTE.size]
            ref.set(
                mapOf(
                    "name" to cleanName,
                    "description" to description.trim().take(300),
                    "category" to category.trim().take(40).ifBlank { "Privacy" },
                    "avatarColorHex" to color,
                    "creatorId" to uid,
                    "memberUids" to listOf(uid),
                    "announcementText" to announcementText.trim().take(300),
                    "visibility" to if (visibility == "INVITE") "INVITE" else "PUBLIC",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleCommunityMembership(community: Community): Result<Unit> {
        val path = "communities/${community.id}"
        return try {
            val uid = requireUserId()
            val next = if (uid in community.memberUids) {
                if (community.creatorId == uid) return Result.success(Unit)
                community.memberUids - uid
            } else {
                (community.memberUids + uid).distinct().take(100)
            }
            db.collection("communities").document(community.id).update(
                mapOf(
                    "memberUids" to next,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Calls ---

    suspend fun logCall(
        peerUserId: String,
        peerName: String,
        peerColorHex: String,
        callType: String,
        direction: String,
        durationSeconds: Long,
    ): Result<Unit> {
        var path = "users/calls"
        return try {
            val uid = requireUserId()
            val id = sanitizeId("cl_${UUID.randomUUID().toString().replace("-", "").take(18)}")
            val ref = db.collection("users").document(uid).collection("calls").document(id)
            path = ref.path
            ref.set(
                mapOf(
                    "userId" to uid,
                    "peerUserId" to peerUserId.take(128),
                    "peerName" to peerName.take(60).ifBlank { "Roxy Contact" },
                    "peerColorHex" to peerColorHex.take(10).ifBlank { "#7B2CBF" },
                    "callType" to if (callType in listOf("VOICE", "VIDEO", "GROUP_VIDEO")) callType else "VOICE",
                    "direction" to if (direction in listOf("OUTGOING", "INCOMING", "MISSED")) direction else "OUTGOING",
                    "durationSeconds" to durationSeconds.coerceIn(0L, 86400L),
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCallLog(callId: String): Result<Unit> {
        var path = "users/calls"
        return try {
            val uid = requireUserId()
            path = "users/$uid/calls/$callId"
            db.collection("users").document(uid).collection("calls").document(callId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Reports & Admin Moderation (No access to E2EE messages) ---

    suspend fun submitReport(
        reportedUserId: String,
        reportedName: String,
        reason: String,
        details: String,
    ): Result<Unit> {
        var path = "reports"
        return try {
            val uid = requireUserId()
            val id = sanitizeId("rp_${UUID.randomUUID().toString().replace("-", "").take(18)}")
            val ref = db.collection("reports").document(id)
            path = ref.path
            ref.set(
                mapOf(
                    "reporterId" to uid,
                    "reportedUserId" to reportedUserId.take(128),
                    "reportedName" to reportedName.take(60),
                    "reason" to reason.trim().take(80).ifBlank { "Spam" },
                    "details" to details.trim().take(400),
                    "status" to "OPEN",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateReportStatus(reportId: String, status: String): Result<Unit> {
        val path = "reports/$reportId"
        return try {
            requireUserId()
            val safe = if (status in listOf("OPEN", "REVIEWED", "ACTIONED")) status else "REVIEWED"
            db.collection("reports").document(reportId).update(
                mapOf(
                    "status" to safe,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    companion object {
        private val AVATAR_PALETTE = listOf(
            "#9D4EDD", "#7B2CBF", "#6D28D9", "#8B5CF6", "#A855F7", "#0D9488", "#DB2777",
        )
    }
}
