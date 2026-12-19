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
const SAMSUNG_ID = "samsung_s24_inst1";
const REDMI_ID = "redmi_note13_inst2";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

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

test("Unauthenticated user cannot read or write any user or device record", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("devices").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("devices").doc(SAMSUNG_ID).set({
      userId: ALICE_UID,
      deviceProfileId: SAMSUNG_ID,
      manufacturer: "Samsung",
      model: "SM-S928B",
      widthPx: 1440,
      heightPx: 3120,
      densityDpi: 480,
      smallestWidthDp: 411,
      refreshHz: 120,
      selectedStyle: "BALANCED",
      feedbackOffsets: "0,0,0,0,0,0",
      clientVersion: 1,
      clientUpdatedAtMs: 1000,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner can create & update account, separate Samsung/Redmi devices, 0..200 profiles, and history", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "alice@example.com",
      displayName: "Alice",
      preferredGameId: "ff",
      lastBackupDeviceId: SAMSUNG_ID,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("devices").doc(SAMSUNG_ID).set({
      userId: ALICE_UID,
      deviceProfileId: SAMSUNG_ID,
      manufacturer: "Samsung",
      model: "SM-S928B",
      widthPx: 1440,
      heightPx: 3120,
      densityDpi: 480,
      smallestWidthDp: 411,
      refreshHz: 120,
      selectedStyle: "BALANCED",
      feedbackOffsets: "0,0,0,0,0,0",
      clientVersion: 1,
      clientUpdatedAtMs: 1000,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("devices").doc(REDMI_ID).set({
      userId: ALICE_UID,
      deviceProfileId: REDMI_ID,
      manufacturer: "Xiaomi",
      model: "Redmi Note 13",
      widthPx: 1080,
      heightPx: 2400,
      densityDpi: 440,
      smallestWidthDp: 392,
      refreshHz: 120,
      selectedStyle: "AGGRESSIVE_DRAG",
      feedbackOffsets: "4,0,0,0,0,0",
      clientVersion: 1,
      clientUpdatedAtMs: 2000,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("devices").doc(SAMSUNG_ID)
      .collection("profiles").doc("prof_1").set({
        userId: ALICE_UID,
        deviceProfileId: SAMSUNG_ID,
        name: "My 200 Drag",
        styleName: "AGGRESSIVE_DRAG",
        general: 192,
        redDot: 184,
        scope2x: 170,
        scope4x: 158,
        sniperScope: 132,
        freeLook: 175,
        clientVersion: 1,
        clientUpdatedAtMs: 3000,
        deleted: false,
        createdAt: now,
        updatedAt: now,
      })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("devices").doc(SAMSUNG_ID)
      .collection("history").doc("hist_1").set({
        userId: ALICE_UID,
        deviceProfileId: SAMSUNG_ID,
        reason: "DPI_CHANGE",
        dpi: 520,
        smallestWidthDp: 380,
        refreshHz: 120,
        styleName: "AGGRESSIVE_DRAG",
        general: 190,
        redDot: 182,
        scope2x: 168,
        scope4x: 156,
        sniperScope: 130,
        freeLook: 172,
        clientVersion: 1,
        clientUpdatedAtMs: 3500,
        deleted: false,
        createdAt: now,
        updatedAt: now,
      })
  );

  // List subcollections succeeds cleanly
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("devices").get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("devices").doc(SAMSUNG_ID).collection("profiles").get()
  );
});

test("Rejects out-of-range (>200) sensitivity, shadow fields, future timestamps, and cross-user access", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  // Sensitivity > 200 rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("devices").doc(SAMSUNG_ID)
      .collection("profiles").doc("bad_prof").set({
        userId: ALICE_UID,
        deviceProfileId: SAMSUNG_ID,
        name: "Invalid",
        styleName: "BALANCED",
        general: 205,
        redDot: 160,
        scope2x: 148,
        scope4x: 136,
        sniperScope: 112,
        freeLook: 152,
        clientVersion: 1,
        clientUpdatedAtMs: 1000,
        deleted: false,
        createdAt: now,
        updatedAt: now,
      })
  );

  // Shadow/ghost field rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "alice@example.com",
      displayName: "Alice",
      preferredGameId: "ff",
      isAdmin: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "alice@example.com",
      displayName: "Alice",
      preferredGameId: "ff",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: now,
    })
  );

  // Cross-user read/write rejected
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "alice@example.com",
      displayName: "Alice",
      preferredGameId: "ff",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("devices").doc(SAMSUNG_ID).get()
  );
});
