const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_jlsn_1";
const BOB_UID = "bob_jlsn_2";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastTime(msAgo = 1000) {
  return new Date(Date.now() - msAgo);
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

test("Unauthenticated users cannot read or write JLSN collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("posts").where("team", "==", "JLSN").get());
  await assertFails(unauth.collection("stories").where("team", "==", "JLSN").get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("events").where("team", "==", "JLSN").get());
});

test("Athlete profile creation, update, and private info isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastTime(5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      team: "JLSN",
      userId: ALICE_UID,
      displayName: "Amine Benali",
      handle: "amine_sprint",
      bio: "100m & 4x100m relay",
      specialty: "SPRINT",
      avatarPreset: "flame",
      postsCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Private doc allowed for owner, denied for Bob
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("private").doc("info").set({
      userId: ALICE_UID,
      email: "amine@jlsn.example",
      language: "AR",
      updatedAt: pastTime(2000),
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("private").doc("info").get()
  );

  // Bob cannot modify Alice's profile
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hijacked",
      updatedAt: pastTime(1000),
    })
  );

  // Alice can increment postsCount by 1 and update bio
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      bio: "Captain - 100m PB 10.62s",
      best100m: "10.62s",
      updatedAt: pastTime(1000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      postsCount: 1,
      updatedAt: pastTime(500),
    })
  );

  // Reject ghost field shadow update
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastTime(400),
    })
  );

  // Filtered query succeeds, unfiltered fails
  await assertSucceeds(aliceDb.collection("users").where("team", "==", "JLSN").get());
  await assertFails(aliceDb.collection("users").get());
});

