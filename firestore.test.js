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

function validProfilePayload(uid, now = new Date(Date.now() - 5000)) {
  return {
    userId: uid,
    name: "Mitra",
    age: 34,
    heightCm: 170,
    weightKg: 68,
    dailyStepGoal: 8000,
    darkModeEnabled: false,
    demoWatchModeEnabled: false,
    pairedWatchName: "",
    pairedWatchAddress: "",
    createdAt: now,
    updatedAt: now,
  };
}

function validSummaryPayload(uid, dateKey, now = new Date(Date.now() - 5000)) {
  return {
    userId: uid,
    dateKey,
    dayShortLabel: "Aaj",
    steps: 5430,
    activeMinutes: 55,
    distanceKm: 4.13,
    activeCalories: 228,
    totalCalories: 1608,
    currentBpm: 76,
    restingBpm: 64,
    minBpm: 58,
    maxBpm: 128,
    hourlyBpm: [62, 68, 76, 84, 76],
    sleepMinutes: 425,
    deepMinutes: 102,
    lightMinutes: 234,
    remMinutes: 89,
    spo2Percent: 98,
    stressScore: 28,
    waterGlasses: 4,
    createdAt: now,
    updatedAt: now,
  };
}

function validWorkoutPayload(uid, now = new Date(Date.now() - 5000)) {
  return {
    userId: uid,
    workoutTypeName: "WALKING",
    startTimeMillis: Date.now() - 600000,
    durationSeconds: 900,
    caloriesBurned: 85,
    avgHeartRate: 112,
    distanceKm: 1.2,
    createdAt: now,
    updatedAt: now,
  };
}

test("Unauthenticated user cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID)));
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("daily_summaries").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("workouts").get());
});

test("UserProfile: owner create, partial update, ghost field rejection, and cross-user denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID))
  );

  // Partial update of mutable fields succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      name: "Rahul",
      dailyStepGoal: 10000,
      darkModeEnabled: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Immutable createdAt cannot be overwritten
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Ghost field rejected on create
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      ...validProfilePayload(ALICE_UID),
      isAdmin: true,
    })
  );

  // Future timestamp rejected
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set(
      validProfilePayload(BOB_UID, new Date(Date.now() + 60000))
    )
  );

  // Cross-user read & write denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ name: "Hacker" }));
});

test("DailySummary: owner CRUD, water increment update, query alignment, and cross-user denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const dateKey = "2026-12-16";

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("daily_summaries").doc(dateKey)
      .set(validSummaryPayload(ALICE_UID, dateKey))
  );

  // Partial water & telemetry update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("daily_summaries").doc(dateKey)
      .update({
        waterGlasses: 5,
        steps: 5600,
        updatedAt: new Date(Date.now() - 1000),
      })
  );

  // Owner list query succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("daily_summaries")
      .orderBy("dateKey", "desc").limit(7).get()
  );

  // Bounds check: negative steps rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("daily_summaries").doc(dateKey)
      .update({
        steps: -10,
        updatedAt: new Date(Date.now() - 1000),
      })
  );

  // Cross-user access denied
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("daily_summaries").get()
  );
});

test("WorkoutSession: owner create, @DocumentId id key rejection, invalid enum rejection, and delete", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("workouts").doc("w_1")
      .set(validWorkoutPayload(ALICE_UID))
  );

  // Reject redundant @DocumentId `id` field inside payload
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("workouts").doc("w_2")
      .set({
        id: "w_2",
        ...validWorkoutPayload(ALICE_UID),
      })
  );

  // Reject invalid workout enum
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("workouts").doc("w_3")
      .set({
        ...validWorkoutPayload(ALICE_UID),
        workoutTypeName: "SWIMMING_INVALID",
      })
  );

  // Owner list & delete succeed
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("workouts").get()
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("workouts").doc("w_1").delete()
  );

  // Cross-user write & delete denied
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("workouts").doc("w_bob")
      .set(validWorkoutPayload(ALICE_UID))
  );
});
