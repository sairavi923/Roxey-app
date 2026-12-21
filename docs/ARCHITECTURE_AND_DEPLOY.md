# Roxy Chat — Architecture, Security & Build Guide

> "Your Chats. Your Privacy. Your ROXY CHAT."

## 1. Platform Scope
This repository implements the native **Android application** (`Kotlin` + `Jetpack Compose` + `Material 3`) backed by **Cloud Firestore** and **Firebase Auth (Google Sign-In via Jetpack Credential Manager)**.

- **End-to-End Encryption (`RoxyCrypto.kt`)**:
  - Uses **ECDH P-256** key agreement + **HKDF-SHA256** key derivation + **AES-256-GCM** authenticated encryption (with conversation ID as AAD).
  - Private identity keys are wrapped with an **Android Keystore AES-256-GCM master key**.
  - Plaintext message bodies are **never** stored in Firestore (`ciphertext` and `iv` only).
  - *Transparency note*: This is a real authenticated E2EE foundation, not an independently audited Signal Protocol Double Ratchet implementation.

## 2. Firestore Collections (`firebase-blueprint.json` & `firestore.rules`)
| Path | Purpose | Access Control |
| --- | --- | --- |
| `/users/{userId}` | Non-PII profile, public key, privacy flags | Owner only |
| `/users/{userId}/private/info` | Email, phone, country code, local/cloud prefs | Owner only |
| `/users/{userId}/devices/{deviceId}` | Active device sessions | Owner only |
| `/users/{userId}/blocked/{blockedUserId}` | Blocked contacts | Owner only |
| `/users/{userId}/calls/{callId}` | Call history | Owner only |
| `/directory/{userId}` | Opt-in public key discovery (zero PII) | Signed-in (`searchable == true`) |
| `/conversations/{conversationId}` | 1:1 & group metadata | Members only (admin-blind) |
| `/conversations/{conversationId}/messages/{messageId}` | E2EE messages (`memberUids` denormalized) | Members only (admin-blind) |
| `/statuses/{statusId}` | 24-hour status updates | Public or author |
| `/communities/{communityId}` | Communities & announcements | Public or members |
| `/reports/{reportId}` | Abuse/spam reports (no private chat content) | Reporter create/read; verified Admin review |

## 3. Building the Android APK
```bash
# Debug APK
./gradlew :app:assembleDebug

# Release APK (requires signing keystore configured via environment variables)
./gradlew :app:assembleRelease
```

## 4. Production Extensions Requiring External Services
- **SMS Phone OTP**: Enable Firebase Phone Auth in the Firebase Console and add SHA-1/SHA-256 signing fingerprints.
- **Push Notifications (FCM)**: Add `firebase-messaging` and a trusted backend trigger sending privacy-friendly notification payloads (no plaintext).
- **Live WebRTC Voice/Video Relay**: Deploy a WebRTC signaling server + STUN/TURN (`coturn`) and connect ICE/SDP exchange to the `ActiveCallScreen` controls.
- **Encrypted Binary Media Storage**: Configure Firebase Storage or S3-compatible encrypted object storage to upload AES-GCM encrypted blobs.