test("Posts CRUD, like/comment counters, author-only delete, and query alignment", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastTime(10000);

  // Alice creates valid post (no `id` field)
  await assertSucceeds(
    aliceDb.collection("posts").doc("post_01").set({
      team: "JLSN",
      authorUid: ALICE_UID,
      authorName: "Amine Benali",
      authorHandle: "amine_sprint",
      authorAvatarPreset: "flame",
      authorSpecialty: "SPRINT",
      caption: "Morning block starts with Team JLSN!",
      discipline: "SPRINT",
      location: "Stade Municipal",
      statLabel: "100m • 10.84s",
      mediaPreset: "sprint",
      likesCount: 0,
      commentsCount: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject spoofed authorUid
  await assertFails(
    bobDb.collection("posts").doc("post_02").set({
      team: "JLSN",
      authorUid: ALICE_UID,
      authorName: "Fake",
      authorHandle: "fake",
      authorAvatarPreset: "gold",
      authorSpecialty: "SPRINT",
      caption: "Spoof",
      discipline: "SPRINT",
      location: "Track",
      mediaPreset: "sprint",
      likesCount: 0,
      commentsCount: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Filtered query succeeds; unfiltered query fails
  await assertSucceeds(bobDb.collection("posts").where("team", "==", "JLSN").get());
  await assertFails(bobDb.collection("posts").get());

  // Bob can increment likesCount by 1, cannot jump by +50 or edit caption
  await assertSucceeds(
    bobDb.collection("posts").doc("post_01").update({
      likesCount: 1,
      updatedAt: pastTime(2000),
    })
  );
  await assertFails(
    bobDb.collection("posts").doc("post_01").update({
      likesCount: 50,
      updatedAt: pastTime(1500),
    })
  );
  await assertFails(
    bobDb.collection("posts").doc("post_01").update({
      caption: "Edited by stranger",
      updatedAt: pastTime(1500),
    })
  );

  // Bob cannot delete Alice's post
  await assertFails(bobDb.collection("posts").doc("post_01").delete());

  // Bob adds comment on existing post and bumps commentsCount by 1
  await assertSucceeds(
    bobDb.collection("posts").doc("post_01").collection("comments").doc("c_01").set({
      team: "JLSN",
      postId: "post_01",
      authorUid: BOB_UID,
      authorName: "Sara Mansour",
      authorHandle: "sara_hurdles",
      text: "Great drive phase!",
      createdAt: pastTime(1000),
    })
  );
  await assertSucceeds(
    bobDb.collection("posts").doc("post_01").update({
      commentsCount: 1,
      updatedAt: pastTime(800),
    })
  );
  await assertSucceeds(
    aliceDb.collection("posts").doc("post_01").collection("comments").where("team", "==", "JLSN").get()
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("posts").doc("post_future").set({
      team: "JLSN",
      authorUid: ALICE_UID,
      authorName: "Amine Benali",
      authorHandle: "amine_sprint",
      authorAvatarPreset: "flame",
      authorSpecialty: "SPRINT",
      caption: "Future",
      discipline: "SPRINT",
      location: "Track",
      mediaPreset: "sprint",
      likesCount: 0,
      commentsCount: 0,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Author can delete own post
  await assertSucceeds(aliceDb.collection("posts").doc("post_01").delete());
});

test("Stories, events, and owner-scoped likes/saved/following rules", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastTime(5000);

  await assertSucceeds(
    aliceDb.collection("stories").doc("st_01").set({
      team: "JLSN",
      authorUid: ALICE_UID,
      authorName: "Amine",
      authorAvatarPreset: "flame",
      caption: "Relay handoff drill!",
      discipline: "RELAY",
      mediaPreset: "relay",
      likesCount: 0,
      createdAt: created,
    })
  );
  await assertSucceeds(bobDb.collection("stories").where("team", "==", "JLSN").get());
  await assertSucceeds(bobDb.collection("stories").doc("st_01").update({ likesCount: 1 }));
  await assertFails(bobDb.collection("stories").doc("st_01").delete());

  // Owner-scoped saved & following
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("saved").doc("post_01").set({
      userId: ALICE_UID,
      postId: "post_01",
      createdAt: created,
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("saved").doc("post_01").get()
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("following").doc(BOB_UID).set({
      followerUid: ALICE_UID,
      targetUid: BOB_UID,
      createdAt: created,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("following").doc(ALICE_UID).set({
      followerUid: ALICE_UID,
      targetUid: ALICE_UID,
      createdAt: created,
    })
  );

  // Events
  await assertSucceeds(
    aliceDb.collection("events").doc("ev_01").set({
      team: "JLSN",
      creatorUid: ALICE_UID,
      creatorName: "Amine",
      title: "Evening Speed Session",
      discipline: "SPRINT",
      location: "JLSN Main Track",
      dateLabel: "Sat 17:30",
      notes: "Bring spikes and hydration.",
      createdAt: created,
    })
  );
  await assertSucceeds(bobDb.collection("events").where("team", "==", "JLSN").get());
  await assertFails(bobDb.collection("events").doc("ev_01").delete());
});

test("Starter highlights batch write increments postsCount by 3 and enforces upper bound", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = pastTime(5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      team: "JLSN",
      userId: ALICE_UID,
      displayName: "Amine Benali",
      handle: "amine_sprint",
      bio: "Team JLSN Athletics",
      specialty: "SPRINT",
      avatarPreset: "flame",
      postsCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  const batch = aliceDb.batch();
  for (let i = 1; i <= 3; i++) {
    batch.set(aliceDb.collection("posts").doc(`starter_post_${i}`), {
      team: "JLSN",
      authorUid: ALICE_UID,
      authorName: "Amine Benali",
      authorHandle: "amine_sprint",
      authorAvatarPreset: "flame",
      authorSpecialty: "SPRINT",
      caption: `Starter highlight ${i}`,
      discipline: i === 1 ? "SPRINT" : i === 2 ? "HURDLES" : "RELAY",
      location: "JLSN Main Stadium",
      statLabel: "100m • 10.84s",
      mediaPreset: i === 1 ? "sprint" : i === 2 ? "hurdles" : "relay",
      likesCount: 0,
      commentsCount: 0,
      createdAt: now,
      updatedAt: now,
    });
  }
  batch.set(aliceDb.collection("stories").doc("starter_story_1"), {
    team: "JLSN",
    authorUid: ALICE_UID,
    authorName: "Amine Benali",
    authorAvatarPreset: "flame",
    caption: "Dusk lights over the JLSN track",
    discipline: "TRAINING",
    mediaPreset: "stadium",
    likesCount: 0,
    createdAt: now,
  });
  batch.set(aliceDb.collection("events").doc("starter_event_1"), {
    team: "JLSN",
    creatorUid: ALICE_UID,
    creatorName: "Amine Benali",
    title: "Team Speed Session",
    discipline: "RELAY",
    location: "JLSN Main Track",
    dateLabel: "Sat 17:30",
    notes: "Bring spikes.",
    createdAt: now,
  });
  batch.update(aliceDb.collection("users").doc(ALICE_UID), {
    postsCount: 3,
    updatedAt: pastTime(1000),
  });

  await assertSucceeds(batch.commit());

  // Excessive jump (+50) must still fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      postsCount: 53,
      updatedAt: pastTime(500),
    })
  );
});

test("Coach one-time verification blocks spoofed emails and grants coach-only privileges", async () => {
  const coachUid = "head_coach_1";
  const spoofDb = testEnv
    .authenticatedContext("spoof_user", {
      email: "daiaareziouk86@gmail.com",
      email_verified: false,
    })
    .firestore();
  const coachDb = testEnv
    .authenticatedContext(coachUid, {
      email: "daiaareziouk86@gmail.com",
      email_verified: true,
    })
    .firestore();
  const athleteDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastTime(5000);

  // Unverified spoofed email MUST be denied
  await assertFails(
    spoofDb.collection("coaches").doc("spoof_user").set({
      team: "JLSN",
      userId: "spoof_user",
      coachTitle: "Fake Coach",
      licenseId: "000",
      certifiedAt: now,
    })
  );

  // Verified coach email can complete one-time verification with private portrait + national ID
  await assertSucceeds(
    coachDb.collection("coaches").doc(coachUid).set({
      team: "JLSN",
      userId: coachUid,
      coachTitle: "Head Sprint Coach",
      licenseId: "JLSN-C01",
      certifiedAt: now,
    })
  );
  await assertSucceeds(
    coachDb.collection("coaches").doc(coachUid).collection("private").doc("verification").set({
      userId: coachUid,
      coachPhotoBase64: "COACH_SELFIE_BASE64_DATA",
      nationalIdPhotoBase64: "NATIONAL_ID_CARD_BASE64_DATA",
      submittedAt: now,
    })
  );

  // Coach can read own private verification docs; athletes MUST be denied
  await assertSucceeds(
    coachDb.collection("coaches").doc(coachUid).collection("private").doc("verification").get()
  );
  await assertFails(
    athleteDb.collection("coaches").doc(coachUid).collection("private").doc("verification").get()
  );
  await assertFails(
    spoofDb.collection("coaches").doc("spoof_user").collection("private").doc("verification").set({
      userId: "spoof_user",
      coachPhotoBase64: "FAKE_SELFIE_BASE64_DATA",
      nationalIdPhotoBase64: "FAKE_NATIONAL_ID_BASE64_DATA",
      submittedAt: now,
    })
  );
  // Coach cannot overwrite or delete the one-time private verification record
  await assertFails(
    coachDb.collection("coaches").doc(coachUid).collection("private").doc("verification").delete()
  );

  // Coach can create announcements and training plans; regular athlete cannot
  await assertSucceeds(
    coachDb.collection("announcements").doc("ann_1").set({
      team: "JLSN",
      authorUid: coachUid,
      authorName: "Coach",
      title: "Race Call",
      body: "Warmup begins at 08:00 sharp.",
      priority: "URGENT",
      createdAt: now,
    })
  );
  await assertFails(
    athleteDb.collection("announcements").doc("ann_2").set({
      team: "JLSN",
      authorUid: BOB_UID,
      authorName: "Bob",
      title: "Fake Call",
      body: "Unauthorized announcement",
      priority: "NORMAL",
      createdAt: now,
    })
  );

  await assertSucceeds(
    coachDb.collection("training_plans").doc("plan_1").set({
      team: "JLSN",
      coachUid: coachUid,
      coachName: "Coach",
      title: "Speed Endurance",
      discipline: "SPRINT",
      targetLabel: "All Sprinters",
      workoutDetails: "4x150m @ 92%, 6min rest",
      createdAt: now,
    })
  );
  await assertFails(
    athleteDb.collection("training_plans").doc("plan_2").set({
      team: "JLSN",
      coachUid: BOB_UID,
      coachName: "Bob",
      title: "Bad Plan",
      discipline: "SPRINT",
      targetLabel: "All",
      workoutDetails: "None",
      createdAt: now,
    })
  );

  // Coach can update athlete Personal Bests; regular athlete cannot update another athlete's PB
  await assertSucceeds(
    athleteDb.collection("users").doc(BOB_UID).set({
      team: "JLSN",
      userId: BOB_UID,
      displayName: "Bob Runner",
      handle: "bob_run",
      bio: "Sprinter",
      specialty: "SPRINT",
      avatarPreset: "gold",
      postsCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    coachDb.collection("users").doc(BOB_UID).update({
      best100m: "10.75s",
      updatedAt: pastTime(500),
    })
  );
  await assertFails(
    testEnv.authenticatedContext(ALICE_UID).firestore().collection("users").doc(BOB_UID).update({
      best100m: "9.50s",
      updatedAt: pastTime(400),
    })
  );
});

test("Direct messages are strictly isolated to conversation participants", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext("charlie_999").firestore();
  const convId = `${ALICE_UID}_${BOB_UID}`;
  const participants = [ALICE_UID, BOB_UID];
  const now = pastTime(5000);

  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).set({
      team: "JLSN",
      participantUids: participants,
      participantNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      lastMessage: "Ready for relay practice?",
      lastSenderUid: ALICE_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).collection("messages").doc("m1").set({
      conversationId: convId,
      participantUids: participants,
      senderUid: ALICE_UID,
      senderName: "Alice",
      text: "Ready for relay practice?",
      createdAt: now,
    })
  );

  // Bob (participant) can read conversation & reply
  await assertSucceeds(
    bobDb.collection("conversations").where("participantUids", "array-contains", BOB_UID).get()
  );
  await assertSucceeds(
    bobDb
      .collection("conversations")
      .doc(convId)
      .collection("messages")
      .where("participantUids", "array-contains", BOB_UID)
      .get()
  );
  await assertSucceeds(
    bobDb.collection("conversations").doc(convId).collection("messages").doc("m2").set({
      conversationId: convId,
      participantUids: participants,
      senderUid: BOB_UID,
      senderName: "Bob",
      text: "Yes, see you on lane 4!",
      createdAt: pastTime(1000),
    })
  );

  // Charlie (non-participant) MUST be denied direct reads, unfiltered list, and write
  await assertFails(charlieDb.collection("conversations").doc(convId).get());
  await assertFails(charlieDb.collection("conversations").doc(convId).collection("messages").doc("m1").get());
  await assertFails(charlieDb.collection("conversations").doc(convId).collection("messages").get());
  await assertFails(
    charlieDb.collection("conversations").doc(convId).collection("messages").doc("m3").set({
      conversationId: convId,
      participantUids: participants,
      senderUid: "charlie_999",
      senderName: "Charlie",
      text: "Snooping",
      createdAt: pastTime(500),
    })
  );
});

test("Athlete gender and simple identity confirmation validation rules", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastTime(5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      team: "JLSN",
      userId: ALICE_UID,
      displayName: "Salma JLSN",
      handle: "salma_run",
      bio: "400m sprinter",
      specialty: "SPRINT",
      avatarPreset: "flame",
      postsCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Confirming identity without selecting MALE/FEMALE MUST fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      identityConfirmed: true,
      identityConfirmedAt: pastTime(1000),
      updatedAt: pastTime(1000),
    })
  );

  // Invalid gender value MUST fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      gender: "OTHER",
      identityConfirmed: true,
      identityConfirmedAt: pastTime(1000),
      updatedAt: pastTime(1000),
    })
  );

  // Valid owner confirmation with FEMALE succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      gender: "FEMALE",
      identityConfirmed: true,
      identityConfirmedAt: pastTime(1000),
      updatedAt: pastTime(1000),
    })
  );

  // Switching gender to MALE by owner succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      gender: "MALE",
      updatedAt: pastTime(500),
    })
  );

  // Another user (Bob) cannot alter Alice's gender or confirmation
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      gender: "FEMALE",
      identityConfirmed: false,
      updatedAt: pastTime(400),
    })
  );
});

