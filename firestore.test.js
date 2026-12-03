const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_mengicall_123";
const BOB_UID = "bob_mengicall_456";
const VALID_CHECKSUM = "a".repeat(64);
const VALID_PHONE_HASH = "f".repeat(64);
const VALID_PAYLOAD = "MENGICALL_BK2:SGVsbG9Xb3JsZEVuY3J5cHRlZFBheWxvYWQ=";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validBackupData(uid, offsetMs = 10000) {
  const ts = new Date(Date.now() - offsetMs);
  return {
    userId: uid,
    label: "Daily Encrypted Backup",
    deviceName: "Pixel 9 Pro",
    encryptedPayload: VALID_PAYLOAD,
    contactCount: 14,
    blockedCount: 3,
    messageCount: 7,
    shortcutCount: 2,
    checksumSha256: VALID_CHECKSUM,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validCallerIdData(uid, phoneHash = VALID_PHONE_HASH, offsetMs = 10000) {
  const ts = new Date(Date.now() - offsetMs);
  return {
    phoneHash,
    displayName: "Juma Mwakalinga",
    category: "PERSONAL",
    carrierOrRegion: "Vodacom • Tanzania",
    spamScore: 0,
    reportCount: 1,
    contributorUid: uid,
    createdAt: ts,
    updatedAt: ts,
  };
}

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

// --- VAULT BACKUPS TESTS ---

test("Unauthenticated user: denied get, list, and create on vaultBackups", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const col = unauthDb.collection("users").doc(ALICE_UID).collection("vaultBackups");
  await assertFails(col.doc("bk_1").get());
  await assertFails(col.orderBy("createdAt", "desc").limit(20).get());
  await assertFails(col.doc("bk_1").set(validBackupData(ALICE_UID)));
});

test("Authenticated owner: valid create, get, Kotlin orderBy list, partial update, and delete succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const col = aliceDb.collection("users").doc(ALICE_UID).collection("vaultBackups");
  const docRef = col.doc("bk_1730000000_abcd");

  await assertSucceeds(docRef.set(validBackupData(ALICE_UID, 20000)));
  await assertSucceeds(docRef.get());
  await assertSucceeds(col.orderBy("createdAt", "desc").limit(20).get());
  await assertSucceeds(
    docRef.update({
      label: "Renamed Vault Backup",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(docRef.delete());
});

test("Cross-user isolation: Bob cannot get, list, create, update, or delete Alice's vault backups", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const aliceRef = aliceDb.collection("users").doc(ALICE_UID).collection("vaultBackups").doc("bk_private_01");
  await assertSucceeds(aliceRef.set(validBackupData(ALICE_UID)));

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const bobToAliceCol = bobDb.collection("users").doc(ALICE_UID).collection("vaultBackups");

  await assertFails(bobToAliceCol.doc("bk_private_01").get());
  await assertFails(bobToAliceCol.orderBy("createdAt", "desc").limit(20).get());
  await assertFails(bobToAliceCol.doc("bk_spoof").set(validBackupData(BOB_UID)));
  await assertFails(
    bobToAliceCol.doc("bk_private_01").update({
      label: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(bobToAliceCol.doc("bk_private_01").delete());
});

// --- CALLER ID DIRECTORY TESTS ---

test("CallerDirectory: unauthenticated user denied get, list, and create", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const col = unauthDb.collection("callerDirectory");
  await assertFails(col.doc(VALID_PHONE_HASH).get());
  await assertFails(col.get());
  await assertFails(col.doc(VALID_PHONE_HASH).set(validCallerIdData(ALICE_UID)));
});

test("CallerDirectory: authenticated single-doc get, create, community update succeed; list enumeration ALWAYS fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const aliceRef = aliceDb.collection("callerDirectory").doc(VALID_PHONE_HASH);
  const bobRef = bobDb.collection("callerDirectory").doc(VALID_PHONE_HASH);

  // Create without optional carrierOrRegion succeeds
  const minimal = validCallerIdData(ALICE_UID, VALID_PHONE_HASH, 20000);
  delete minimal.carrierOrRegion;
  await assertSucceeds(aliceRef.set(minimal));

  // Direct single-doc hashed lookup succeeds for authenticated users
  await assertSucceeds(bobRef.get());

  // Enumeration/list MUST fail to prevent scraping
  await assertFails(aliceDb.collection("callerDirectory").get());
  await assertFails(bobDb.collection("callerDirectory").limit(5).get());

  // Community partial update by another signed-in user succeeds with valid contributorUid
  await assertSucceeds(
    bobRef.update({
      displayName: "Juma Hardware Ltd",
      category: "BUSINESS",
      carrierOrRegion: "Vodacom • Tanzania",
      reportCount: 2,
      contributorUid: BOB_UID,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Alice cannot delete entry after Bob became latest contributor, Bob can delete
  await assertFails(aliceRef.delete());
  await assertSucceeds(bobRef.delete());
});

test("CallerDirectory: rejects bad phoneHash, ghost keys, invalid category, spoofing contributorUid, and immutable mutations", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const col = aliceDb.collection("callerDirectory");

  // Non-64-hex doc ID rejected
  await assertFails(col.doc("short_id").set(validCallerIdData(ALICE_UID, "short_id")));

  // Extra ghost field rejected
  await assertFails(
    col.doc(VALID_PHONE_HASH).set({
      ...validCallerIdData(ALICE_UID),
      isVerified: true,
    })
  );

  // Invalid category rejected
  await assertFails(
    col.doc(VALID_PHONE_HASH).set({
      ...validCallerIdData(ALICE_UID),
      category: "UNKNOWN_TYPE",
    })
  );

  // Spoofed contributorUid rejected
  await assertFails(
    col.doc(VALID_PHONE_HASH).set(validCallerIdData(BOB_UID))
  );

  // Future timestamp rejected
  await assertFails(
    col.doc(VALID_PHONE_HASH).set({
      ...validCallerIdData(ALICE_UID),
      createdAt: new Date(Date.now() + 60000),
    })
  );

  // Create valid doc, then test immutable createdAt & phoneHash mutation rejection
  const validRef = col.doc(VALID_PHONE_HASH);
  await assertSucceeds(validRef.set(validCallerIdData(ALICE_UID, VALID_PHONE_HASH, 20000)));
  await assertFails(
    validRef.update({
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    validRef.update({
      phoneHash: "e".repeat(64),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Default deny: undeclared root collections are blocked", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("secrets").doc("doc1").get());
  await assertFails(aliceDb.collection("secrets").doc("doc1").set({ leaked: true }));
});
