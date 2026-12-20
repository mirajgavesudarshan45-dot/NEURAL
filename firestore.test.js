const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "root_admin_uid";
const ADMIN_EMAIL = "mirajgavesudarshan45@gmail.com";
const ALICE_UID = "alice_member_uid";
const BOB_UID = "bob_member_uid";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function adminContext() {
  return testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  });
}

function spoofedAdminContext() {
  return testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  });
}

function pastDate(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
}

function futureDate(offsetMs = 60000) {
  return new Date(Date.now() + offsetMs);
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

test("Unauthenticated users cannot read or write any vault collection", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("users").get());
  await assertFails(db.collection("courses").get());
  await assertFails(db.collection("seats").get());
  await assertFails(db.collection("audit_logs").get());
  await assertFails(db.collection("config").doc("security").get());
});

test("Root admin email spoofing with email_verified=false is strictly denied", async () => {
  const spoofDb = spoofedAdminContext().firestore();
  await assertFails(spoofDb.collection("users").get());
  await assertFails(
    spoofDb.collection("users").doc("spoof_uid").set({
      userId: "spoof_uid",
      fullName: "Fake Admin",
      email: ADMIN_EMAIL,
      role: "ADMIN",
      status: "APPROVED",
      clearanceLevel: "ROOT ADMIN",
      fingerprint: "DEAD-BEEF-1234",
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("Verified root admin initializes profile, config, and enforces hard 10-seat cap", async () => {
  const db = adminContext().firestore();
  const ts = pastDate();

  await assertSucceeds(
    db.collection("users").doc(ADMIN_UID).set({
      userId: ADMIN_UID,
      fullName: "Root Admin",
      email: ADMIN_EMAIL,
      role: "ADMIN",
      status: "APPROVED",
      clearanceLevel: "ROOT ADMIN",
      fingerprint: "ABCD-EF01-2345",
      createdAt: ts,
      updatedAt: ts,
      approvedAt: ts,
    })
  );

  // Seat 1 and seat 10 allowed
  await assertSucceeds(
    db.collection("seats").doc("seat_1").set({
      seatNumber: 1,
      userId: ALICE_UID,
      memberEmail: "alice@example.com",
      memberName: "Alice",
      assignedAt: ts,
    })
  );
  await assertSucceeds(
    db.collection("seats").doc("seat_10").set({
      seatNumber: 10,
      userId: BOB_UID,
      memberEmail: "bob@example.com",
      memberName: "Bob",
      assignedAt: ts,
    })
  );

  // Seat 11 & seat 0 mathematically blocked by security rules!
  await assertFails(
    db.collection("seats").doc("seat_11").set({
      seatNumber: 11,
      userId: "charlie_uid",
      memberEmail: "charlie@example.com",
      memberName: "Charlie",
      assignedAt: ts,
    })
  );
  await assertFails(
    db.collection("seats").doc("seat_0").set({
      seatNumber: 0,
      userId: "zero_uid",
      memberEmail: "zero@example.com",
      memberName: "Zero",
      assignedAt: ts,
    })
  );
});

test("Member self-registration forces PENDING, prevents role escalation & PII leaks", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const ts = pastDate();

  // Valid PENDING request succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      fullName: "Alice Member",
      email: "alice@example.com",
      role: "MEMBER",
      status: "PENDING",
      clearanceLevel: "UNVERIFIED",
      fingerprint: "1111-2222-3333",
      note: "Core research member",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Cannot self-approve
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      status: "APPROVED",
      seatNumber: 1,
      updatedAt: pastDate(1000),
    })
  );

  // Cannot list all users (PII isolation)
  await assertFails(aliceDb.collection("users").get());

  // Cannot create ADMIN or APPROVED account on register
  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@example.com",
    email_verified: true,
  }).firestore();
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      fullName: "Bob Attacker",
      email: "bob@example.com",
      role: "ADMIN",
      status: "APPROVED",
      clearanceLevel: "ROOT ADMIN",
      fingerprint: "9999-8888-7777",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject shadow field (`id` or `isVerified`)
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      id: BOB_UID,
      userId: BOB_UID,
      fullName: "Bob Ghost",
      email: "bob@example.com",
      role: "MEMBER",
      status: "PENDING",
      clearanceLevel: "UNVERIFIED",
      fingerprint: "9999-8888-7777",
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Course & Video access strictly respects explicit grantedUids and openToAllApproved", async () => {
  const ts = pastDate();
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const admin = ctx.firestore();
    await admin.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      fullName: "Alice",
      email: "alice@example.com",
      role: "MEMBER",
      status: "APPROVED",
      seatNumber: 1,
      clearanceLevel: "LEVEL 2",
      fingerprint: "1111-2222-3333",
      createdAt: ts,
      updatedAt: ts,
      approvedAt: ts,
    });
    await admin.collection("courses").doc("course_secret").set({
      title: "Crypto Vault Ops",
      subtitle: "Restricted operations",
      category: "CRYPTO",
      coverKey: "security",
      clearanceRequired: "LEVEL 2",
      openToAllApproved: false,
      grantedUids: [ALICE_UID],
      createdBy: ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    });
    await admin.collection("courses").doc("course_secret").collection("videos").doc("vid_1").set({
      courseId: "course_secret",
      title: "Lesson 1: Keystores",
      durationLabel: "18 min",
      sourceUrl: "https://example.com/secure.mp4",
      notes: "Encrypted notes",
      orderIndex: 0,
      openToAllApproved: false,
      grantedUids: [ALICE_UID],
      createdAt: ts,
      updatedAt: ts,
    });
    await admin.collection("courses").doc("course_other").set({
      title: "Bob Only Course",
      subtitle: "Not granted to Alice",
      category: "SYSTEMS",
      coverKey: "systems",
      clearanceRequired: "LEVEL 3",
      openToAllApproved: false,
      grantedUids: [BOB_UID],
      createdBy: ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  // Allowed: granted course & video get + aligned list query
  await assertSucceeds(aliceDb.collection("courses").doc("course_secret").get());
  await assertSucceeds(aliceDb.collection("courses").where("grantedUids", "array-contains", ALICE_UID).get());
  await assertSucceeds(
    aliceDb.collection("courses").doc("course_secret").collection("videos").where("grantedUids", "array-contains", ALICE_UID).get()
  );

  // Denied: Bob's restricted course & unfiltered list
  await assertFails(aliceDb.collection("courses").doc("course_other").get());
  await assertFails(aliceDb.collection("courses").get());

  // Denied: unsafe video URL schemes (javascript:, http://) and future timestamp
  const aDb = adminContext().firestore();
  await assertFails(
    aDb.collection("courses").doc("course_secret").collection("videos").doc("bad_vid").set({
      courseId: "course_secret",
      title: "Bad Scheme",
      durationLabel: "5 min",
      sourceUrl: "javascript:alert(1)",
      notes: "",
      orderIndex: 1,
      openToAllApproved: false,
      grantedUids: [ALICE_UID],
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    aDb.collection("courses").doc("course_secret").collection("videos").doc("future_vid").set({
      courseId: "course_secret",
      title: "Future Time",
      durationLabel: "5 min",
      sourceUrl: "https://example.com/ok.mp4",
      notes: "",
      orderIndex: 1,
      openToAllApproved: false,
      grantedUids: [ALICE_UID],
      createdAt: futureDate(),
      updatedAt: futureDate(),
    })
  );
});

test("Audit logs are strictly Admin append-only (no updates or deletes)", async () => {
  const aDb = adminContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = pastDate();

  const logData = {
    actorEmail: ADMIN_EMAIL,
    action: "USER_APPROVED",
    target: "alice@example.com",
    details: "Assigned seat #01",
    prevHash: "0".repeat(64),
    entryHash: "a".repeat(64),
    eventTimestampMs: Date.now(),
    createdAt: ts,
  };

  await assertSucceeds(aDb.collection("audit_logs").doc("log_1").set(logData));
  await assertFails(aDb.collection("audit_logs").doc("log_1").update({ details: "tampered" }));
  await assertFails(aDb.collection("audit_logs").doc("log_1").delete());
  await assertFails(aliceDb.collection("audit_logs").get());
  await assertFails(aliceDb.collection("audit_logs").doc("log_2").set(logData));
});

test("Per-user video progress is strictly isolated under /users/{uid}/progress", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("progress").doc("vid_1").set({
      userId: ALICE_UID,
      videoId: "vid_1",
      courseId: "course_secret",
      completed: true,
      updatedAt: ts,
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("progress").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("progress").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("progress").doc("vid_1").get());
});

test("Pending members cannot read openToAllApproved courses or spoof registration email", async () => {
  const ts = pastDate();
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const admin = ctx.firestore();
    await admin.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      fullName: "Bob Pending",
      email: "bob@example.com",
      role: "MEMBER",
      status: "PENDING",
      clearanceLevel: "UNVERIFIED",
      fingerprint: "2222-3333-4444",
      createdAt: ts,
      updatedAt: ts,
    });
    await admin.collection("courses").doc("course_open").set({
      title: "All Approved Course",
      subtitle: "Only for approved seats",
      category: "CORE",
      coverKey: "neural",
      clearanceRequired: "LEVEL 1",
      openToAllApproved: true,
      grantedUids: [],
      createdBy: ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@example.com",
    email_verified: true,
  }).firestore();
  await assertFails(bobDb.collection("courses").where("openToAllApproved", "==", true).get());
  await assertFails(bobDb.collection("courses").doc("course_open").get());

  const carolDb = testEnv.authenticatedContext("carol_uid", {
    email: "carol@example.com",
    email_verified: true,
  }).firestore();
  await assertFails(
    carolDb.collection("users").doc("carol_uid").set({
      userId: "carol_uid",
      fullName: "Carol Spoof",
      email: "alice@example.com",
      role: "MEMBER",
      status: "PENDING",
      clearanceLevel: "UNVERIFIED",
      fingerprint: "5555-6666-7777",
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Admin vault password and 9 member username/password slots are strictly Admin-only and hard-capped", async () => {
  const aDb = adminContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const ts = pastDate();
  const sampleSalt = "ABCDEFGHIJKLMNOPQRSTUV==";
  const sampleHash = "H256:120000:YWJjZGVmZ2hpamtsbW5vcHFyc3R1dnd4eXoxMjM0NTY=";

  // Admin can save master vault password hash
  await assertSucceeds(
    aDb.collection("config").doc("admin_vault").set({
      username: "admin",
      salt: sampleSalt,
      passwordHash: sampleHash,
      updatedBy: ADMIN_UID,
      updatedAt: ts,
    })
  );
  // Plaintext password rejected by format rule
  await assertFails(
    aDb.collection("config").doc("admin_vault").set({
      username: "admin",
      salt: sampleSalt,
      passwordHash: "MyPlainPassword123",
      updatedBy: ADMIN_UID,
      updatedAt: ts,
    })
  );
  // Non-admin cannot read or write admin vault password
  await assertFails(aliceDb.collection("config").doc("admin_vault").get());
  await assertFails(aliceDb.collection("vault_slots").get());

  // Slots 1 and 9 succeed
  await assertSucceeds(
    aDb.collection("vault_slots").doc("slot_1").set({
      slotNumber: 1,
      username: "member.one",
      displayName: "Member One",
      salt: sampleSalt,
      passwordHash: sampleHash,
      active: true,
      clearanceLevel: "LEVEL 1",
      grantedCourseIds: ["course_secret"],
      fingerprint: "1111-2222-3333",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aDb.collection("vault_slots").doc("slot_9").set({
      slotNumber: 9,
      username: "member9",
      displayName: "Member Nine",
      salt: sampleSalt,
      passwordHash: sampleHash,
      active: true,
      clearanceLevel: "LEVEL 2",
      grantedCourseIds: [],
      fingerprint: "9999-8888-7777",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  // Slot 10 and slot 0 mathematically blocked (1 Admin + 9 Members = 10 total!)
  await assertFails(
    aDb.collection("vault_slots").doc("slot_10").set({
      slotNumber: 10,
      username: "member10",
      displayName: "Overflow Member",
      salt: sampleSalt,
      passwordHash: sampleHash,
      active: true,
      clearanceLevel: "LEVEL 1",
      grantedCourseIds: [],
      fingerprint: "0000-1111-2222",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    aDb.collection("vault_slots").doc("slot_0").set({
      slotNumber: 0,
      username: "member0",
      displayName: "Zero Member",
      salt: sampleSalt,
      passwordHash: sampleHash,
      active: true,
      clearanceLevel: "LEVEL 1",
      grantedCourseIds: [],
      fingerprint: "0000-1111-2222",
      createdAt: ts,
      updatedAt: ts,
    })
  );
});