test("Saved folders, pinned announcements, team chat, and join request inbox rules", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const coachUid = "head_coach_2";
  const coachDb = testEnv
    .authenticatedContext(coachUid, {
      email: "daiaareziouk86@gmail.com",
      email_verified: true,
    })
    .firestore();
  const now = pastTime(5000);

  // Saved folders are owner-only
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("saved_folders").doc("f_sprint").set({
      userId: ALICE_UID,
      name: "Sprint Drills",
      createdAt: now,
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("saved_folders").doc("f_sprint").get()
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("saved").doc("p1").set({
      userId: ALICE_UID,
      postId: "p1",
      folderId: "f_sprint",
      createdAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("saved").doc("p1").update({
      folderId: "",
    })
  );

  // Coach can create & pin/unpin announcement; regular athlete cannot pin
  await assertSucceeds(
    coachDb.collection("announcements").doc("ann_pin").set({
      team: "JLSN",
      authorUid: coachUid,
      authorName: "Head Coach",
      title: "Track Rules",
      body: "Arrive 15 minutes early.",
      priority: "NORMAL",
      pinned: true,
      createdAt: now,
    })
  );
  await assertSucceeds(
    coachDb.collection("announcements").doc("ann_pin").update({ pinned: false })
  );
  await assertFails(
    aliceDb.collection("announcements").doc("ann_pin").update({ pinned: true })
  );

  // Team quick chat: members can read/post own, coach/author can delete
  await assertSucceeds(
    aliceDb.collection("team_chat").doc("tc_1").set({
      team: "JLSN",
      senderUid: ALICE_UID,
      senderName: "Alice",
      senderAvatarPreset: "flame",
      text: "Who is coming to evening track?",
      createdAt: now,
    })
  );
  await assertSucceeds(bobDb.collection("team_chat").where("team", "==", "JLSN").get());
  await assertFails(bobDb.collection("team_chat").doc("tc_1").delete());
  await assertSucceeds(coachDb.collection("team_chat").doc("tc_1").delete());

  // Join requests: athlete creates PENDING, cannot list others or self-approve; coach reviews
  await assertSucceeds(
    aliceDb.collection("join_requests").doc(ALICE_UID).set({
      team: "JLSN",
      userId: ALICE_UID,
      displayName: "Alice",
      specialty: "SPRINT",
      note: "100m sprinter ready to join",
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("join_requests").where("team", "==", "JLSN").get()
  );
  await assertFails(
    aliceDb.collection("join_requests").doc(ALICE_UID).update({
      status: "APPROVED",
      reviewedByUid: ALICE_UID,
      updatedAt: pastTime(1000),
    })
  );
  await assertSucceeds(
    coachDb.collection("join_requests").where("team", "==", "JLSN").get()
  );
  await assertSucceeds(
    coachDb.collection("join_requests").doc(ALICE_UID).update({
      status: "APPROVED",
      reviewedByUid: coachUid,
      updatedAt: pastTime(500),
    })
  );
});

test("Admin roles, verification center, moderation queue, account status, audit logs, and read receipts", async () => {
  const adminUid = "admin_jlsn_root";
  const modUid = "mod_jlsn_user";
  const adminDb = testEnv
    .authenticatedContext(adminUid, {
      email: "daiaareziouk86@gmail.com",
      email_verified: true,
    })
    .firestore();
  const modDb = testEnv.authenticatedContext(modUid).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = pastTime(5000);

  // Seed athlete profiles & a post
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      team: "JLSN",
      userId: ALICE_UID,
      displayName: "Amine Benali",
      handle: "amine_sprint",
      bio: "100m runner",
      specialty: "SPRINT",
      avatarPreset: "flame",
      postsCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("posts").doc("post_mod").set({
      team: "JLSN",
      authorUid: ALICE_UID,
      authorName: "Amine Benali",
      authorHandle: "amine_sprint",
      authorAvatarPreset: "flame",
      authorSpecialty: "SPRINT",
      caption: "Sample post to report",
      discipline: "SPRINT",
      location: "Track",
      mediaPreset: "sprint",
      likesCount: 0,
      commentsCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Non-admin cannot assign roles
  await assertFails(
    aliceDb.collection("roles").doc(modUid).set({
      team: "JLSN",
      userId: modUid,
      role: "MODERATOR",
      assignedByUid: ALICE_UID,
      updatedAt: now,
    })
  );
  // Admin assigns MODERATOR role
  await assertSucceeds(
    adminDb.collection("roles").doc(modUid).set({
      team: "JLSN",
      userId: modUid,
      role: "MODERATOR",
      assignedByUid: adminUid,
      updatedAt: now,
    })
  );
  await assertSucceeds(aliceDb.collection("roles").where("team", "==", "JLSN").get());

  // Verification requests: athlete creates PENDING, cannot self-approve; admin approves & updates verifiedBadge
  await assertSucceeds(
    aliceDb.collection("verification_requests").doc(ALICE_UID).set({
      team: "JLSN",
      userId: ALICE_UID,
      displayName: "Amine Benali",
      requestedRole: "COACH",
      licenseId: "JLSN-C99",
      note: "Assistant sprints coach",
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("verification_requests").doc(ALICE_UID).update({
      status: "APPROVED",
      reviewedByUid: ALICE_UID,
      updatedAt: pastTime(1000),
    })
  );
  await assertSucceeds(
    adminDb.collection("verification_requests").doc(ALICE_UID).update({
      status: "REJECTED",
      reviewReason: "Missing license expiry",
      reviewedByUid: adminUid,
      updatedAt: pastTime(900),
    })
  );
  await assertSucceeds(
    adminDb.collection("users").doc(ALICE_UID).update({
      verifiedBadge: true,
      accountStatus: "SUSPENDED",
      updatedAt: pastTime(800),
    })
  );
  // Regular user cannot self-update accountStatus or verifiedBadge
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      accountStatus: "ACTIVE",
      updatedAt: pastTime(700),
    })
  );

  // Moderation reports: member creates OPEN, cannot list; moderator lists, hides post, increments warning
  await assertSucceeds(
    aliceDb.collection("reports").doc("rep_1").set({
      team: "JLSN",
      targetType: "POST",
      targetId: "post_mod",
      targetAuthorUid: ALICE_UID,
      targetAuthorName: "Amine Benali",
      targetPreview: "Sample post to report",
      reporterUid: ALICE_UID,
      reporterName: "Amine Benali",
      reason: "Inappropriate language",
      status: "OPEN",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(aliceDb.collection("reports").where("team", "==", "JLSN").get());
  await assertSucceeds(modDb.collection("reports").where("team", "==", "JLSN").get());
  await assertSucceeds(
    modDb.collection("posts").doc("post_mod").update({
      hidden: true,
      updatedAt: pastTime(600),
    })
  );
  await assertSucceeds(
    modDb.collection("users").doc(ALICE_UID).update({
      warningsCount: 1,
      updatedAt: pastTime(600),
    })
  );
  await assertSucceeds(
    modDb.collection("reports").doc("rep_1").update({
      status: "HIDDEN",
      moderatorNote: "Hidden pending review",
      handledByUid: modUid,
      updatedAt: pastTime(500),
    })
  );

  // Audit logs: moderator creates immutable log, cannot update/delete; regular athlete denied
  await assertFails(aliceDb.collection("audit_logs").where("team", "==", "JLSN").get());
  await assertSucceeds(
    modDb.collection("audit_logs").doc("log_1").set({
      team: "JLSN",
      actorUid: modUid,
      actorName: "Moderator",
      actorRole: "MODERATOR",
      actionType: "CONTENT_HIDDEN",
      targetLabel: "Post post_mod",
      details: "Hidden after report rep_1",
      createdAt: now,
    })
  );
  await assertSucceeds(adminDb.collection("audit_logs").where("team", "==", "JLSN").get());
  await assertFails(
    adminDb.collection("audit_logs").doc("log_1").update({ targetLabel: "Tampered" })
  );
  await assertFails(adminDb.collection("audit_logs").doc("log_1").delete());

  // Official announcement read receipts
  await assertSucceeds(
    adminDb.collection("announcements").doc("ann_official").set({
      team: "JLSN",
      authorUid: adminUid,
      authorName: "Head Admin",
      title: "Championship Rules",
      body: "Read before Saturday race.",
      priority: "URGENT",
      pinned: true,
      isOfficial: true,
      readCount: 0,
      createdAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("announcements").doc("ann_official").collection("reads").doc(ALICE_UID).set({
      userId: ALICE_UID,
      readAt: pastTime(400),
    })
  );
  await assertSucceeds(
    aliceDb.collection("announcements").doc("ann_official").update({
      readCount: 1,
    })
  );
  await assertFails(
    aliceDb.collection("announcements").doc("ann_official").collection("reads").doc(BOB_UID).set({
      userId: BOB_UID,
      readAt: pastTime(300),
    })
  );
});

test("Team operations: equipment, schedules, coach-only attendance, notes, and emergency contacts", async () => {
  const coachUid = "coach_ops_1";
  const coachDb = testEnv.authenticatedContext(coachUid, {
    email: "daiaareziouk86@gmail.com",
    email_verified: true,
  }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = pastTime(5000);

  await assertSucceeds(
    coachDb.collection("coaches").doc(coachUid).set({
      team: "JLSN",
      userId: coachUid,
      coachTitle: "Head Coach",
      licenseId: "JLSN-OPS-1",
      certifiedAt: now,
    })
  );

  // 1. Equipment: create + update by member
  await assertSucceeds(
    aliceDb.collection("equipment").doc("eq_1").set({
      team: "JLSN",
      name: "Starting Blocks",
      quantity: 6,
      status: "READY",
      updatedByUid: ALICE_UID,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("equipment").doc("eq_1").update({
      quantity: 5,
      status: "MAINTENANCE",
      updatedByUid: ALICE_UID,
      updatedAt: pastTime(2000),
    })
  );
  await assertSucceeds(aliceDb.collection("equipment").where("team", "==", "JLSN").get());

  // 2. Team Schedule & Transport
  await assertSucceeds(
    aliceDb.collection("team_schedules").doc("sch_1").set({
      team: "JLSN",
      creatorUid: ALICE_UID,
      title: "Morning Track Session",
      dateKey: "2026-12-26",
      timeLabel: "07:30",
      location: "Main Stadium",
      meetingPoint: "Gate B Bus Stop",
      createdAt: now,
    })
  );
  await assertSucceeds(aliceDb.collection("team_schedules").where("team", "==", "JLSN").get());

  // 3. Attendance: STRICTLY Coach-only write, readable by athletes
  await assertFails(
    aliceDb.collection("attendance").doc("2026-12-26").set({
      team: "JLSN",
      dateKey: "2026-12-26",
      records: { [ALICE_UID]: "PRESENT" },
      markedByUid: ALICE_UID,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    coachDb.collection("attendance").doc("2026-12-26").set({
      team: "JLSN",
      dateKey: "2026-12-26",
      records: { [ALICE_UID]: "PRESENT", [BOB_UID]: "LATE" },
      markedByUid: coachUid,
      updatedAt: now,
    })
  );
  await assertSucceeds(aliceDb.collection("attendance").doc("2026-12-26").get());
  await assertFails(
    aliceDb.collection("attendance").doc("2026-12-26").update({
      records: { [ALICE_UID]: "PRESENT", [BOB_UID]: "PRESENT" },
      markedByUid: ALICE_UID,
      updatedAt: pastTime(1000),
    })
  );

  // 4. Shared Team Notes: create + anyone toggles done
  await assertSucceeds(
    aliceDb.collection("team_notes").doc("note_1").set({
      team: "JLSN",
      authorUid: ALICE_UID,
      authorName: "Alice",
      text: "Bring extra water bottles",
      done: false,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    coachDb.collection("team_notes").doc("note_1").update({
      done: true,
      updatedAt: pastTime(1000),
    })
  );

  // 5. Emergency Contacts
  await assertSucceeds(
    coachDb.collection("emergency_contacts").doc("em_1").set({
      team: "JLSN",
      creatorUid: coachUid,
      name: "Medical Tent",
      roleLabel: "First Aid",
      phone: "15",
      category: "MEDICAL",
      createdAt: now,
    })
  );
  await assertSucceeds(aliceDb.collection("emergency_contacts").where("team", "==", "JLSN").get());
});

test("JL economy, idempotency lock, subscription reminder flags, and exclusive jlns-admin grants", async () => {
  const adminUid = "jlns_admin_uid";
  const adminDb = testEnv.authenticatedContext(adminUid, {
    email: "daiaareziouk86@gmail.com",
    email_verified: true,
  }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "athlete@jlsn.example",
    email_verified: true,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: "other@jlsn.example",
    email_verified: true,
  }).firestore();
  const now = pastTime(5000);

  // Regular athlete cannot self-grant JL or write system_config
  await assertFails(
    aliceDb.collection("jl_wallets").doc(ALICE_UID).set({
      team: "JLSN",
      userId: ALICE_UID,
      balance: 99999,
      rareTokens: 50,
    })
  );
  await assertFails(
    aliceDb.collection("system_config").doc("jlsn").set({ economyFrozen: false })
  );

  // Exclusive jlns-admin CAN grant wallet balance, rare tokens, and system config
  await assertSucceeds(
    adminDb.collection("jl_wallets").doc(ALICE_UID).set({
      team: "JLSN",
      userId: ALICE_UID,
      balance: 250,
      rareTokens: 2,
      drawTickets: 1,
    })
  );
  await assertSucceeds(
    adminDb.collection("system_config").doc("jlsn").set({
      economyFrozen: false,
      lootEnabled: true,
      rareTokenEnabled: true,
      moderatorDiscountPct: 25,
    })
  );
  await assertSucceeds(aliceDb.collection("jl_wallets").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("jl_wallets").doc(ALICE_UID).get());

  // Idempotent daily task claim: uid_taskId_YYYY-MM-DD create-once
  const claimId = `${ALICE_UID}_DAILY_LOGIN_2026-12-27`;
  await assertSucceeds(
    aliceDb.collection("jl_task_claims").doc(claimId).set({
      team: "JLSN",
      userId: ALICE_UID,
      taskId: "DAILY_LOGIN",
      dateKey: "2026-12-27",
      amount: 10,
      claimedAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("jl_task_claims").doc(claimId).update({ amount: 50 })
  );
  await assertFails(
    aliceDb.collection("jl_task_claims").doc("wrong_key").set({
      team: "JLSN",
      userId: ALICE_UID,
      taskId: "DAILY_LOGIN",
      dateKey: "2026-12-27",
      amount: 10,
      claimedAt: now,
    })
  );

  // Subscription: reminder3dSentAt & expiredNoticeSentAt strictly blocked even for admin client
  await assertFails(
    adminDb.collection("subscriptions").doc(ALICE_UID).set({
      team: "JLSN",
      userId: ALICE_UID,
      tier: "PRO_JL",
      reminder3dSentAt: now,
    })
  );
  await assertSucceeds(
    adminDb.collection("subscriptions").doc(ALICE_UID).set({
      team: "JLSN",
      userId: ALICE_UID,
      tier: "PRO_JL",
      displayModePaused: false,
    })
  );
  await assertFails(
    aliceDb.collection("subscriptions").doc(ALICE_UID).update({
      reminder3dSentAt: now,
      updatedAt: pastTime(1000),
    })
  );
  await assertFails(
    adminDb.collection("subscriptions").doc(ALICE_UID).update({
      expiredNoticeSentAt: now,
      updatedAt: pastTime(1000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("subscriptions").doc(ALICE_UID).update({
      displayModePaused: true,
      updatedAt: pastTime(1000),
    })
  );

  // Reels: create + like counter update; only author or jlns-admin can delete
  await assertSucceeds(
    aliceDb.collection("reels").doc("reel_1").set({
      team: "JLSN",
      authorUid: ALICE_UID,
      caption: "400m hurdles drill",
      likesCount: 0,
      commentsCount: 0,
      createdAt: now,
    })
  );
  await assertSucceeds(
    bobDb.collection("reels").doc("reel_1").update({ likesCount: 1 })
  );
  await assertFails(bobDb.collection("reels").doc("reel_1").delete());
  await assertSucceeds(adminDb.collection("reels").doc("reel_1").delete());
});





