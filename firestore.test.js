const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const CREATOR_UID = "creator_alice_01";
const MEMBER_UID = "member_bob_02";
const OTHER_MEMBER_UID = "member_carol_03";
const OUTSIDER_UID = "outsider_eve_04";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
}

function validTripPayload(overrides = {}) {
  const ts = pastDate(10000);
  return {
    creatorUid: CREATOR_UID,
    memberUids: [CREATOR_UID, MEMBER_UID, OTHER_MEMBER_UID],
    name: "Munnar Monsoon Ride",
    description: "3-day multi-vehicle ride through Munnar and Vagamon",
    startDateEpochDay: 20500,
    endDateEpochDay: 20502,
    numberOfDays: 3,
    travellerCount: 4,
    tripType: "BIKE_TRIP",
    currencyCode: "INR",
    status: "UPCOMING",
    dailyFoodBudgetPerPersonMinor: 80000,
    startingLocationName: "Calicut",
    meetingPointName: "Thrissur Bypass",
    returnLocationName: "Calicut",
    roundTrip: true,
    draft: false,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function validExpensePayload(authorUid, overrides = {}) {
  const ts = pastDate(5000);
  return {
    tripId: "trip_1",
    creatorUid: CREATOR_UID,
    memberUids: [CREATOR_UID, MEMBER_UID, OTHER_MEMBER_UID],
    description: "Highway Fuel Refill",
    category: "FUEL",
    amountMinor: 105000,
    dateEpochDay: 20500,
    payerId: authorUid,
    payerName: "Bob",
    splitMethod: "EQUAL",
    shared: true,
    createdByUid: authorUid,
    createdAt: ts,
    updatedAt: ts,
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

test("Unauthenticated users cannot read or write profiles or trips", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("trips").get());
  await assertFails(unauthDb.collection("trips").doc("trip_1").set(validTripPayload()));
  await assertFails(unauthDb.collection("users").doc(CREATOR_UID).get());
});

test("User profile PII is strictly isolated to owner", async () => {
  const aliceDb = testEnv.authenticatedContext(CREATOR_UID).firestore();
  const bobDb = testEnv.authenticatedContext(MEMBER_UID).firestore();
  const ts = pastDate();

  await assertSucceeds(
    aliceDb.collection("users").doc(CREATOR_UID).set({
      userId: CREATOR_UID,
      displayName: "Alice",
      email: "alice@example.com",
      defaultCurrency: "INR",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(CREATOR_UID).get());
  await assertFails(bobDb.collection("users").doc(CREATOR_UID).get());
  await assertFails(bobDb.collection("users").get());
});

test("Creator can create, read, update, and delete their trip; members can read only; outsiders denied", async () => {
  const aliceDb = testEnv.authenticatedContext(CREATOR_UID).firestore();
  const bobDb = testEnv.authenticatedContext(MEMBER_UID).firestore();
  const eveDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();

  // Create matches Kotlin FsTrip.toFirestoreCreateMap (no "id" key)
  await assertSucceeds(aliceDb.collection("trips").doc("trip_1").set(validTripPayload()));

  // Filtered member list query succeeds for creator and member; unfiltered list fails
  await assertSucceeds(
    aliceDb.collection("trips").where("memberUids", "array-contains", CREATOR_UID).get()
  );
  await assertSucceeds(
    bobDb.collection("trips").where("memberUids", "array-contains", MEMBER_UID).get()
  );
  await assertFails(aliceDb.collection("trips").get());

  // Outsider cannot read
  await assertFails(eveDb.collection("trips").doc("trip_1").get());

  // Member CANNOT edit trip structure or delete trip
  await assertFails(
    bobDb.collection("trips").doc("trip_1").update({
      name: "Hijacked Trip Name",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(bobDb.collection("trips").doc("trip_1").delete());

  // Creator CAN update allowed fields
  await assertSucceeds(
    aliceDb.collection("trips").doc("trip_1").update({
      name: "Munnar & Wayanad Ride",
      updatedAt: pastDate(1000),
    })
  );

  // Shadow update with unexpected field rejected
  await assertFails(
    aliceDb.collection("trips").doc("trip_1").update({
      isAdminOverride: true,
      updatedAt: pastDate(1000),
    })
  );

  // Immutable createdAt mutation rejected
  await assertFails(
    aliceDb.collection("trips").doc("trip_1").update({
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb.collection("trips").doc("trip_2").set(
      validTripPayload({ createdAt: new Date(Date.now() + 60000), updatedAt: new Date(Date.now() + 60000) })
    )
  );

  // Creator can delete
  await assertSucceeds(aliceDb.collection("trips").doc("trip_1").delete());
});

test("Group members cannot manage membership or change their own role; creator can", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("trips").doc("trip_1").set(validTripPayload());
  });

  const aliceDb = testEnv.authenticatedContext(CREATOR_UID).firestore();
  const bobDb = testEnv.authenticatedContext(MEMBER_UID).firestore();
  const ts = pastDate();

  // Creator adds Bob as MEMBER
  await assertSucceeds(
    aliceDb.collection("trips").doc("trip_1").collection("members").doc("mem_bob").set({
      tripId: "trip_1",
      creatorUid: CREATOR_UID,
      memberUids: [CREATOR_UID, MEMBER_UID, OTHER_MEMBER_UID],
      userUid: MEMBER_UID,
      displayName: "Bob",
      role: "MEMBER",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bob can read membership, CANNOT escalate his role to CREATOR
  await assertSucceeds(bobDb.collection("trips").doc("trip_1").collection("members").doc("mem_bob").get());
  await assertFails(
    bobDb.collection("trips").doc("trip_1").collection("members").doc("mem_bob").update({
      role: "CREATOR",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    bobDb.collection("trips").doc("trip_1").collection("members").doc("mem_eve").set({
      tripId: "trip_1",
      creatorUid: MEMBER_UID,
      memberUids: [CREATOR_UID, MEMBER_UID, OUTSIDER_UID],
      userUid: OUTSIDER_UID,
      displayName: "Eve",
      role: "MEMBER",
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Members can add and edit their own expenses, cannot edit another member's expense; Creator has full authority", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("trips").doc("trip_1").set(validTripPayload());
  });

  const aliceDb = testEnv.authenticatedContext(CREATOR_UID).firestore();
  const bobDb = testEnv.authenticatedContext(MEMBER_UID).firestore();
  const carolDb = testEnv.authenticatedContext(OTHER_MEMBER_UID).firestore();
  const eveDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();

  // Bob creates his own expense
  await assertSucceeds(
    bobDb.collection("trips").doc("trip_1").collection("expenses").doc("exp_bob")
      .set(validExpensePayload(MEMBER_UID))
  );

  // Outsider cannot add expense
  await assertFails(
    eveDb.collection("trips").doc("trip_1").collection("expenses").doc("exp_eve")
      .set(validExpensePayload(OUTSIDER_UID))
  );

  // Carol (another member) can read Bob's expense, CANNOT edit or delete it
  await assertSucceeds(
    carolDb.collection("trips").doc("trip_1").collection("expenses").doc("exp_bob").get()
  );
  await assertFails(
    carolDb.collection("trips").doc("trip_1").collection("expenses").doc("exp_bob").update({
      amountMinor: 500,
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    carolDb.collection("trips").doc("trip_1").collection("expenses").doc("exp_bob").delete()
  );

  // Bob can update his own expense
  await assertSucceeds(
    bobDb.collection("trips").doc("trip_1").collection("expenses").doc("exp_bob").update({
      description: "Highway Fuel Refill (Updated)",
      amountMinor: 110000,
      updatedAt: pastDate(1000),
    })
  );

  // Creator Alice has final authority to edit and delete any trip expense
  await assertSucceeds(
    aliceDb.collection("trips").doc("trip_1").collection("expenses").doc("exp_bob").update({
      amountMinor: 108000,
      updatedAt: pastDate(1000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("trips").doc("trip_1").collection("expenses").doc("exp_bob").delete()
  );
});

test("Only Creator can manage and confirm settlements; members can view", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("trips").doc("trip_1").set(validTripPayload());
  });

  const aliceDb = testEnv.authenticatedContext(CREATOR_UID).firestore();
  const bobDb = testEnv.authenticatedContext(MEMBER_UID).firestore();
  const ts = pastDate();

  const settlement = {
    tripId: "trip_1",
    creatorUid: CREATOR_UID,
    memberUids: [CREATOR_UID, MEMBER_UID, OTHER_MEMBER_UID],
    fromParticipantId: MEMBER_UID,
    fromName: "Bob",
    toParticipantId: CREATOR_UID,
    toName: "Alice",
    amountMinor: 50000,
    settled: false,
    confirmedByUid: CREATOR_UID,
    createdAt: ts,
    updatedAt: ts,
  };

  // Member cannot create settlement
  await assertFails(
    bobDb.collection("trips").doc("trip_1").collection("settlements").doc("set_1").set({
      ...settlement,
      confirmedByUid: MEMBER_UID,
    })
  );

  // Creator can create & confirm settlement
  await assertSucceeds(
    aliceDb.collection("trips").doc("trip_1").collection("settlements").doc("set_1").set(settlement)
  );

  // Member can read settlement, cannot mark settled
  await assertSucceeds(
    bobDb.collection("trips").doc("trip_1").collection("settlements").doc("set_1").get()
  );
  await assertFails(
    bobDb.collection("trips").doc("trip_1").collection("settlements").doc("set_1").update({
      settled: true,
      confirmedByUid: MEMBER_UID,
      updatedAt: pastDate(1000),
    })
  );

  // Creator confirms settlement
  await assertSucceeds(
    aliceDb.collection("trips").doc("trip_1").collection("settlements").doc("set_1").update({
      settled: true,
      confirmedByUid: CREATOR_UID,
      updatedAt: pastDate(1000),
    })
  );
});
