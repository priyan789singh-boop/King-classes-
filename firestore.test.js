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
const OWNER_UID = "king_owner_uid";
const OWNER_EMAIL = "ps9854571@gmail.com";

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

const pastTime = () => new Date(Date.now() - 5000);

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("academy_settings").doc("main").get());
  await assertFails(
    unauthDb.collection("courses").where("visibility", "==", "PUBLIC").get()
  );
  await assertFails(
    unauthDb.collection("forum_posts").where("visibility", "==", "PUBLIC").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Anon",
    })
  );
});

test("User profile: owner create, partial update, cross-user isolation, and future timestamp rejection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastTime();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      dailyGoalMinutes: 60,
      reminderHour: 20,
      reminderMinute: 0,
      reminderEnabled: true,
      totalStudyMinutes: 0,
      currentStreakDays: 0,
      completedTestsCount: 0,
      unlockedBadges: [],
      premiumMember: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Partial update of allowed fields succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      dailyGoalMinutes: 90,
      totalStudyMinutes: 45,
      unlockedBadges: ["first_spark"],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field / shadow update
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject cross-user read or write
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hijack",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      dailyGoalMinutes: 120,
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Study sessions & Lecture notes: owner CRUD and isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastTime();

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("study_sessions")
      .doc("sess_1")
      .set({
        userId: ALICE_UID,
        courseId: "course_kotlin",
        courseTitle: "Kotlin & Compose",
        topic: "StateFlow Architecture",
        durationMinutes: 35,
        dateKey: "2026-12-07",
        sessionType: "FOCUS",
        createdAt: now,
        updatedAt: now,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("study_sessions")
      .get()
  );

  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("study_sessions")
      .get()
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("lecture_notes")
      .doc("note_1")
      .set({
        userId: ALICE_UID,
        courseId: "course_kotlin",
        courseTitle: "Kotlin & Compose",
        title: "Structured Concurrency",
        content: "Always scope coroutines to viewModelScope.",
        offlineSaved: true,
        bookmarked: true,
        createdAt: now,
        updatedAt: now,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("lecture_notes")
      .doc("note_1")
      .update({
        offlineSaved: false,
        updatedAt: new Date(Date.now() - 1000),
      })
  );
});

test("Enrollments, immutable payment transactions, and test attempts", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = pastTime();

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("enrollments")
      .doc("course_system_design")
      .set({
        userId: ALICE_UID,
        courseId: "course_system_design",
        courseTitle: "System Design Mastery",
        accessTier: "PAID",
        paymentMethod: "UPI",
        transactionRef: "TXN_99887766",
        amountPaidInr: 1499,
        progressPercent: 20,
        completedLessonIds: ["lesson_1"],
        offlineDownloaded: true,
        createdAt: now,
        updatedAt: now,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("payment_transactions")
      .doc("tx_1")
      .set({
        userId: ALICE_UID,
        courseId: "course_system_design",
        courseTitle: "System Design Mastery",
        amountInr: 1499,
        method: "UPI",
        maskedInstrument: "alice@okaxis",
        status: "SUCCESS",
        referenceCode: "TXN_99887766",
        createdAt: now,
        updatedAt: now,
      })
  );

  // Payment receipts are immutable
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("payment_transactions")
      .doc("tx_1")
      .update({ amountInr: 1, updatedAt: new Date(Date.now() - 1000) })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("test_attempts")
      .doc("attempt_1")
      .set({
        userId: ALICE_UID,
        courseId: "course_system_design",
        courseTitle: "System Design Mastery",
        testTitle: "Live Video Defense: Caching",
        scorePercent: 92,
        durationSeconds: 185,
        videoRecorded: true,
        localVideoPath: "/data/user/0/app/files/recordings/vid_1.mp4",
        createdAt: now,
        updatedAt: now,
      })
  );
});

