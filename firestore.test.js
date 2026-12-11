const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_storekeeper";
const BOB_UID = "bob_other_unit";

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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

function validAssetPayload(now) {
  return {
    assetCode: "CMP-2026-001",
    name: "Dell OptiPlex 7010",
    category: "COMPUTER",
    assetType: "MAIN_SYSTEM",
    serialNumber: "SN-990123",
    specifications: "Core i7, 16GB RAM, 512GB SSD",
    accessoriesIncluded: "Power cable, USB Keyboard, Optical Mouse",
    totalQty: 10,
    storekeeperQty: 10,
    edpInchargeQty: 0,
    distributedQty: 0,
    condemnedQty: 0,
    condition: "SERVICEABLE",
    voucherNo: "RV-2026-01",
    remarks: "Initial central store receipt",
    createdAt: now,
    updatedAt: now,
  };
}

test("Unauthenticated user cannot read or write any ledger collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/assets`).get());
  await assertFails(
    unauthDb
      .collection(`users/${ALICE_UID}/assets`)
      .doc("asset_1")
      .set(validAssetPayload(now))
  );
  await assertFails(
    unauthDb.collection(`users/${ALICE_UID}/authorisations`).get()
  );
  await assertFails(
    unauthDb.collection(`users/${ALICE_UID}/condemnations`).get()
  );
});

test("Cross-user access is strictly denied across all subcollections", async () => {
  const now = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context
      .firestore()
      .collection(`users/${BOB_UID}/assets`)
      .doc("bob_asset")
      .set(validAssetPayload(now));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection(`users/${BOB_UID}/assets`).get());
  await assertFails(
    aliceDb.collection(`users/${BOB_UID}/assets`).doc("bob_asset").get()
  );
  await assertFails(
    aliceDb
      .collection(`users/${BOB_UID}/assets`)
      .doc("bob_asset")
      .update({ remarks: "Tampered", updatedAt: new Date(Date.now() - 1000) })
  );
});

test("Storekeeper asset create, stock conservation, and partial update succeed; unbalanced stock or extra id fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const assetRef = aliceDb.collection(`users/${ALICE_UID}/assets`).doc("asset_1");

  await assertSucceeds(assetRef.set(validAssetPayload(created)));
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/assets`).get());

  // Issue 4 units from Storekeeper to Incharge EDP (conservation holds: 6 + 4 + 0 + 0 == 10)
  await assertSucceeds(
    assetRef.update({
      storekeeperQty: 6,
      edpInchargeQty: 4,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Unbalanced quantities must be rejected
  await assertFails(
    assetRef.update({
      storekeeperQty: 6,
      edpInchargeQty: 5,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Shadow/extra @DocumentId field must be rejected
  await assertFails(
    aliceDb
      .collection(`users/${ALICE_UID}/assets`)
      .doc("asset_2")
      .set({ ...validAssetPayload(created), id: "asset_2" })
  );

  // Immutable createdAt mutation must be rejected
  await assertFails(
    assetRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Future timestamp must be rejected
  await assertFails(
    aliceDb
      .collection(`users/${ALICE_UID}/assets`)
      .doc("asset_future")
      .set(validAssetPayload(new Date(Date.now() + 60000)))
  );
});

test("LedgerMovement requires existing/batched parent asset and enforces acknowledgement terminal state", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Orphan movement without asset fails
  await assertFails(
    aliceDb
      .collection(`users/${ALICE_UID}/ledgerMovements`)
      .doc("mov_orphan")
      .set({
        assetId: "missing_asset",
        assetCode: "CMP-2026-001",
        assetName: "Dell OptiPlex 7010",
        movementType: "ISSUE_TO_EDP",
        fromCustodian: "Storekeeper",
        toCustodian: "Incharge EDP",
        sectionName: "EDP",
        quantity: 2,
        voucherNo: "IV-001",
        accessoriesNote: "Power cord, keyboard",
        acknowledgementStatus: "PENDING_ACK",
        remarks: "Issued to EDP",
        createdAt: created,
        updatedAt: created,
      })
  );

  // Atomic batch: create asset + movement succeeds (existsAfter)
  const batch = aliceDb.batch();
  const assetRef = aliceDb.collection(`users/${ALICE_UID}/assets`).doc("asset_b1");
  const movRef = aliceDb.collection(`users/${ALICE_UID}/ledgerMovements`).doc("mov_1");
  batch.set(assetRef, validAssetPayload(created));
  batch.set(movRef, {
    assetId: "asset_b1",
    assetCode: "CMP-2026-001",
    assetName: "Dell OptiPlex 7010",
    movementType: "ISSUE_TO_EDP",
    fromCustodian: "Storekeeper",
    toCustodian: "Incharge EDP",
    sectionName: "EDP",
    quantity: 2,
    voucherNo: "IV-002",
    accessoriesNote: "All accessories checked",
    acknowledgementStatus: "PENDING_ACK",
    remarks: "Pending EDP receipt",
    createdAt: created,
    updatedAt: created,
  });
  await assertSucceeds(batch.commit());

  // Acknowledge and complete movement
  await assertSucceeds(
    movRef.update({
      acknowledgementStatus: "COMPLETED",
      remarks: "Received by Incharge EDP",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Terminal COMPLETED movement cannot be mutated further
  await assertFails(
    movRef.update({
      acknowledgementStatus: "PENDING_ACK",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("AuthorisationRecord and CondemnationRecord validation and terminal DISPOSED lock", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb
      .collection(`users/${ALICE_UID}/authorisations`)
      .doc("auth_1")
      .set({
        category: "COMPUTER",
        itemTitle: "Desktop Workstation",
        sectionName: "Accounts",
        authorisedQty: 12,
        demandQty: 4,
        demandStatus: "DEMAND_RAISED",
        demandRefNo: "DEM-2026-009",
        justification: "Shortage after condemnation",
        createdAt: created,
        updatedAt: created,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection(`users/${ALICE_UID}/assets`)
      .doc("asset_c1")
      .set(validAssetPayload(created))
  );

  const condRef = aliceDb
    .collection(`users/${ALICE_UID}/condemnations`)
    .doc("cond_1");
  await assertSucceeds(
    condRef.set({
      assetId: "asset_c1",
      assetCode: "CMP-2026-001",
      assetName: "Dell OptiPlex 7010",
      category: "COMPUTER",
      quantity: 1,
      reportedBy: "INCHARGE_EDP",
      reason: "Motherboard burnt, BER",
      boardRefNo: "CB-2026-01",
      boardStatus: "PROPOSED",
      boardRemarks: "Queued for quarterly board",
      replacementDemanded: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    condRef.update({
      boardStatus: "DISPOSED",
      boardRemarks: "Auctioned & written off",
      replacementDemanded: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(
    condRef.update({
      boardStatus: "PROPOSED",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});
