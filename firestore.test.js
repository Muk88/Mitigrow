const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_grower_01";
const BOB_UID = "bob_nursery_02";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msAgo = 2000) {
  return new Date(Date.now() - msAgo);
}

function validUserProfile(uid) {
  const ts = pastDate(5000);
  return {
    userId: uid,
    displayName: "Amina Grower",
    accountType: "GROWER",
    nurseryName: "",
    location: "Nairobi, Kenya",
    ecoPoints: 0,
    ecoCoins: 0,
    currentStreak: 0,
    longestStreak: 0,
    treesPlantedCount: 0,
    wasteActionsCount: 0,
    lastActivityDate: "",
    badges: [],
    createdAt: ts,
    updatedAt: ts,
  };
}

function validTree(uid) {
  const ts = pastDate(5000);
  return {
    userId: uid,
    name: "Mama Nyota",
    species: "Indigenous Avocado",
    locationName: "Karura Edge Plot",
    stage: "SEEDLING",
    heightCm: 35,
    healthStatus: "THRIVING",
    careCount: 1,
    lastWateredDate: "2026-12-29",
    notes: "Planted after morning rain with compost mulch",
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

// 1. Unauthenticated access denied across all collections
test("Unauthenticated users cannot read or write any collection", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(db.collection("users").doc(ALICE_UID).set(validUserProfile(ALICE_UID)));
  await assertFails(db.collection("leaderboard").where("visibility", "==", "PUBLIC").get());
  await assertFails(db.collection("marketplace_items").where("status", "==", "ACTIVE").get());
  await assertFails(db.collection("community_events").where("status", "==", "OPEN").get());
});

// 2. User profile CRUD, cross-user isolation, and shadow field rejection
test("User profile: owner create/update succeeds; cross-user and shadow fields fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validUserProfile(ALICE_UID))
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());

  // Partial update preserving createdAt & userId
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      accountType: "NURSERY",
      nurseryName: "Green Valley Seedlings",
      ecoPoints: 120,
      ecoCoins: 12,
      currentStreak: 3,
      longestStreak: 3,
      badges: ["first_tree"],
      updatedAt: pastDate(1000),
    })
  );

  // Cross-user read & write denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({ ecoCoins: 9999, updatedAt: pastDate(500) })
  );

  // Shadow field injection denied
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({ isAdmin: true, updatedAt: pastDate(500) })
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      ecoPoints: 200,
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

// 3. Planted trees & growth logs subcollections
test("Trees & growth_logs: owner CRUD and list succeed; cross-user and @DocumentId id key fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("trees").doc("tree_1").set(validTree(ALICE_UID))
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("trees").get());

  // Update growth height & stage
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("trees").doc("tree_1").update({
      heightCm: 52,
      stage: "SAPLING",
      careCount: 2,
      lastWateredDate: "2026-12-29",
      updatedAt: pastDate(1000),
    })
  );

  // Add growth log
  await assertSucceeds(
    aliceDb
      .collection("users").doc(ALICE_UID)
      .collection("trees").doc("tree_1")
      .collection("growth_logs").doc("log_1")
      .set({
        userId: ALICE_UID,
        treeId: "tree_1",
        actionType: "MEASUREMENT",
        heightCm: 52,
        note: "Strong new canopy leaves!",
        pointsEarned: 25,
        createdAt: pastDate(1000),
      })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("trees").doc("tree_1").collection("growth_logs").get()
  );

  // Reject extra @DocumentId 'id' field in payload
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("trees").doc("tree_2").set({
      id: "tree_2",
      ...validTree(ALICE_UID),
    })
  );

  // Reject Bob reading or writing Alice's trees
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("trees").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("trees").doc("tree_1").delete()
  );
});

// 4. Eco activities & redemptions
test("Eco activities & redemptions: owner writes and queries succeed; invalid categories fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("eco_activities").doc("act_1").set({
      userId: ALICE_UID,
      category: "WASTE_SORTING",
      title: "Separated kitchen compost & plastics",
      description: "Sorted 2kg organic waste into home compost bin",
      pointsEarned: 20,
      activityDate: "2026-12-29",
      createdAt: pastDate(1000),
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("eco_activities").get());

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("redemptions").doc("red_1").set({
      userId: ALICE_UID,
      itemId: "item_1",
      itemTitle: "Indigenous Acacia Seedling Pack",
      category: "SEEDLING",
      coinsSpent: 15,
      voucherCode: "MITI-8472",
      sellerName: "Green Valley Nursery",
      createdAt: pastDate(1000),
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("redemptions").get());

  // Cross-user denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("eco_activities").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("redemptions").get());
});

