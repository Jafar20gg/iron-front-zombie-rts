const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_commander_123";
const BOB_UID = "bob_commander_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfilePayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    displayName: "Commander Alice",
    language: "AR",
    muted: false,
    edgeScroll: false,
    favoriteNation: "USA",
    lastCampaign: "NORMANDY",
    lastDifficulty: "BALANCED",
    totalBattles: 0,
    totalVictories: 0,
    totalKills: 0,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validBattlePayload(uid, overrides = {}) {
  return {
    userId: uid,
    nationId: "USA",
    enemyNationId: "GERMANY",
    campaignId: "NORMANDY",
    difficulty: "BALANCED",
    victory: true,
    kills: 18,
    losses: 6,
    enemyBuildingsDestroyed: 4,
    elapsedSeconds: 312,
    airstrikesCalled: 2,
    flagsCaptured: 3,
    aiAdaptationMode: "ANTI_TANK_WALL",
    createdAt: new Date(Date.now() - 2000),
    ...overrides,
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

test("Unauthenticated users cannot read or write profiles or battles", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("battles").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("battles")
      .doc("b1")
      .set(validBattlePayload(ALICE_UID))
  );
});

test("Owner can create, read, update prefs, and increment stats on profile", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const profileRef = aliceDb.collection("users").doc(ALICE_UID);

  await assertSucceeds(profileRef.set(validProfilePayload(ALICE_UID)));
  await assertSucceeds(profileRef.get());

  // Listing /users collection is always forbidden
  await assertFails(aliceDb.collection("users").get());

  // Update preferences action
  await assertSucceeds(
    profileRef.update({
      language: "EN",
      muted: true,
      favoriteNation: "GERMANY",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Increment stats action
  await assertSucceeds(
    profileRef.update({
      totalBattles: 1,
      totalVictories: 1,
      totalKills: 18,
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Reject decreasing stats
  await assertFails(
    profileRef.update({
      totalBattles: 0,
      totalVictories: 0,
      totalKills: 0,
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    profileRef.update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Reject ghost/shadow field
  await assertFails(
    profileRef.update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("Cross-user isolation blocks Bob from reading or modifying Alice's data", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID));
    await db
      .collection("users")
      .doc(ALICE_UID)
      .collection("battles")
      .doc("battle_1")
      .set(validBattlePayload(ALICE_UID));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({ displayName: "Hijacked" })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("battles").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("battles")
      .doc("battle_1")
      .delete()
  );
});

test("Owner can create, list (empty & populated, ordered), and delete immutable battle records", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const battlesRef = aliceDb.collection("users").doc(ALICE_UID).collection("battles");

  // Empty subcollection list must succeed
  await assertSucceeds(battlesRef.orderBy("createdAt", "desc").limit(30).get());

  // Valid Kotlin-aligned create payload (no @DocumentId `id` field)
  await assertSucceeds(battlesRef.doc("battle_1").set(validBattlePayload(ALICE_UID)));

  // Query mirroring CloudRepository.observeBattles()
  await assertSucceeds(battlesRef.orderBy("createdAt", "desc").limit(30).get());

  // Reject updates (immutable log)
  await assertFails(battlesRef.doc("battle_1").update({ kills: 999 }));

  // Reject extra `id` field on create
  await assertFails(
    battlesRef.doc("battle_2").set(validBattlePayload(ALICE_UID, { id: "battle_2" }))
  );

  // Reject future timestamp
  await assertFails(
    battlesRef
      .doc("battle_3")
      .set(validBattlePayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000) }))
  );

  // Reject invalid enum
  await assertFails(
    battlesRef.doc("battle_4").set(validBattlePayload(ALICE_UID, { nationId: "MARS" }))
  );

  // Owner can delete their own battle record
  await assertSucceeds(battlesRef.doc("battle_1").delete());
});
