const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "gen-lang-client-0560346609";
const ALICE_UID = "alice_mengicall_123";
const BOB_UID = "bob_mengicall_456";
const VALID_CHECKSUM = "a".repeat(64);
const VALID_PAYLOAD = "MENGICALL_BK1:SGVsbG9Xb3JsZEVuY3J5cHRlZFBheWxvYWQ=";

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

  // Matches CloudBackupRepository.uploadEncryptedBackup() payload (NO 'id' key)
  await assertSucceeds(docRef.set(validBackupData(ALICE_UID, 20000)));

  // Single doc get
  await assertSucceeds(docRef.get());

  // Exact Kotlin repository list query: orderBy("createdAt", DESCENDING).limit(20)
  await assertSucceeds(col.orderBy("createdAt", "desc").limit(20).get());

  // Partial update on mutable fields succeeds while createdAt & userId stay immutable
  await assertSucceeds(
    docRef.update({
      label: "Renamed Vault Backup",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Delete own backup succeeds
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

test("Validation bounds: rejects extra keys ('id'), bad checksum, negative counts, future timestamps, and immutable mutations", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const col = aliceDb.collection("users").doc(ALICE_UID).collection("vaultBackups");

  // Reject unexpected 'id' field
  await assertFails(
    col.doc("bk_extra").set({
      id: "bk_extra",
      ...validBackupData(ALICE_UID),
    })
  );

  // Reject malformed checksumSha256
  await assertFails(
    col.doc("bk_badsum").set({
      ...validBackupData(ALICE_UID),
      checksumSha256: "short_invalid",
    })
  );

  // Reject negative count
  await assertFails(
    col.doc("bk_neg").set({
      ...validBackupData(ALICE_UID),
      contactCount: -5,
    })
  );

  // Reject tampered future timestamp
  await assertFails(
    col.doc("bk_future").set({
      ...validBackupData(ALICE_UID),
      createdAt: new Date(Date.now() + 60000),
    })
  );

  // Reject immutable field mutation (userId or createdAt)
  const immutRef = col.doc("bk_immut");
  await assertSucceeds(immutRef.set(validBackupData(ALICE_UID, 20000)));
  await assertFails(
    immutRef.update({
      userId: BOB_UID,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    immutRef.update({
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Default deny: undeclared root collections are blocked", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("secrets").doc("doc1").get());
  await assertFails(aliceDb.collection("secrets").doc("doc1").set({ leaked: true }));
});
