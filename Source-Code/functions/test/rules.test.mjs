import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";
import { after, before, beforeEach, test } from "node:test";
import {
  assertFails,
  assertSucceeds,
  initializeTestEnvironment,
} from "@firebase/rules-unit-testing";
import {
  collection,
  doc,
  getDoc,
  getDocs,
  query,
  serverTimestamp,
  setDoc,
  updateDoc,
  where,
} from "firebase/firestore";
import { getBytes, ref, uploadBytes } from "firebase/storage";

const projectId = "demo-tracecraft-rules";
let testEnvironment;

before(async () => {
  testEnvironment = await initializeTestEnvironment({
    projectId,
    firestore: {
      rules: await readFile(new URL("../../android/firestore.rules", import.meta.url), "utf8"),
    },
    storage: {
      rules: await readFile(new URL("../../android/storage.rules", import.meta.url), "utf8"),
    },
  });
});

beforeEach(async () => {
  await testEnvironment.clearFirestore();
  await testEnvironment.clearStorage();
});

after(async () => {
  await testEnvironment?.cleanup();
});

function signedIn(uid, claims = { email_verified: true }) {
  return testEnvironment.authenticatedContext(uid, claims);
}

async function seed(path, data) {
  await testEnvironment.withSecurityRulesDisabled(async (context) => {
    await setDoc(doc(context.firestore(), path), data);
  });
}

function reportData(ownerId, status) {
  return {
    ownerId,
    category: "LOST_ITEM",
    title: "Blue backpack",
    titleLowercase: "blue backpack",
    description: "A blue backpack was lost.",
    imageUrl: "",
    createdAt: serverTimestamp(),
    status,
    locality: "North Park",
    localityKey: "north park",
  };
}

test("user profiles are private and users cannot change privileged fields", async () => {
  const owner = signedIn("alice").firestore();
  const other = signedIn("bob").firestore();
  await assertSucceeds(setDoc(doc(owner, "users/alice"), {
    displayName: "Alice",
    email: "alice@example.test",
  }));
  await assertSucceeds(updateDoc(doc(owner, "users/alice"), {
    displayName: "Alice Updated",
  }));
  await assertFails(getDoc(doc(other, "users/alice")));
  await assertFails(updateDoc(doc(owner, "users/alice"), {
    admin: true,
  }));
});

test("report submissions remain private until approved", async () => {
  const owner = signedIn("alice").firestore();
  const reviewer = signedIn("bob").firestore();
  await assertSucceeds(setDoc(
    doc(owner, "reports/pending-report"),
    reportData("alice", "UNDER_REVIEW"),
  ));
  await assertFails(setDoc(
    doc(owner, "reports/unapproved-public"),
    reportData("alice", "ACTIVE"),
  ));
  await assertFails(getDoc(doc(reviewer, "reports/pending-report")));
  await assertSucceeds(getDoc(doc(owner, "reports/pending-report")));

  await seed("reports/approved-report", reportData("alice", "ACTIVE"));
  const publicReports = query(
    collection(reviewer, "reports"),
    where("status", "in", ["ACTIVE", "RESOLVED"]),
  );
  const results = await assertSucceeds(getDocs(publicReports));
  assert.equal(results.size, 1);
  assert.equal(results.docs[0].id, "approved-report");
});

test("private conversations and messages are limited to participants", async () => {
  await seed("conversations/private-chat", {
    participants: ["alice", "bob"],
    reportId: "approved-report",
    reportTitle: "Backpack",
    lastMessage: "",
    lastMessageSenderId: "",
    createdAt: serverTimestamp(),
    lastMessageAt: serverTimestamp(),
  });
  await seed("conversations/private-chat/messages/first", {
    senderId: "alice",
    recipientId: "bob",
    body: "Hello",
    sentAt: serverTimestamp(),
    read: false,
    readAt: null,
  });
  await assertSucceeds(
    getDoc(doc(signedIn("alice").firestore(), "conversations/private-chat/messages/first")),
  );
  await assertFails(
    getDoc(doc(signedIn("mallory").firestore(), "conversations/private-chat/messages/first")),
  );
  await assertFails(
    getDoc(doc(signedIn("mallory").firestore(), "conversations/private-chat")),
  );
});

