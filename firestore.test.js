const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_student_1";
const BOB_UID = "bob_student_2";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msOffset = 2000) {
  return new Date(Date.now() - msOffset);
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

test("SEC-04 & SEC-05: Unauthenticated access and unknown paths are denied", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("homework").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("homework").doc("hw_1").set({
      ownerUid: ALICE_UID,
      subjectId: "maths_9",
      title: "Unauth HW",
      description: "",
      dueDate: "2026-12-15",
      done: false,
      reminderEnabled: true,
      revision: 1,
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("unknown_root").get());
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("unknownSub").doc("x").set({
      ownerUid: ALICE_UID,
    })
  );
});

test("SEC-01 & SEC-02: Cross-user read and write isolation across subcollections", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.collection("users").doc(BOB_UID).collection("homework").doc("bob_hw").set({
      ownerUid: BOB_UID,
      subjectId: "maths_10",
      title: "Bob Algebra",
      description: "Exercise",
      dueDate: "2026-12-14",
      done: false,
      reminderEnabled: true,
      revision: 1,
      createdAt: pastDate(5000),
      updatedAt: pastDate(5000),
    });
    await db.collection("users").doc(BOB_UID).collection("notes").doc("bob_note").set({
      ownerUid: BOB_UID,
      subjectId: "science_10",
      title: "Bob Note",
      bodyText: "Private note",
      createdAt: pastDate(5000),
      updatedAt: pastDate(5000),
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("homework").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("homework").doc("bob_hw").get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("homework").doc("bob_hw").update({ done: true })
  );
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("notes").doc("bob_note").delete());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("profile").doc("main").set({
      ownerUid: BOB_UID,
      schemaVersion: 1,
      classLevel: 10,
      selectedSubjectIds: ["maths_10"],
      themeMode: "system",
      reminderEveningTime: "19:00",
      reminderMorningTime: "07:00",
      tourCompleted: false,
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("Profile: owner create, partial update, immutable createdAt/ownerUid, reject ghost fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const profileRef = aliceDb.collection("users").doc(ALICE_UID).collection("profile").doc("main");
  const created = pastDate(10000);

  await assertSucceeds(
    profileRef.set({
      ownerUid: ALICE_UID,
      schemaVersion: 1,
      classLevel: 9,
      selectedSubjectIds: ["maths_9", "science_9"],
      themeMode: "system",
      reminderEveningTime: "19:00",
      reminderMorningTime: "07:00",
      tourCompleted: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update succeeds
  await assertSucceeds(
    profileRef.update({
      classLevel: 10,
      themeMode: "dark",
      tourCompleted: true,
      updatedAt: pastDate(),
    })
  );

  // SEC-03: Cannot change ownerUid or createdAt or inject ghost field
  await assertFails(
    profileRef.update({
      ownerUid: BOB_UID,
      updatedAt: pastDate(),
    })
  );
  await assertFails(
    profileRef.update({
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
  await assertFails(
    profileRef.update({
      isAdmin: true,
      updatedAt: pastDate(),
    })
  );
  // Reject non-'main' profile doc ID
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("profile").doc("other").set({
      ownerUid: ALICE_UID,
      schemaVersion: 1,
      classLevel: 9,
      selectedSubjectIds: ["maths_9"],
      themeMode: "system",
      reminderEveningTime: "19:00",
      reminderMorningTime: "07:00",
      tourCompleted: false,
      createdAt: created,
      updatedAt: created,
    })
  );
});

test("Homework: valid CRUD, reject @DocumentId id field, future timestamp, and invalid dueDate", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const hwCol = aliceDb.collection("users").doc(ALICE_UID).collection("homework");
  const created = pastDate(10000);

  await assertSucceeds(
    hwCol.doc("hw_uuid_1").set({
      ownerUid: ALICE_UID,
      subjectId: "maths_9",
      title: "Solve Polynomials Sheet",
      description: "Questions 1 to 5",
      dueDate: "2026-12-15",
      done: false,
      reminderEnabled: true,
      revision: 1,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    hwCol.doc("hw_uuid_1").update({
      done: true,
      revision: 2,
      updatedAt: pastDate(),
    })
  );

  // Reject @DocumentId 'id' inside payload
  await assertFails(
    hwCol.doc("hw_uuid_2").set({
      id: "hw_uuid_2",
      ownerUid: ALICE_UID,
      subjectId: "maths_9",
      title: "Bad payload",
      description: "",
      dueDate: "2026-12-15",
      done: false,
      reminderEnabled: true,
      revision: 1,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject future timestamp
  await assertFails(
    hwCol.doc("hw_uuid_3").set({
      ownerUid: ALICE_UID,
      subjectId: "maths_9",
      title: "Future TS",
      description: "",
      dueDate: "2026-12-15",
      done: false,
      reminderEnabled: true,
      revision: 1,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: created,
    })
  );

  // Reject bad dueDate format
  await assertFails(
    hwCol.doc("hw_uuid_4").set({
      ownerUid: ALICE_UID,
      subjectId: "maths_9",
      title: "Bad date",
      description: "",
      dueDate: "15-12-2026",
      done: false,
      reminderEnabled: true,
      revision: 1,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(hwCol.doc("hw_uuid_1").delete());
});

test("PracticeSession, Exam, MockAttempt, Notes, ChapterProgress, Timetable, CustomQuestion, Badges", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const root = aliceDb.collection("users").doc(ALICE_UID);
  const ts = pastDate(5000);

  await assertSucceeds(
    root.collection("subjects").doc("maths_9").set({
      ownerUid: ALICE_UID,
      subjectId: "maths_9",
      displayName: "Mathematics",
      custom: false,
      colorKey: "cobalt",
      sortOrder: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    root.collection("timetableEntries").doc("tt_1").set({
      ownerUid: ALICE_UID,
      dayOfWeek: 1,
      periodIndex: 1,
      startTime: "08:30",
      endTime: "09:15",
      subjectId: "maths_9",
      roomOrLabel: "Room 204",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    root.collection("customQuestions").doc("cq_1").set({
      ownerUid: ALICE_UID,
      subjectId: "maths_9",
      chapterId: "m9_ch1",
      questionType: "SHORT",
      prompt: "What is the square root of 144?",
      acceptedAnswers: ["12"],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    root.collection("practiceSessions").doc("ps_1").set({
      ownerUid: ALICE_UID,
      subjectId: "maths_9",
      localPracticeDate: "2026-12-12",
      questionIds: ["q1", "q2"],
      answers: [{ questionId: "q1", isCorrect: true }],
      correctCount: 1,
      questionCount: 2,
      sourceVersion: 1,
      completedAt: ts,
      createdAt: ts,
    })
  );
  // Practice sessions are immutable
  await assertFails(root.collection("practiceSessions").doc("ps_1").update({ correctCount: 2 }));

  await assertSucceeds(
    root.collection("exams").doc("ex_1").set({
      ownerUid: ALICE_UID,
      title: "Unit Test 1",
      subjectId: "maths_9",
      examDate: "2026-12-20",
      chapterIds: ["m9_ch1", "m9_ch2"],
      createdAt: ts,
      updatedAt: ts,
    })
  );
  // EXAM-01: score > maxScore rejected
  await assertFails(
    root.collection("exams").doc("ex_1").update({
      score: 55,
      maxScore: 50,
      resultEnteredAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
  await assertSucceeds(
    root.collection("exams").doc("ex_1").update({
      score: 45,
      maxScore: 50,
      resultEnteredAt: pastDate(),
      updatedAt: pastDate(),
    })
  );

  await assertSucceeds(
    root.collection("mockAttempts").doc("mk_1").set({
      ownerUid: ALICE_UID,
      subjectId: "maths_9",
      questionIds: ["q1", "q2", "q3"],
      answers: [{ questionId: "q1", selectedOptionId: "a", correct: true }],
      score: 1,
      maxScore: 3,
      durationSeconds: 300,
      questionBankVersion: 1,
      startedAt: pastDate(10000),
      completedAt: ts,
    })
  );

  await assertSucceeds(
    root.collection("notes").doc("nt_1").set({
      ownerUid: ALICE_UID,
      subjectId: "maths_9",
      chapterId: "m9_ch1",
      title: "Rational Numbers Summary",
      bodyText: "Every integer is a rational number.",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    root.collection("chapterProgress").doc("maths_9_m9_ch1").set({
      ownerUid: ALICE_UID,
      subjectId: "maths_9",
      chapterId: "m9_ch1",
      status: "completed",
      lastStudiedAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    root.collection("badges").doc("first_practice").set({
      ownerUid: ALICE_UID,
      badgeId: "first_practice",
      earnedAt: ts,
      sourceSessionId: "ps_1",
    })
  );
});