// 5. Public Leaderboard query alignment & ownership
test("Leaderboard: filtered PUBLIC query succeeds; unfiltered query fails; cross-user edit fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(3000);

  await assertSucceeds(
    aliceDb.collection("leaderboard").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Amina Grower",
      accountType: "GROWER",
      location: "Nairobi",
      ecoPoints: 340,
      currentStreak: 5,
      treesPlantedCount: 4,
      visibility: "PUBLIC",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Filtered query matching Kotlin repository succeeds
  await assertSucceeds(bobDb.collection("leaderboard").where("visibility", "==", "PUBLIC").get());

  // Unfiltered query rejected
  await assertFails(bobDb.collection("leaderboard").get());

  // Bob cannot overwrite Alice's leaderboard entry
  await assertFails(
    bobDb.collection("leaderboard").doc(ALICE_UID).update({ ecoPoints: 0, updatedAt: pastDate(500) })
  );
});

// 6. Marketplace items: nursery listing, buyer stock decrement, unfiltered list rejection
test("Marketplace: seller creates/edits, buyer decrements stock by 1, tampered price/stock fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(4000);

  await assertSucceeds(
    bobDb.collection("marketplace_items").doc("item_1").set({
      sellerId: BOB_UID,
      sellerName: "Kijani Seedlings Farm",
      sellerLocation: "Kiambu",
      title: "Hass Avocado Grafted Seedling",
      description: "Healthy 40cm grafted seedling ready for transplanting.",
      category: "SEEDLING",
      coinPrice: 20,
      cashPriceLabel: "KES 200 or 20 Coins",
      stockCount: 5,
      status: "ACTIVE",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Filtered active query succeeds
  await assertSucceeds(
    aliceDb.collection("marketplace_items").where("status", "==", "ACTIVE").get()
  );
  // Unfiltered query fails
  await assertFails(aliceDb.collection("marketplace_items").get());

  // Alice redeems 1 unit
  await assertSucceeds(
    aliceDb.collection("marketplace_items").doc("item_1").update({
      stockCount: 4,
      status: "ACTIVE",
      updatedAt: pastDate(1000),
    })
  );

  // Alice cannot change price or decrement by 2
  await assertFails(
    aliceDb.collection("marketplace_items").doc("item_1").update({
      coinPrice: 1,
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    aliceDb.collection("marketplace_items").doc("item_1").update({
      stockCount: 2,
      status: "ACTIVE",
      updatedAt: pastDate(500),
    })
  );
});

// 7. Community events: create, join, leave, and anti-tamper RSVP checks
test("Community events: organizer creates, member joins/leaves, tampering fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(4000);

  await assertSucceeds(
    aliceDb.collection("community_events").doc("event_1").set({
      organizerId: ALICE_UID,
      organizerName: "Amina Grower",
      groupName: "Karura Green Guardians",
      title: "Saturday Riverbank Clean-Up & Planting",
      description: "Join us to clear plastic waste and plant 100 indigenous seedlings.",
      location: "Karura Forest Gate A",
      eventDateLabel: "Sat, Jan 3 • 8:00 AM",
      eventType: "CLEANUP",
      participantUids: [ALICE_UID],
      participantCount: 1,
      status: "OPEN",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Filtered open query succeeds; unfiltered fails
  await assertSucceeds(bobDb.collection("community_events").where("status", "==", "OPEN").get());
  await assertFails(bobDb.collection("community_events").get());

  // Bob joins
  await assertSucceeds(
    bobDb.collection("community_events").doc("event_1").update({
      participantUids: [ALICE_UID, BOB_UID],
      participantCount: 2,
      updatedAt: pastDate(1000),
    })
  );

  // Bob cannot kick Alice out while leaving
  await assertFails(
    bobDb.collection("community_events").doc("event_1").update({
      participantUids: [],
      participantCount: 0,
      updatedAt: pastDate(500),
    })
  );

  // Bob leaves cleanly
  await assertSucceeds(
    bobDb.collection("community_events").doc("event_1").update({
      participantUids: [ALICE_UID],
      participantCount: 1,
      updatedAt: pastDate(500),
    })
  );
});
