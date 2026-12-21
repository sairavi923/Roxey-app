const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";
const EVE_UID = "eve_789";
const ADMIN_EMAIL = "sairavi923@gmail.com";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

const pastDate = (ms = 5000) => new Date(Date.now() - ms);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated users cannot access any collection", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(db.collection("directory").where("searchable", "==", true).get());
  await assertFails(db.collection("conversations").where("memberUids", "array-contains", ALICE_UID).get());
  await assertFails(db.collection("statuses").where("privacy", "==", "EVERYONE").get());
  await assertFails(db.collection("communities").where("visibility", "==", "PUBLIC").get());
  await assertFails(db.collection("reports").get());
});

test("Users can manage own profile, private PII, devices, blocked, and calls; isolated from others", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate(3000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      roxyId: "@alice_roxy",
      displayName: "Alice Vega",
      bio: "Privacy first",
      avatarColorHex: "#9D4EDD",
      publicKeyBase64: "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEtestkey1234567890",
      onlineStatus: "ONLINE",
      showLastSeen: true,
      showProfilePhoto: true,
      showReadReceipts: true,
      lastSeenAt: now,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject extra @DocumentId 'id' field on fresh doc
  await assertFails(
    aliceDb.collection("users").doc(EVE_UID).set({
      id: EVE_UID,
      userId: EVE_UID,
      roxyId: "@eve_bad",
      displayName: "Eve",
      avatarColorHex: "#9D4EDD",
      publicKeyBase64: "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEtestkey1234567890",
      onlineStatus: "ONLINE",
      showLastSeen: true,
      showProfilePhoto: true,
      showReadReceipts: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Partial update on own profile succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice V.",
      showReadReceipts: false,
      updatedAt: pastDate(1000),
    })
  );

  // Immutable createdAt cannot change
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  // Cross-user read/write blocked
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ displayName: "Hacked" }));

  // Private PII strictly owner-only
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("private").doc("info").set({
      userId: ALICE_UID,
      email: "alice@example.com",
      countryCode: "+1",
      phoneNumber: "5550101",
      twoStepEnabled: true,
      hideNotificationPreviews: true,
      disappearingDefaultSeconds: 86400,
      wallpaperKey: "OBSIDIAN",
      darkModeEnabled: true,
      appLockEnabled: false,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("private").doc("info").get());

  // Device session
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("devices").doc("dev_1").set({
      userId: ALICE_UID,
      deviceName: "Pixel 9 Pro",
      platform: "ANDROID",
      currentDevice: true,
      lastActiveAt: now,
      createdAt: now,
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("devices").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("devices").get());

  // Call log
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("calls").doc("call_1").set({
      userId: ALICE_UID,
      peerUserId: BOB_UID,
      peerName: "Bob",
      peerColorHex: "#7B2CBF",
      callType: "VIDEO",
      direction: "OUTGOING",
      durationSeconds: 185,
      createdAt: now,
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("calls").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("calls").get());
});

test("Directory enforces searchable opt-in query alignment and no unauthenticated scraping", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate(2000);

  await assertSucceeds(
    aliceDb.collection("directory").doc(ALICE_UID).set({
      userId: ALICE_UID,
      roxyId: "@alice_roxy",
      displayName: "Alice",
      bio: "On Roxy",
      avatarColorHex: "#9D4EDD",
      publicKeyBase64: "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEtestkey1234567890",
      onlineStatus: "ONLINE",
      searchable: true,
      updatedAt: now,
    })
  );

  await assertSucceeds(bobDb.collection("directory").where("searchable", "==", true).get());
  await assertFails(bobDb.collection("directory").get());
});

