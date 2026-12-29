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

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated user cannot read or write any user path", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 1000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("modules").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("modules").doc("m1").set({
      userId: ALICE_UID,
      name: "Core",
      category: "CORE",
      status: "OPERATIONAL",
      loadPercent: 40,
      latencyMs: 12,
      enabled: true,
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Owner can create and partially update UserProfile; rejects ghost fields & future timestamps", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const updated = new Date(Date.now() - 1000);
  const future = new Date(Date.now() + 60000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Operator",
      themeMode: "DARK",
      coreMode: "CYAN",
      hudStage: "PANORAMA",
      notificationsEnabled: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      coreMode: "GOLD",
      hudStage: "VORTEX",
      wsEndpoint: "wss://echo.example.com",
      updatedAt: updated,
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      coreMode: "CYAN",
      role: "admin",
      updatedAt: updated,
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      coreMode: "CYAN",
      updatedAt: future,
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: updated,
      updatedAt: updated,
    })
  );
});

test("Owner manages SystemModules with strict bounds and isolation from other users", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("modules").doc("mod_core").set({
      userId: ALICE_UID,
      name: "Core Reactor",
      category: "CORE",
      status: "OPERATIONAL",
      loadPercent: 64,
      latencyMs: 14,
      enabled: true,
      notes: "Nominal power flow",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("modules").get()
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("modules").doc("mod_core").update({
      loadPercent: 80,
      status: "SYNCING",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject @DocumentId `id` field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("modules").doc("mod_bad").set({
      id: "mod_bad",
      userId: ALICE_UID,
      name: "Bad",
      category: "CORE",
      status: "OPERATIONAL",
      loadPercent: 10,
      latencyMs: 5,
      enabled: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject out-of-range loadPercent
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("modules").doc("mod_core").update({
      loadPercent: 150,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Cross-user isolation
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("modules").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("modules").doc("mod_core").delete()
  );
});

test("Notifications support create, mark-read update, and disallow body tampering", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n1").set({
      userId: ALICE_UID,
      title: "Core Online",
      message: "All primary systems operational.",
      severity: "SUCCESS",
      source: "CORE",
      read: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n1").update({
      read: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n1").update({
      title: "Tampered",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("CommandLog is append-only (updates rejected)", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 3000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("commands").doc("c1").set({
      userId: ALICE_UID,
      action: "BOOT_SEQUENCE",
      target: "HUD_CORE",
      result: "Systems operational",
      channel: "HUD",
      createdAt: created,
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("commands").doc("c1").update({
      result: "Edited",
    })
  );
});