test("only active administrators can read moderation data; client writes stay denied", async () => {
  await seed("admins/admin-user", { active: true });
  await seed("admins/disabled-admin", { active: true });
  await seed("users/disabled-admin", { disabled: true });
  await seed("moderationQueue/pending-report", {
    reportId: "pending-report",
    state: "PENDING",
  });
  await seed("moderationRecords/audit-entry", {
    action: "REPORT_APPROVED",
    reportId: "pending-report",
  });
  await seed("contentReports/flag-entry", {
    reportId: "pending-report",
    reporterId: "alice",
  });

  const admin = signedIn("admin-user", { email_verified: true, admin: true }).firestore();
  const claimedButInactive = signedIn(
    "inactive-admin",
    { email_verified: true, admin: true },
  ).firestore();
  const disabledAdmin = signedIn(
    "disabled-admin",
    { email_verified: true, admin: true },
  ).firestore();
  const regularUser = signedIn("alice").firestore();
  await assertSucceeds(getDoc(doc(admin, "moderationQueue/pending-report")));
  await assertSucceeds(getDoc(doc(admin, "moderationRecords/audit-entry")));
  await assertSucceeds(getDoc(doc(admin, "contentReports/flag-entry")));
  await assertFails(getDoc(doc(admin, "admins/admin-user")));
  await assertFails(getDoc(doc(claimedButInactive, "moderationQueue/pending-report")));
  await assertFails(getDoc(doc(disabledAdmin, "moderationQueue/pending-report")));
  await assertFails(getDoc(doc(regularUser, "moderationQueue/pending-report")));
  await assertFails(setDoc(doc(regularUser, "admins/alice"), { active: true }));
  await assertFails(setDoc(doc(admin, "moderationRecords/forged"), { action: "FORGED" }));
  await assertFails(setDoc(doc(admin, "moderationQueue/forged"), { state: "APPROVED" }));
  await assertFails(setDoc(doc(admin, "contentReports/forged"), { status: "OPEN" }));
});

test("status history is readable by its owner or an active administrator only", async () => {
  await seed("admins/admin-user", { active: true });
  await seed("reports/private-report", reportData("alice", "UNDER_REVIEW"));
  await seed("reports/private-report/statusHistory/initial", {
    reportId: "private-report",
    changedBy: "alice",
    actorRole: "OWNER",
  });
  const owner = signedIn("alice").firestore();
  const other = signedIn("bob").firestore();
  const admin = signedIn("admin-user", { email_verified: true, admin: true }).firestore();
  const historyPath = "reports/private-report/statusHistory/initial";
  await assertSucceeds(getDoc(doc(owner, historyPath)));
  await assertFails(getDoc(doc(other, historyPath)));
  await assertSucceeds(getDoc(doc(admin, historyPath)));
  await assertFails(setDoc(doc(owner, "reports/private-report/statusHistory/fake"), {
    actorRole: "ADMIN",
  }));
});

test("profile photos are private while verified users can view report photos", async () => {
  await seed("reports/pending-photo", reportData("alice", "UNDER_REVIEW"));
  await seed("reports/approved-photo", reportData("alice", "ACTIVE"));
  await seed("admins/admin-user", { active: true });

  const alice = signedIn("alice").storage();
  const bob = signedIn("bob").storage();
  const admin = signedIn("admin-user", { email_verified: true, admin: true }).storage();
  const jpeg = new Uint8Array([0xff, 0xd8, 0xff, 0xd9]);
  await assertSucceeds(uploadBytes(
    ref(alice, "profiles/alice/avatar"),
    jpeg,
    { contentType: "image/jpeg" },
  ));
  await assertSucceeds(getBytes(ref(alice, "profiles/alice/avatar")));
  await assertFails(getBytes(ref(bob, "profiles/alice/avatar")));
  await assertSucceeds(uploadBytes(
    ref(alice, "reports/alice/pending-photo.jpg"),
    jpeg,
    { contentType: "image/jpeg" },
  ));
  await assertSucceeds(getBytes(ref(bob, "reports/alice/pending-photo.jpg")));
  await assertSucceeds(getBytes(ref(admin, "reports/alice/pending-photo.jpg")));
  await assertSucceeds(uploadBytes(
    ref(alice, "reports/alice/approved-photo.jpg"),
    jpeg,
    { contentType: "image/jpeg" },
  ));
  await assertSucceeds(getBytes(ref(bob, "reports/alice/approved-photo.jpg")));
  await assertFails(
    getBytes(ref(signedIn("unverified", { email_verified: false }).storage(),
      "reports/alice/approved-photo.jpg")),
  );
  await assertFails(uploadBytes(
    ref(bob, "reports/alice/approved-photo.jpg"),
    jpeg,
    { contentType: "image/jpeg" },
  ));
});

test("storage rejects unverified, non-JPEG, and oversized uploads", async () => {
  const unverified = signedIn("alice", { email_verified: false }).storage();
  const verified = signedIn("alice").storage();
  const jpeg = new Uint8Array([0xff, 0xd8, 0xff, 0xd9]);
  await assertFails(uploadBytes(
    ref(unverified, "profiles/alice/avatar"),
    jpeg,
    { contentType: "image/jpeg" },
  ));
  await assertFails(uploadBytes(
    ref(verified, "profiles/alice/avatar"),
    jpeg,
    { contentType: "text/plain" },
  ));
  await assertFails(uploadBytes(
    ref(verified, "reports/alice/not-a-jpeg.png"),
    jpeg,
    { contentType: "image/jpeg" },
  ));
  await assertFails(uploadBytes(
    ref(verified, "reports/alice/too-large.jpg"),
    new Uint8Array(8 * 1024 * 1024 + 1),
    { contentType: "image/jpeg" },
  ));
});