test("Conversations and E2EE messages enforce member isolation and block admin reads", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const eveDb = testEnv.authenticatedContext(EVE_UID).firestore();
  const adminDb = testEnv.authenticatedContext("admin_uid", {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const now = pastDate(5000);

  await assertSucceeds(
    aliceDb.collection("conversations").doc("conv_ab").set({
      conversationType: "DIRECT",
      title: "",
      description: "",
      avatarColorHex: "#7B2CBF",
      memberUids: [ALICE_UID, BOB_UID],
      adminUids: [ALICE_UID, BOB_UID],
      createdBy: ALICE_UID,
      lastMessageLabel: "Encrypted message",
      lastMessageSenderId: ALICE_UID,
      lastMessageAt: now,
      disappearingSeconds: 0,
      onlyAdminsCanMessage: false,
      typingUid: "",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Member query succeeds; unfiltered or non-member fails
  await assertSucceeds(
    bobDb.collection("conversations").where("memberUids", "array-contains", BOB_UID).get()
  );
  await assertFails(eveDb.collection("conversations").doc("conv_ab").get());
  await assertFails(adminDb.collection("conversations").doc("conv_ab").get());

  // Valid E2EE message creation
  await assertSucceeds(
    aliceDb.collection("conversations").doc("conv_ab").collection("messages").doc("msg_1").set({
      conversationId: "conv_ab",
      senderId: ALICE_UID,
      senderName: "Alice",
      memberUids: [ALICE_UID, BOB_UID],
      messageType: "TEXT",
      ciphertext: "dGVzdC1jaXBoZXJ0ZXh0",
      iv: "dGVzdC1pdi0xMjM=",
      encryptionAlgorithm: "ECDH-P256-AES256GCM",
      keyFingerprint: "A1B2-C3D4-E5F6",
      forwarded: false,
      edited: false,
      deleted: false,
      starredBy: [],
      readBy: [ALICE_UID],
      reactions: [],
      expiresAtMs: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob (member) can list messages via memberUids query & star/read/react
  await assertSucceeds(
    bobDb.collection("conversations").doc("conv_ab").collection("messages")
      .where("memberUids", "array-contains", BOB_UID).get()
  );
  await assertSucceeds(
    bobDb.collection("conversations").doc("conv_ab").collection("messages").doc("msg_1").update({
      starredBy: [BOB_UID],
      readBy: [ALICE_UID, BOB_UID],
      reactions: ["❤️:bob_456"],
      updatedAt: pastDate(1000),
    })
  );
  // Bob cannot edit Alice's ciphertext
  await assertFails(
    bobDb.collection("conversations").doc("conv_ab").collection("messages").doc("msg_1").update({
      ciphertext: "dGFtcGVyZWQ=",
      edited: true,
      updatedAt: pastDate(500),
    })
  );
  // Eve AND Admin CANNOT read private encrypted messages
  await assertFails(
    eveDb.collection("conversations").doc("conv_ab").collection("messages").doc("msg_1").get()
  );
  await assertFails(
    adminDb.collection("conversations").doc("conv_ab").collection("messages").doc("msg_1").get()
  );
});

test("Statuses, Communities, and Reports enforce proper privacy and verified admin RBAC", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const spoofAdminDb = testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
  const realAdminDb = testEnv.authenticatedContext("real_admin_uid", {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const now = pastDate(3000);

  // Status
  await assertSucceeds(
    aliceDb.collection("statuses").doc("st_1").set({
      userId: ALICE_UID,
      authorName: "Alice",
      authorColorHex: "#9D4EDD",
      contentType: "TEXT",
      text: "Hello from Roxy Chat!",
      backgroundHex: "#240046",
      privacy: "EVERYONE",
      viewerUids: [],
      expiresAtMs: Date.now() + 86400000,
      createdAt: now,
    })
  );
  await assertSucceeds(bobDb.collection("statuses").where("privacy", "==", "EVERYONE").get());
  await assertSucceeds(bobDb.collection("statuses").doc("st_1").update({ viewerUids: [BOB_UID] }));

  // Community
  await assertSucceeds(
    aliceDb.collection("communities").doc("comm_1").set({
      name: "Privacy Builders",
      description: "Encrypted messaging enthusiasts",
      category: "Security",
      avatarColorHex: "#7B2CBF",
      creatorId: ALICE_UID,
      memberUids: [ALICE_UID],
      announcementText: "Welcome to Roxy Chat!",
      visibility: "PUBLIC",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(bobDb.collection("communities").where("visibility", "==", "PUBLIC").get());
  await assertSucceeds(
    bobDb.collection("communities").doc("comm_1").update({
      memberUids: [ALICE_UID, BOB_UID],
      updatedAt: pastDate(1000),
    })
  );

  // Reports
  await assertSucceeds(
    aliceDb.collection("reports").doc("rep_1").set({
      reporterId: ALICE_UID,
      reportedUserId: EVE_UID,
      reportedName: "Eve",
      reason: "Spam",
      details: "Unsolicited links",
      status: "OPEN",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(bobDb.collection("reports").doc("rep_1").get());
  await assertFails(spoofAdminDb.collection("reports").get());
  await assertSucceeds(realAdminDb.collection("reports").get());
  await assertSucceeds(
    realAdminDb.collection("reports").doc("rep_1").update({
      status: "ACTIONED",
      updatedAt: pastDate(500),
    })
  );
});
