const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_ethio_1";
const BOB_UID = "bob_ethio_2";
const ADMIN_UID = "admin_ethio_root";
const ADMIN_EMAIL = "danitem077@gmail.com";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfile(uid, email = "alice@example.com") {
  const past = new Date(Date.now() - 5000);
  return {
    userId: uid,
    fullName: "Abebe Bikila",
    username: `user_${uid.toLowerCase().slice(0, 12)}`,
    phoneNumber: "+251911223344",
    email,
    age: 27,
    gender: "Male",
    weightKg: 68.5,
    heightCm: 176.0,
    fitnessGoal: "Weight Loss",
    activityLevel: "Moderately Active",
    preferredLanguage: "am",
    dailyCalorieGoal: 2150,
    onboardingCompleted: true,
    planTier: "free",
    subscriptionStatus: "free",
    workoutStreak: 0,
    createdAt: past,
    updatedAt: past,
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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated user is denied on users, meals, workouts, and verification_requests", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID)));
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("meal_logs").get());
  await assertFails(unauthDb.collection("verification_requests").doc(ALICE_UID).get());
});

test("Owner can update medical/budget/goal/language (with nullable optional fields), hydration, scans, and chat quota, but CANNOT self-activate", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      ...validProfile(ALICE_UID),
      targetMuscleGroup: null,
      medicalCondition: null,
      medications: null,
      mealBudgetTier: "budget",
    })
  );

  // Cannot self-escalate to active premium on create
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).set({
      ...validProfile(BOB_UID),
      planTier: "premium",
      subscriptionStatus: "active",
    })
  );

  // Language switcher & Goal/Muscle/Medical/Budget update succeeds cleanly
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      preferredLanguage: "om",
      fitnessGoal: "Gain Height",
      targetMuscleGroup: "",
      medicalCondition: "High Blood Pressure",
      medications: "Amlodipine 5mg",
      mealBudgetTier: "budget",
      dailyCalorieGoal: 2250,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Language-only update succeeds even with nullable fields existing
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      preferredLanguage: "en",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Valid hydration, scan, and chat quota increments
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      waterGlassesToday: 4,
      waterDateKey: "2026-12-17",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      dailyScanCount: 2,
      dailyScanDateKey: "2026-12-17",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      dailyChatCount: 3,
      dailyChatDateKey: "2026-12-17",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Self-activation MUST fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      subscriptionStatus: "active",
      planTier: "premium",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner can submit Telebirr verification with billing cycle & receipt upload <= 10MB, and expiry auto-lock obeys subscriptionEndDate", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID))
  );

  const reqTime = new Date(Date.now() - 1000);
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      subscriptionStatus: "pending_verification",
      requestedPlanTier: "economy",
      requestedBillingCycle: "annual",
      lastVerificationRequestAt: reqTime,
      updatedAt: reqTime,
    })
  );

  await assertSucceeds(
    aliceDb.collection("verification_requests").doc(ALICE_UID).set({
      userId: ALICE_UID,
      fullName: "Abebe Bikila",
      email: "alice@example.com",
      phoneNumber: "+251911223344",
      paymentMethod: "Telebirr",
      telebirrAccount: "0923242922",
      requestedPlanTier: "economy",
      requestedBillingCycle: "annual",
      amountEtb: 1000,
      receiptFileName: "telebirr_receipt.jpg",
      receiptMimeType: "image/jpeg",
      receiptSizeBytes: 245000,
      receiptPreviewBase64: "dGVzdA==",
      status: "pending_verification",
      createdAt: reqTime,
      updatedAt: reqTime,
    })
  );

  // Reject receipt > 10MB
  await assertFails(
    aliceDb.collection("verification_requests").doc(ALICE_UID).update({
      receiptSizeBytes: 12000000,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Seed active subscription whose endDate is in the FUTURE -> auto-expire by client MUST fail
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(ALICE_UID).update({
      planTier: "premium",
      subscriptionStatus: "active",
      subscriptionStartDate: new Date(Date.now() - 86400000),
      subscriptionEndDate: new Date(Date.now() + 10 * 86400000),
    });
  });

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      subscriptionStatus: "expired",
      planTier: "free",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Move endDate to the PAST -> auto-expire by client MUST succeed
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(ALICE_UID).update({
      subscriptionEndDate: new Date(Date.now() - 60000),
    });
  });

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      subscriptionStatus: "expired",
      planTier: "free",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Super-Admin can search users/requests, activate plans, and issue 1-Time OTPs; user can redeem OTP strictly ONCE", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();

  const spoofedAdminDb = testEnv.authenticatedContext("spoof_1", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();

  await assertFails(spoofedAdminDb.collection("users").get());
  await assertFails(
    spoofedAdminDb.collection("users").doc(ALICE_UID).update({
      planTier: "premium",
      subscriptionStatus: "active",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  const realAdminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  // Admin can list users & verification requests
  await assertSucceeds(realAdminDb.collection("users").get());
  await assertSucceeds(realAdminDb.collection("verification_requests").get());

  // Admin issues 1-time OTP for Economy Annual
  await assertSucceeds(
    realAdminDb.collection("users").doc(ALICE_UID).update({
      pendingOtpCode: "EF-7K9P2M",
      pendingOtpPlanTier: "economy",
      pendingOtpBillingCycle: "annual",
      pendingOtpUsed: false,
      pendingOtpCreatedAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  const futureEnd = new Date(Date.now() + 365 * 86400000);
  const nowTs = new Date(Date.now() - 500);

  // Wrong OTP code FAILS
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      planTier: "economy",
      billingCycle: "annual",
      subscriptionStatus: "active",
      subscriptionStartDate: nowTs,
      subscriptionEndDate: futureEnd,
      pendingOtpUsed: true,
      redeemedOtpCode: "EF-WRONG1",
      updatedAt: nowTs,
    })
  );

  // Escalating tier from economy -> premium on OTP redemption FAILS
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      planTier: "premium",
      billingCycle: "annual",
      subscriptionStatus: "active",
      subscriptionStartDate: nowTs,
      subscriptionEndDate: futureEnd,
      pendingOtpUsed: true,
      redeemedOtpCode: "EF-7K9P2M",
      updatedAt: nowTs,
    })
  );

  // Exact OTP redemption SUCCEEDS once
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      planTier: "economy",
      billingCycle: "annual",
      subscriptionStatus: "active",
      subscriptionStartDate: nowTs,
      subscriptionEndDate: futureEnd,
      pendingOtpUsed: true,
      redeemedOtpCode: "EF-7K9P2M",
      updatedAt: nowTs,
    })
  );

  // Reusing the already-used OTP to extend/reactivate subscription FAILS
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      planTier: "economy",
      billingCycle: "annual",
      subscriptionStatus: "active",
      subscriptionStartDate: new Date(Date.now() - 200),
      subscriptionEndDate: new Date(Date.now() + 730 * 86400000),
      pendingOtpUsed: true,
      redeemedOtpCode: "EF-7K9P2M",
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("Meal logs (with 2.1 full nutrients) and Workout logs enforce strict per-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("meal_logs").doc("meal_1").set({
      userId: ALICE_UID,
      foodName: "Injera with Shiro Wat",
      portionSize: "1 Injera + 1.5 cups",
      calories: 520,
      proteinGrams: 18.5,
      carbsGrams: 76.0,
      fatsGrams: 14.0,
      fiberGrams: 9.2,
      sugarGrams: 3.1,
      sodiumMg: 410.0,
      micronutrients: "Iron, Magnesium, Folate",
      mineralsDetail: "Iron: 4.5mg, Calcium: 95mg, Potassium: 420mg",
      vitaminsDetail: "Vit B6: 0.35mg, Folate: 85mcg",
      healthScore: 8,
      dietaryAdvice: "Great complex carbs and plant protein.",
      dateKey: "2026-12-17",
      mealType: "Lunch",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Cross-user access denied
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("meal_logs").get()
  );

  // Workout log create & exercise completion toggle
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("workout_logs").doc("2026-12-17").set({
      userId: ALICE_UID,
      dateKey: "2026-12-17",
      routineTitle: "Gain Height Mobility",
      focusArea: "Spine & Posture",
      exercises: [{ id: "ex_1", name: "Cobra Stretch", targetMuscle: "Back", sets: 3, reps: "45 sec", restSeconds: 30 }],
      completedExerciseIds: [],
      totalExercises: 1,
      completed: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("workout_logs").doc("2026-12-17").update({
      completedExerciseIds: ["ex_1"],
      completed: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Unique usernames registry allows owner claim/release and blocks stealing another user's username", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 1000);

  // Alice claims @ethio_runner
  await assertSucceeds(
    aliceDb.collection("usernames").doc("ethio_runner").set({
      userId: ALICE_UID,
      updatedAt: ts,
    })
  );

  // Bob cannot claim already-taken @ethio_runner or delete Alice's claim
  await assertFails(
    bobDb.collection("usernames").doc("ethio_runner").set({
      userId: BOB_UID,
      updatedAt: ts,
    })
  );
  await assertFails(
    bobDb.collection("usernames").doc("ethio_runner").delete()
  );

  // Invalid format username is rejected
  await assertFails(
    bobDb.collection("usernames").doc("Bad Handle!").set({
      userId: BOB_UID,
      updatedAt: ts,
    })
  );

  // Listing all usernames is denied to prevent enumeration
  await assertFails(bobDb.collection("usernames").get());

  // Alice can release her old username
  await assertSucceeds(
    aliceDb.collection("usernames").doc("ethio_runner").delete()
  );
});

test("Admin email check is case-insensitive, /admins/{uid} works, and admin can verify legacy incomplete user docs", async () => {
  const past = new Date(Date.now() - 5000);
  const future = new Date(Date.now() + 30 * 24 * 60 * 60 * 1000);
  const legacyUid = "legacy_user_1";
  const delegatedAdminUid = "delegated_admin_1";

  // Seed legacy incomplete user doc (e.g. missing newer optional/profile fields), legacy verification request, and delegated admin doc
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminBypass = ctx.firestore();
    await adminBypass.collection("users").doc(legacyUid).set({
      userId: legacyUid,
      fullName: "L", // shorter than strict minLength=2 on new profile creates
      email: "legacy@example.com",
      planTier: "free",
      subscriptionStatus: "pending_verification",
      createdAt: past,
      updatedAt: past,
    });
    await adminBypass.collection("verification_requests").doc(legacyUid).set({
      userId: legacyUid,
      fullName: "Legacy User",
      email: "legacy@example.com",
      status: "pending_verification",
      requestedPlanTier: "premium",
      createdAt: past,
      updatedAt: past,
    });
    await adminBypass.collection("admins").doc(delegatedAdminUid).set({
      role: "admin",
      grantedAt: past,
    });
  });

  // Mixed-case verified admin email can list users and activate legacy user subscription
  const mixedCaseAdminDb = testEnv.authenticatedContext("mixed_admin", {
    email: "DaniTem077@Gmail.COM",
    email_verified: true,
  }).firestore();

  await assertSucceeds(mixedCaseAdminDb.collection("users").get());
  await assertSucceeds(
    mixedCaseAdminDb.collection("users").doc(legacyUid).update({
      planTier: "premium",
      billingCycle: "monthly",
      subscriptionStatus: "active",
      subscriptionStartDate: new Date(Date.now() - 1000),
      subscriptionEndDate: future,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    mixedCaseAdminDb.collection("verification_requests").doc(legacyUid).update({
      status: "approved",
      requestedPlanTier: "premium",
      requestedBillingCycle: "monthly",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Delegated admin in /admins/{uid} can read logs and issue OTP on legacy user doc
  const delegatedAdminDb = testEnv.authenticatedContext(delegatedAdminUid, {
    email: "helper@example.com",
    email_verified: true,
  }).firestore();
  await assertSucceeds(delegatedAdminDb.collection("users").doc(legacyUid).collection("meal_logs").get());
  await assertSucceeds(
    delegatedAdminDb.collection("users").doc(legacyUid).update({
      pendingOtpCode: "EF-123456",
      pendingOtpPlanTier: "economy",
      pendingOtpBillingCycle: "annual",
      pendingOtpUsed: false,
      pendingOtpCreatedAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Non-admin user is still strictly blocked from listing or activating legacy user
  const regularDb = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@example.com",
    email_verified: true,
  }).firestore();
  await assertFails(regularDb.collection("users").get());
  await assertFails(
    regularDb.collection("users").doc(legacyUid).update({
      planTier: "premium",
      subscriptionStatus: "active",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});