test("Community forum: filtered list succeeds, unfiltered list fails, peer replies & upvotes work, cross-user edits fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastTime();

  await assertSucceeds(
    aliceDb.collection("forum_posts").doc("post_1").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      category: "MENTOR_QA",
      courseTag: "Kotlin & Compose",
      title: "How to optimize LazyColumn recomposition?",
      body: "Use stable keys and immutable state classes for smooth 60fps scrolling.",
      replyCount: 0,
      upvoteCount: 0,
      upvotedBy: [],
      resolved: false,
      visibility: "PUBLIC",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Unfiltered list query must fail
  await assertFails(bobDb.collection("forum_posts").get());

  // Filtered query matching rule succeeds
  await assertSucceeds(
    bobDb.collection("forum_posts").where("visibility", "==", "PUBLIC").get()
  );

  // Bob can post a reply and increment replyCount, and upvote
  await assertSucceeds(
    bobDb
      .collection("forum_posts")
      .doc("post_1")
      .collection("replies")
      .doc("rep_1")
      .set({
        postId: "post_1",
        authorId: BOB_UID,
        authorName: "Mentor Bob",
        mentorReply: true,
        body: "Also use contentType and remember derivedStateOf!",
        visibility: "PUBLIC",
        createdAt: now,
        updatedAt: now,
      })
  );

  await assertSucceeds(
    bobDb.collection("forum_posts").doc("post_1").update({
      replyCount: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    bobDb.collection("forum_posts").doc("post_1").update({
      upvoteCount: 1,
      upvotedBy: [BOB_UID],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob cannot edit Alice's title or delete Alice's post
  await assertFails(
    bobDb.collection("forum_posts").doc("post_1").update({
      title: "Hijacked Title",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(bobDb.collection("forum_posts").doc("post_1").delete());
});

test("Owner course & address editing: verified owner can edit courses & academy address, students & unverified email spoofing fail", async () => {
  const ownerDb = testEnv
    .authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true })
    .firestore();
  const spoofDb = testEnv
    .authenticatedContext("spoof_uid", { email: OWNER_EMAIL, email_verified: false })
    .firestore();
  const studentDb = testEnv
    .authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true })
    .firestore();
  const now = pastTime();

  // Verified owner updates academy_settings/main
  await assertSucceeds(
    ownerDb.collection("academy_settings").doc("main").set({
      instituteName: "King Classes",
      primaryAddress: "2nd Floor, Vidya Bhawan, Sector 18, Noida",
      city: "Noida, UP",
      landmark: "Near Metro Gate 2",
      timings: "Mon-Sat • 7:00 AM - 9:00 PM",
      supportPhone: "+91 98100 12345",
      supportEmail: OWNER_EMAIL,
      updatedBy: OWNER_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Spoofed unverified email cannot overwrite academy_settings
  await assertFails(
    spoofDb.collection("academy_settings").doc("main").update({
      primaryAddress: "Fake Address",
      updatedBy: "spoof_uid",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Student can read academy_settings/main, cannot write
  await assertSucceeds(studentDb.collection("academy_settings").doc("main").get());
  await assertFails(
    studentDb.collection("academy_settings").doc("main").update({
      primaryAddress: "Student Hack",
      updatedBy: ALICE_UID,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Verified owner creates/updates course config & address
  await assertSucceeds(
    ownerDb.collection("courses").doc("course_kotlin_compose").set({
      courseId: "course_kotlin_compose",
      title: "Kotlin & Jetpack Compose Mastery",
      mentorName: "Aarav Sharma",
      category: "Android",
      priceInr: 0,
      totalHours: 18,
      courseAddress: "Hall B, King Classes Center, Sector 18, Noida",
      scheduleLabel: "Mon-Fri • 7:00 PM",
      description: "Build production Android apps with StateFlow and Material 3.",
      liveTestTitle: "Live Oral + Quiz",
      liveVideoPrompt: "Record a 60-second explanation on StateFlow.",
      updatedBy: OWNER_UID,
      visibility: "PUBLIC",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Student can list public courses, cannot edit course address
  await assertSucceeds(
    studentDb.collection("courses").where("visibility", "==", "PUBLIC").get()
  );
  await assertFails(
    studentDb.collection("courses").doc("course_kotlin_compose").update({
      courseAddress: "Hijacked Center",
      updatedBy: ALICE_UID,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Teacher applications: applicant creates pending app, cannot self-approve, PII isolated, owner approves", async () => {
  const ownerDb = testEnv
    .authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true })
    .firestore();
  const aliceDb = testEnv
    .authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true })
    .firestore();
  const bobDb = testEnv
    .authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true })
    .firestore();
  const now = pastTime();

  // Cannot self-approve on create
  await assertFails(
    aliceDb.collection("teacher_applications").doc(ALICE_UID).set({
      userId: ALICE_UID,
      fullName: "Prof. Alice",
      email: "alice@example.com",
      phone: "+91 98765 43210",
      subjectExpertise: "Algorithms & DSA",
      qualification: "M.Tech CS",
      experienceYears: 5,
      preferredCenterAddress: "Sector 18 Noida / Live",
      teachingMode: "HYBRID",
      bio: "Experienced educator helping learners crack interviews.",
      status: "APPROVED",
      reviewerNote: "Self",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Creating PENDING application succeeds
  await assertSucceeds(
    aliceDb.collection("teacher_applications").doc(ALICE_UID).set({
      userId: ALICE_UID,
      fullName: "Prof. Alice",
      email: "alice@example.com",
      phone: "+91 98765 43210",
      subjectExpertise: "Algorithms & DSA",
      qualification: "M.Tech CS",
      experienceYears: 5,
      preferredCenterAddress: "Sector 18 Noida / Live",
      teachingMode: "HYBRID",
      bio: "Experienced educator helping learners crack interviews.",
      status: "PENDING",
      reviewerNote: "",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Applicant cannot self-approve via update
  await assertFails(
    aliceDb.collection("teacher_applications").doc(ALICE_UID).update({
      status: "APPROVED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob cannot read Alice's application (PII protection) or list all applications
  await assertFails(bobDb.collection("teacher_applications").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("teacher_applications").get());

  // Alice can list her own application via filtered query
  await assertSucceeds(
    aliceDb
      .collection("teacher_applications")
      .where("userId", "==", ALICE_UID)
      .get()
  );

  // Owner can list all applications and approve Alice
  await assertSucceeds(ownerDb.collection("teacher_applications").get());
  await assertSucceeds(
    ownerDb.collection("teacher_applications").doc(ALICE_UID).update({
      status: "APPROVED",
      reviewerNote: "Welcome to King Classes Faculty!",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});
