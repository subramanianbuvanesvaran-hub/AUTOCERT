const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_user_123";
const BOB_UID = "bob_user_456";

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

function pastDate(ms = 2000) {
  return new Date(Date.now() - ms);
}

test("Unauthenticated user cannot read or write any AutoCert collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).collection("automations").get()
  );
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).collection("templates").get()
  );
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).collection("certificates").get()
  );
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).collection("emailLogs").get()
  );
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Hacker",
      email: "hacker@example.com",
      emailProvider: "GMAIL_API",
      emailConnected: false,
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("UserProfile: owner create & partial update succeed; cross-user & ghost fields fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Dr. Alice",
      email: "alice@university.edu",
      senderName: "Dr. Alice",
      senderEmail: "alice@university.edu",
      emailProvider: "GMAIL_API",
      emailConnected: false,
      defaultCertFormat: "PDF",
      notifyCompletion: true,
      notifyFailures: true,
      notifySecurity: true,
      demoModeEnabled: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Partial update allowed keys
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      emailConnected: true,
      lastConnectedAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );

  // Ghost field rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastDate(500),
    })
  );

  // Immutable createdAt mutation rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: pastDate(100),
      updatedAt: pastDate(100),
    })
  );

  // Cross-user access rejected
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Bob",
      updatedAt: pastDate(100),
    })
  );
});

test("Automations & Participants: owner CRUD succeeds; cross-user, future timestamp & extra ID key fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(5000);
  const autoRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("automations")
    .doc("auto_1");

  await assertSucceeds(
    autoRef.set({
      userId: ALICE_UID,
      projectName: "Annual Convocation 2026",
      eventName: "Annual Convocation",
      organizationName: "National Institute of Tech",
      eventDate: "2026-12-18",
      status: "DRAFT",
      currentStep: 2,
      totalParticipants: 3,
      validParticipants: 3,
      certsGenerated: 0,
      emailsSent: 0,
      emailsFailed: 0,
      emailsPending: 3,
      mappings: [
        {
          id: "m1",
          placeholder: "{{PARTICIPANT_NAME}}",
          xPercent: 0.5,
          yPercent: 0.45,
          fontSizeSp: 28,
        },
      ],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Participant create
  const partRef = autoRef.collection("participants").doc("part_1");
  await assertSucceeds(
    partRef.set({
      userId: ALICE_UID,
      automationId: "auto_1",
      name: "Rahul Sharma",
      email: "rahul@example.com",
      certificateType: "Participation",
      validationStatus: "VALID",
      excluded: false,
      certStatus: "PENDING",
      emailStatus: "PENDING",
      idempotencyKey: "auto_1_part_1",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Partial update on participant
  await assertSucceeds(
    partRef.update({
      certStatus: "GENERATED",
      emailStatus: "SENT",
      certFileName: "Rahul_Sharma.pdf",
      updatedAt: pastDate(1000),
    })
  );

  // Reject @DocumentId 'id' leakage in create payload
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("automations")
      .doc("auto_2")
      .set({
        id: "auto_2",
        userId: ALICE_UID,
        projectName: "Bad Payload",
        status: "DRAFT",
        currentStep: 1,
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("automations")
      .doc("auto_3")
      .set({
        userId: ALICE_UID,
        projectName: "Future Payload",
        status: "DRAFT",
        currentStep: 1,
        createdAt: new Date(Date.now() + 120000),
        updatedAt: ts,
      })
  );

  // Cross-user list & get fail
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("automations").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("automations")
      .doc("auto_1")
      .collection("participants")
      .get()
  );
});

test("Templates, Certificates & EmailLogs: terminal SENT lock and ownership enforced", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(5000);

  // Template create & update
  const tplRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("templates")
    .doc("tpl_1");
  await assertSucceeds(
    tplRef.set({
      userId: ALICE_UID,
      name: "Emerald Participation",
      category: "Participation",
      sourceType: "BUILTIN",
      builtInKey: "participation",
      orientation: "LANDSCAPE",
      widthPx: 1684,
      heightPx: 1190,
      defaultMappings: [],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Generated certificate create (immutable after create)
  const certRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("certificates")
    .doc("cert_1");
  await assertSucceeds(
    certRef.set({
      userId: ALICE_UID,
      automationId: "auto_1",
      projectName: "Annual Convocation 2026",
      eventName: "Annual Convocation",
      participantId: "part_1",
      participantName: "Rahul Sharma",
      participantEmail: "rahul@example.com",
      certificateType: "Participation",
      fileName: "Rahul_Sharma.pdf",
      localPdfPath: "/data/user/0/app/files/certificates/auto_1/Rahul_Sharma.pdf",
      createdAt: ts,
    })
  );
  await assertFails(certRef.update({ fileName: "Tampered.pdf" }));

  // Email log create FAILED -> retry allowed; SENT -> terminal lock
  const logFailedRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("emailLogs")
    .doc("log_failed");
  await assertSucceeds(
    logFailedRef.set({
      userId: ALICE_UID,
      automationId: "auto_1",
      certificateId: "cert_1",
      participantId: "part_1",
      participantName: "Rahul Sharma",
      recipientEmail: "rahul@example.com",
      subject: "Your Participation Certificate",
      attachmentName: "Rahul_Sharma.pdf",
      status: "FAILED",
      provider: "GMAIL_API",
      errorDetails: "HTTP 429 Rate limit exceeded",
      idempotencyKey: "auto_1_part_1_attempt_1",
      createdAt: ts,
    })
  );

  await assertSucceeds(
    logFailedRef.update({
      status: "SENT",
      errorDetails: "",
      sentAt: pastDate(500),
    })
  );

  // Now that status is SENT, terminal lock rejects any further modification or deletion
  await assertFails(
    logFailedRef.update({
      status: "FAILED",
      errorDetails: "Tamper attempt",
    })
  );
  await assertFails(logFailedRef.delete());

  // Cross-user emailLogs list fails
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("emailLogs").get()
  );
});
