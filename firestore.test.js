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

test("Unauthenticated user cannot read or write findings", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("findings").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("findings").doc("finding_1").set({
      userId: ALICE_UID,
      refNumber: 16,
      refDescription: "PHF Temperature",
      pointValue: 5,
      pointDeducted: true,
      location: "Deck 3 Galley",
      notes: "Cold holding above 41F",
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Authenticated owner: valid create, partial update, photo removal, and delete succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  const docRef = aliceDb.collection("users").doc(ALICE_UID).collection("findings").doc("finding_1");
  await assertSucceeds(
    docRef.set({
      userId: ALICE_UID,
      refNumber: 16,
      refDescription: "PHF Temperature",
      pointValue: 5,
      pointDeducted: true,
      location: "Deck 3, Galley",
      notes: "Walk-in chiller at 46F",
      photoBase64: "dGVzdA==",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("findings").get()
  );

  await assertSucceeds(
    docRef.update({
      pointDeducted: false,
      notes: "Verified corrective action",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    docRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field / @DocumentId 'id' injection
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("findings").doc("finding_2").set({
      id: "finding_2",
      userId: ALICE_UID,
      refNumber: 0,
      refDescription: "Internal Policy (Global HESS)",
      pointValue: 0,
      pointDeducted: true,
      location: "",
      notes: "",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject out-of-range refNumber
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("findings").doc("finding_3").set({
      userId: ALICE_UID,
      refNumber: 99,
      refDescription: "Invalid",
      pointValue: 1,
      pointDeducted: true,
      location: "",
      notes: "",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(docRef.delete());
});

test("Cross-user access is denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("users").doc(BOB_UID).collection("findings").doc("bob_f1").set({
      userId: BOB_UID,
      refNumber: 12,
      refDescription: "Hand washing; Hygiene practices",
      pointValue: 4,
      pointDeducted: true,
      location: "Bakery",
      notes: "Missing paper towels",
      createdAt: new Date(Date.now() - 5000),
      updatedAt: new Date(Date.now() - 5000),
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("findings").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("findings").doc("bob_f1").get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("findings").doc("bob_f1").update({
      notes: "Tampered",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("findings").doc("bob_f1").delete());
});

test("InspectionFindings: owner create/read/delete succeed and cross-user/invalid payloads fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const docRef = aliceDb.collection("users").doc(ALICE_UID).collection("inspectionFindings").doc("if_1");

  await assertSucceeds(
    docRef.set({
      userId: ALICE_UID,
      title: "Galley Cold Holding",
      description: "Walk-in chiller measured 46F during morning check.",
      category: "PHF Temperature",
      pointDeduction: 5,
      photoBase64: "dGVzdA==",
      timestamp: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("inspectionFindings").get()
  );

  // Reject blank title
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("inspectionFindings").doc("if_bad").set({
      userId: ALICE_UID,
      title: "",
      description: "Missing title",
      category: "Housekeeping",
      pointDeduction: 2,
      timestamp: new Date(Date.now() - 1000),
    })
  );

  // Reject oversized photoBase64
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("inspectionFindings").doc("if_big_photo").set({
      userId: ALICE_UID,
      title: "Oversized Photo",
      description: "Too large",
      category: "Housekeeping",
      pointDeduction: 1,
      photoBase64: "a".repeat(350001),
      timestamp: new Date(Date.now() - 1000),
    })
  );

  // Cross-user read denied
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("inspectionFindings").get());

  await assertSucceeds(docRef.delete());
});

