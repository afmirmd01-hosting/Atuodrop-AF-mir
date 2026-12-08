const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";
const ADMIN_UID = "admin_ateeq_789";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfilePayload(uid, email) {
  const now = new Date(Date.now() - 1000);
  return {
    userId: uid,
    email,
    displayName: "Test User",
    pro: false,
    blocked: false,
    admin: false,
    plan: "NONE",
    maxDevices: 1,
    createdAt: now,
    updatedAt: now,
  };
}

function validPaymentPayload(uid, email, plan = "1_MOBILE") {
  const now = new Date(Date.now() - 1000);
  return {
    userId: uid,
    userEmail: email,
    plan,
    amount: plan === "4_MOBILE" ? 5000 : 1500,
    paymentMethod: "JazzCash",
    senderNumber: "03001234567",
    trxId: "TRX99887766",
    screenshotBase64: "A".repeat(120),
    status: "pending",
    createdAt: now,
    updatedAt: now,
  };
}

function validDevicePayload(uid, deviceId, slot = 0) {
  const now = new Date(Date.now() - 1000);
  return {
    userId: uid,
    deviceId,
    deviceName: "Samsung S24",
    slot,
    createdAt: now,
    updatedAt: now,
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

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("payments").get());
  await assertFails(unauthDb.collection("devices").get());
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .set(validProfilePayload(ALICE_UID, "alice@gmail.com"))
  );
});

test("User profile creation, self-escalation rejection, and cross-user isolation", async () => {
  const aliceDb = testEnv
    .authenticatedContext(ALICE_UID, { email: "alice@gmail.com", email_verified: true })
    .firestore();
  const bobDb = testEnv
    .authenticatedContext(BOB_UID, { email: "bob@gmail.com", email_verified: true })
    .firestore();

  // Valid self-create succeeds
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .set(validProfilePayload(ALICE_UID, "alice@gmail.com"))
  );

  // Self-escalation on create (pro: true or admin: true or maxDevices: 4) fails
  await assertFails(
    bobDb
      .collection("users")
      .doc(BOB_UID)
      .set({ ...validProfilePayload(BOB_UID, "bob@gmail.com"), pro: true })
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(BOB_UID)
      .set({ ...validProfilePayload(BOB_UID, "bob@gmail.com"), admin: true })
  );

  // Self-update of displayName succeeds, but updating pro/blocked/plan/maxDevices fails
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice Pro",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      pro: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user read & list users denied for non-admin
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").get());
});

