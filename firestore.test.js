const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_archer_1";
const BOB_UID = "bob_archer_2";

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

function validRoundPayload(userId, now) {
  return {
    userId,
    title: "WA 18m Indoor",
    roundType: "INDOOR_18M",
    distanceMeters: 18,
    targetFace: "FULL_10_RING",
    arrowsPerEnd: 3,
    totalEnds: 20,
    endsCount: 2,
    arrowsCount: 6,
    totalScore: 56,
    xCount: 2,
    tenCount: 3,
    missCount: 0,
    averageArrow: 9.33,
    weather: "INDOOR",
    bowName: "Recurve Pro",
    notes: "Good release tempo",
    endsScores: ["X,10,9", "X,9,8"],
    arrowHits: ["0.02,-0.01,10", "0.08,0.03,9"],
    createdAt: now,
    updatedAt: now,
  };
}

function validBowPayload(userId, now) {
  return {
    userId,
    name: "Hoyt Formula",
    bowType: "RECURVE",
    drawWeightLbs: 38.5,
    drawLengthIn: 28.5,
    arrowSpec: "Easton X10 550",
    braceHeight: "22.5 cm",
    tillerNote: "+3mm",
    notes: "Indoor limb setup",
    active: true,
    createdAt: now,
    updatedAt: now,
  };
}

function validSightMarkPayload(userId, now) {
  return {
    userId,
    bowId: "bow_1",
    bowName: "Hoyt Formula",
    distanceMeters: 70,
    elevation: "6.4",
    windage: "2R",
    notes: "Calm morning",
    createdAt: now,
    updatedAt: now,
  };
}

test("Unauthenticated users cannot read or write any archery collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 2000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("rounds").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("rounds").doc("r1").set(validRoundPayload(ALICE_UID, now)));
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("bows").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("sightMarks").get());
});

test("Owner can create, list, update notes, and delete rounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const updated = new Date(Date.now() - 1000);

  // Empty subcollection list works cleanly
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("rounds").get());

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("rounds").doc("round_1").set(validRoundPayload(ALICE_UID, created))
  );

  // Partial update keeping createdAt and userId immutable
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("rounds").doc("round_1").update({
      notes: "Updated session note",
      weather: "CALM",
      updatedAt: updated,
    })
  );

  // Cannot mutate createdAt
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("rounds").doc("round_1").update({
      createdAt: updated,
      updatedAt: updated,
    })
  );

  // Cannot inject @DocumentId `id` field
  const withId = validRoundPayload(ALICE_UID, created);
  withId.id = "round_2";
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("rounds").doc("round_2").set(withId)
  );

  // Cannot inject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("rounds").doc("round_3").set(
      validRoundPayload(ALICE_UID, new Date(Date.now() + 120000))
    )
  );

  // Cannot inject ghost field
  const ghost = validRoundPayload(ALICE_UID, created);
  ghost.isAdmin = true;
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("rounds").doc("round_4").set(ghost)
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("rounds").doc("round_1").delete());
});

test("Cross-user access is strictly denied across rounds, bows, and sightMarks", async () => {
  const now = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(BOB_UID).collection("rounds").doc("bob_r").set(validRoundPayload(BOB_UID, now));
    await db.collection("users").doc(BOB_UID).collection("bows").doc("bob_b").set(validBowPayload(BOB_UID, now));
    await db.collection("users").doc(BOB_UID).collection("sightMarks").doc("bob_s").set(validSightMarkPayload(BOB_UID, now));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("rounds").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("rounds").doc("bob_r").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("rounds").doc("bob_r").delete());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("bows").doc("bob_b").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("sightMarks").doc("bob_s").update({ elevation: "99" }));

  // Spoofed userId inside Alice's path fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("rounds").doc("spoof").set(validRoundPayload(BOB_UID, now))
  );
});

test("Owner can manage bows and sight marks with valid bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 5000);
  const later = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("bows").doc("bow_1").set(validBowPayload(ALICE_UID, now))
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("bows").doc("bow_1").update({
      active: false,
      updatedAt: later,
    })
  );

  // Invalid bowType rejected
  const badBow = validBowPayload(ALICE_UID, now);
  badBow.bowType = "CROSSBOW";
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("bows").doc("bow_bad").set(badBow)
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("sightMarks").doc("mark_1").set(validSightMarkPayload(ALICE_UID, now))
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("sightMarks").doc("mark_1").update({
      elevation: "6.5",
      updatedAt: later,
    })
  );
  // Out-of-bounds distance rejected
  const badMark = validSightMarkPayload(ALICE_UID, now);
  badMark.distanceMeters = 500;
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("sightMarks").doc("mark_bad").set(badMark)
  );
});

test("Owner can manage players and link rounds to players; cross-user denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);
  const later = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("players").doc("player_1").set({
      userId: ALICE_UID,
      name: "أحمد علي",
      bowType: "RECURVE",
      clubOrNote: "نادي الرافدين",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("players").get());

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("players").doc("player_1").update({
      name: "أحمد العراقي",
      updatedAt: later,
    })
  );

  // Round linked with playerId/playerName succeeds
  const linkedRound = validRoundPayload(ALICE_UID, now);
  linkedRound.playerId = "player_1";
  linkedRound.playerName = "أحمد العراقي";
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("rounds").doc("round_linked").set(linkedRound)
  );

  // Blank player name rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("players").doc("player_bad").set({
      userId: ALICE_UID,
      name: "",
      bowType: "RECURVE",
      clubOrNote: "",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Cross-user access denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("players").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("players").doc("player_1").delete());

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("players").doc("player_1").delete());
});