test("Email spoofing test: unverified admin email is denied admin privileges", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx
      .firestore()
      .collection("users")
      .doc(ALICE_UID)
      .set(validProfilePayload(ALICE_UID, "alice@gmail.com"));
  });

  const spoofedAdminDb = testEnv
    .authenticatedContext("spoof_uid", {
      email: "atequnar1@gmail.com",
      email_verified: false,
    })
    .firestore();

  await assertFails(spoofedAdminDb.collection("users").get());
  await assertFails(
    spoofedAdminDb.collection("users").doc(ALICE_UID).update({
      pro: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Payments: user can submit & query own payments, admin can approve/reject, terminal state locked", async () => {
  const aliceDb = testEnv
    .authenticatedContext(ALICE_UID, { email: "alice@gmail.com", email_verified: true })
    .firestore();
  const bobDb = testEnv
    .authenticatedContext(BOB_UID, { email: "bob@gmail.com", email_verified: true })
    .firestore();
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, {
      email: "atequnar1@gmail.com",
      email_verified: true,
    })
    .firestore();

  // Valid pending payment create succeeds
  await assertSucceeds(
    aliceDb
      .collection("payments")
      .doc("pay_1")
      .set(validPaymentPayload(ALICE_UID, "alice@gmail.com", "1_MOBILE"))
  );

  // Submitting pre-approved payment, missing screenshot, or mismatched amount fails
  await assertFails(
    aliceDb
      .collection("payments")
      .doc("pay_bad_status")
      .set({ ...validPaymentPayload(ALICE_UID, "alice@gmail.com"), status: "approved" })
  );
  await assertFails(
    aliceDb
      .collection("payments")
      .doc("pay_bad_screenshot")
      .set({ ...validPaymentPayload(ALICE_UID, "alice@gmail.com"), screenshotBase64: "short" })
  );
  await assertFails(
    aliceDb
      .collection("payments")
      .doc("pay_bad_amount")
      .set({ ...validPaymentPayload(ALICE_UID, "alice@gmail.com", "4_MOBILE"), amount: 1500 })
  );

  // Filtered query succeeds for owner; unfiltered query fails for non-admin
  await assertSucceeds(
    aliceDb.collection("payments").where("userId", "==", ALICE_UID).get()
  );
  await assertFails(aliceDb.collection("payments").get());
  await assertFails(bobDb.collection("payments").doc("pay_1").get());

  // Non-admin cannot approve their own payment
  await assertFails(
    aliceDb.collection("payments").doc("pay_1").update({
      status: "approved",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Verified Admin can list all payments and approve pending payment
  await assertSucceeds(adminDb.collection("payments").get());
  await assertSucceeds(
    adminDb.collection("payments").doc("pay_1").update({
      status: "approved",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Terminal state locking: already approved payment cannot be changed again
  await assertFails(
    adminDb.collection("payments").doc("pay_1").update({
      status: "rejected",
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("Device slots: enforces PRO requirement and 1_MOBILE vs 4_MOBILE device limit", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const now = new Date(Date.now() - 10000);
    await ctx.firestore().collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "alice@gmail.com",
      displayName: "Alice",
      pro: false,
      blocked: false,
      admin: false,
      plan: "NONE",
      maxDevices: 1,
      createdAt: now,
      updatedAt: now,
    });
  });

  const aliceDb = testEnv
    .authenticatedContext(ALICE_UID, { email: "alice@gmail.com", email_verified: true })
    .firestore();
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, {
      email: "atequnar1@gmail.com",
      email_verified: true,
    })
    .firestore();

  // Locked user (pro == false) cannot register a device
  await assertFails(
    aliceDb
      .collection("devices")
      .doc(`${ALICE_UID}_slot_0`)
      .set(validDevicePayload(ALICE_UID, "android_dev1", 0))
  );

  // Admin enables PRO (1_MOBILE)
  await assertSucceeds(
    adminDb.collection("users").doc(ALICE_UID).update({
      pro: true,
      plan: "1_MOBILE",
      maxDevices: 1,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Slot 0 succeeds, Slot 1 fails on 1_MOBILE
  await assertSucceeds(
    aliceDb
      .collection("devices")
      .doc(`${ALICE_UID}_slot_0`)
      .set(validDevicePayload(ALICE_UID, "android_dev1", 0))
  );
  await assertFails(
    aliceDb
      .collection("devices")
      .doc(`${ALICE_UID}_slot_1`)
      .set(validDevicePayload(ALICE_UID, "android_dev2", 1))
  );

  // Owner cannot overwrite slot 0 with a different deviceId
  await assertFails(
    aliceDb.collection("devices").doc(`${ALICE_UID}_slot_0`).update({
      deviceId: "android_dev2",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Owner CAN update deviceName/updatedAt on their own device and delete on logout
  await assertSucceeds(
    aliceDb.collection("devices").doc(`${ALICE_UID}_slot_0`).update({
      deviceName: "Samsung S24 Ultra",
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertSucceeds(
    aliceDb.collection("devices").doc(`${ALICE_UID}_slot_0`).delete()
  );

  // Unfiltered devices query fails for non-admin, filtered query succeeds
  await assertFails(aliceDb.collection("devices").get());
  await assertSucceeds(
    aliceDb.collection("devices").where("userId", "==", ALICE_UID).get()
  );
});
