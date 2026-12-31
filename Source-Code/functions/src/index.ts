import { getAuth, type UserRecord } from "firebase-admin/auth";
import { getApps, initializeApp } from "firebase-admin/app";
import { FieldValue, Timestamp, getFirestore } from "firebase-admin/firestore";
import { getMessaging, type MulticastMessage } from "firebase-admin/messaging";
import { logger } from "firebase-functions";
import {
  onDocumentCreated,
  onDocumentDeleted,
  onDocumentUpdated,
} from "firebase-functions/v2/firestore";
import { HttpsError, onCall, type CallableRequest } from "firebase-functions/v2/https";

if (getApps().length === 0) {
  initializeApp();
}

const db = getFirestore();
const REGION = "us-central1";
const REPORTS = "reports";
const USERS = "users";
const ADMINS = "admins";
const NOTIFICATIONS = "notifications";
const CONTACT_REQUESTS = "contactRequests";
const MODERATION_RECORDS = "moderationRecords";
const MODERATION_QUEUE = "moderationQueue";
const CONTENT_REPORTS = "contentReports";
const CONTENT_REPORT_RATE_LIMITS = "contentReportRateLimits";
const CONVERSATIONS = "conversations";
const STATUS_HISTORY = "statusHistory";
const MESSAGE_LIMIT = 4_000;
const REASON_LIMIT = 500;
const CONTENT_REPORT_WINDOW_MS = 10 * 60 * 1000;
const CONTENT_REPORT_WINDOW_LIMIT = 5;
const AUTO_REVIEW_REPORT_THRESHOLD = 3;

const reportStatuses = ["ACTIVE", "UNDER_REVIEW", "RESOLVED", "CLOSED"] as const;
type ReportStatus = (typeof reportStatuses)[number];
type NotificationContext = {
  reportId?: string;
  conversationId?: string;
  contactRequestId?: string;
};

function isReportStatus(value: unknown): value is ReportStatus {
  return typeof value === "string" && reportStatuses.includes(value as ReportStatus);
}

async function requireVerifiedUser(request: CallableRequest<unknown>): Promise<UserRecord> {
  const authContext = request.auth;
  if (!authContext || !authContext.uid || authContext.token.email_verified !== true) {
    throw new HttpsError("unauthenticated", "Sign in with a verified email to continue.");
  }
  const userRecord = await getAuth().getUser(authContext.uid);
  if (userRecord.disabled || !userRecord.emailVerified) {
    throw new HttpsError("permission-denied", "This account is not active or email-verified.");
  }
  return userRecord;
}

async function requireAdmin(request: CallableRequest<unknown>): Promise<string> {
  const userRecord = await requireVerifiedUser(request);
  const uid = userRecord.uid;
  if (request.auth?.token.admin !== true) {
    throw new HttpsError("permission-denied", "This account is not an administrator.");
  }

  const adminDocument = await db.collection(ADMINS).doc(uid).get();
  if (
    !adminDocument.exists ||
    adminDocument.get("active") !== true ||
    userRecord.customClaims?.admin !== true
  ) {
    throw new HttpsError("permission-denied", "This account does not have active admin access.");
  }
  return uid;
}

function statusLabel(status: ReportStatus): string {
  return status.replaceAll("_", " ").toLowerCase().replace(/\b\w/g, (letter) => letter.toUpperCase());
}

async function createNotification(
  notificationId: string,
  userId: string,
  type: string,
  title: string,
  body: string,
  context: NotificationContext = {},
): Promise<void> {
  const reference = db.collection(NOTIFICATIONS).doc(notificationId);
  await db.runTransaction(async (transaction) => {
    const existing = await transaction.get(reference);
    if (existing.exists) return;
    transaction.create(reference, {
      userId,
      type,
      title,
      body,
      ...context,
      createdAt: FieldValue.serverTimestamp(),
      read: false,
    });
  });
}

export const updateReportStatus = onCall({ region: REGION }, async (request) => {
  const uid = (await requireVerifiedUser(request)).uid;

  const reportId = request.data?.reportId;
  const requestedStatus = request.data?.status;
  const reason = typeof request.data?.reason === "string"
    ? request.data.reason.trim()
    : "";
  if (
    typeof reportId !== "string" ||
    reportId.length === 0 ||
    reportId.length > 128 ||
    !isReportStatus(requestedStatus)
  ) {
    throw new HttpsError("invalid-argument", "A valid report ID and status are required.");
  }
  if (reason.length > REASON_LIMIT) {
    throw new HttpsError("invalid-argument", `The reason must be ${REASON_LIMIT} characters or fewer.`);
  }

  const hasAdminClaim = request.auth?.token.admin === true;
  const isAdmin = hasAdminClaim ? (await requireAdmin(request), true) : false;
  if (
    isAdmin &&
    (requestedStatus === "UNDER_REVIEW" || requestedStatus === "CLOSED") &&
    reason.length < 3
  ) {
    throw new HttpsError("invalid-argument", "Enter a moderation reason.");
  }

  const reportReference = db.collection(REPORTS).doc(reportId);
  const queueReference = db.collection(MODERATION_QUEUE).doc(reportId);
  const historyReference = reportReference.collection(STATUS_HISTORY).doc();
  const initialHistoryReference = reportReference.collection(STATUS_HISTORY).doc("initial");
  await db.runTransaction(async (transaction) => {
    const [reportSnapshot, initialHistorySnapshot, queueSnapshot] = await Promise.all([
      transaction.get(reportReference),
      transaction.get(initialHistoryReference),
      transaction.get(queueReference),
    ]);
    if (!reportSnapshot.exists) {
      throw new HttpsError("not-found", "This report no longer exists.");
    }

    const report = reportSnapshot.data();
    const ownerId = report?.ownerId;
    const currentStatus = isReportStatus(report?.status) ? report.status : "ACTIVE";
    if (!isAdmin && ownerId !== uid) {
      throw new HttpsError("permission-denied", "Only the report owner or an administrator can update its status.");
    }
    if (
      !isAdmin &&
      (
        (currentStatus !== "ACTIVE" && currentStatus !== "RESOLVED") ||
        (requestedStatus !== "ACTIVE" && requestedStatus !== "RESOLVED")
      )
    ) {
      throw new HttpsError("permission-denied", "Owners can only activate or resolve their reports.");
    }
    if (currentStatus === requestedStatus) {
      throw new HttpsError("failed-precondition", "The report already has this status.");
    }
    if (typeof ownerId !== "string" || ownerId.length === 0) {
      throw new HttpsError("failed-precondition", "The report has no valid owner.");
    }

    const reasonText = reason || (isAdmin ? "Administrator status update." : "");
    const changedAt = FieldValue.serverTimestamp();
    if (!initialHistorySnapshot.exists) {
      transaction.create(initialHistoryReference, {
        reportId,
        ownerId,
        previousStatus: null,
        newStatus: currentStatus,
        changedBy: ownerId,
        actorRole: "OWNER",
        reason: "Initial status recorded.",
        changedAt: report?.createdAt ?? FieldValue.serverTimestamp(),
      });
    }
    transaction.update(reportReference, {
      status: requestedStatus,
      statusUpdatedAt: changedAt,
      statusUpdatedBy: uid,
      statusReason: reasonText,
    });
    transaction.create(historyReference, {
      reportId,
      ownerId,
      previousStatus: currentStatus,
      newStatus: requestedStatus,
      changedBy: uid,
      actorRole: isAdmin ? "ADMIN" : "OWNER",
      reason: reasonText,
      changedAt,
    });
    if (isAdmin) {
      if (queueSnapshot.exists && queueSnapshot.get("state") === "PENDING") {
        transaction.update(queueReference, {
          state: requestedStatus === "CLOSED"
            ? "REJECTED"
            : requestedStatus === "UNDER_REVIEW" ? "PENDING" : "APPROVED",
          reportStatus: requestedStatus,
          reviewedBy: requestedStatus === "UNDER_REVIEW" ? null : uid,
          reviewReason: reasonText,
          reviewedAt: requestedStatus === "UNDER_REVIEW" ? null : changedAt,
          updatedAt: changedAt,
        });
      }
      transaction.create(db.collection(MODERATION_RECORDS).doc(historyReference.id), {
        reportId,
        ownerId,
        action: "STATUS_CHANGED",
        previousStatus: currentStatus,
        newStatus: requestedStatus,
        changedBy: uid,
        reason: reasonText,
        createdAt: changedAt,
      });
    }
  });

  return { status: requestedStatus };
});

export const getAdminDashboard = onCall({ region: REGION }, async (request) => {
  await requireAdmin(request);
  const pageToken = request.data?.userPageToken;
  if (pageToken !== undefined && (
    typeof pageToken !== "string" ||
    pageToken.length === 0 ||
    pageToken.length > 4_000
  )) {
    throw new HttpsError("invalid-argument", "The user page token is invalid.");
  }
  if (typeof pageToken === "string") {
    const userPage = await getAuth().listUsers(50, pageToken);
    return {
      users: userPage.users.map((user) => ({
        uid: user.uid,
        email: user.email ?? "",
        displayName: user.displayName ?? "",
        disabled: user.disabled,
        isAdmin: user.customClaims?.admin === true,
      })),
      nextUserPageToken: userPage.pageToken ?? null,
    };
  }

  const reports = db.collection(REPORTS);
  const users = db.collection(USERS);
  const queue = db.collection(MODERATION_QUEUE)
    .where("state", "==", "PENDING")
    .orderBy("updatedAt", "desc")
    .limit(50);
  const auditHistory = db.collection(MODERATION_RECORDS)
    .orderBy("createdAt", "desc")
    .limit(50);
  const categories = ["LOST_ITEM", "FOUND_ITEM", "MISSING_PET", "FOUND_PET"] as const;
  const [userCount, totalReports, pendingReports, activeReports, resolvedReports, closedReports,
    openContentReports, queueSnapshot, auditSnapshot, ...categoryCounts] = await Promise.all([
    users.count().get(),
    reports.count().get(),
    reports.where("status", "==", "UNDER_REVIEW").count().get(),
    reports.where("status", "==", "ACTIVE").count().get(),
    reports.where("status", "==", "RESOLVED").count().get(),
    reports.where("status", "==", "CLOSED").count().get(),
    db.collection(CONTENT_REPORTS).where("status", "==", "OPEN").count().get(),
    queue.get(),
    auditHistory.get(),
    ...categories.map((category) =>
      reports.where("category", "==", category).count().get(),
    ),
  ]);
  const authUsers = await getAuth().listUsers(50);
  const statistics: Record<string, number> = {
    users: userCount.data().count,
    reports: totalReports.data().count,
    pendingReports: pendingReports.data().count,
    activeReports: activeReports.data().count,
    resolvedReports: resolvedReports.data().count,
    closedReports: closedReports.data().count,
    openContentReports: openContentReports.data().count,
  };
  categories.forEach((category, index) => {
    const categoryCount = categoryCounts[index];
    if (categoryCount) statistics[category] = categoryCount.data().count;
  });

  return {
    statistics,
    moderationQueue: await Promise.all(queueSnapshot.docs.map(async (document) => {
      const item = document.data();
      const contentReports = item.contentReportCount > 0
        ? await db.collection(CONTENT_REPORTS)
          .where("reportId", "==", document.id)
          .where("status", "==", "OPEN")
          .limit(5)
          .get()
        : null;
      return {
        id: document.id,
        reportId: item.reportId,
        title: item.title,
        category: item.category,
        reportStatus: item.reportStatus,
        queueType: item.queueType,
        priority: item.priority,
        contentReportCount: item.contentReportCount ?? 0,
        reasonCodes: Array.isArray(item.reasonCodes) ? item.reasonCodes : [],
        contentReports: contentReports?.docs.map((flag) => ({
          reasonCode: flag.get("reasonCode"),
          details: typeof flag.get("details") === "string" ? flag.get("details") : "",
        })) ?? [],
        updatedAtMillis: item.updatedAt?.toMillis?.() ?? null,
      };
    })),
    moderationHistory: auditSnapshot.docs.map((document) => {
      const item = document.data();
      return {
        id: document.id,
        action: item.action ?? "MODERATION_ACTION",
        reportId: item.reportId ?? null,
        targetUid: item.targetUid ?? item.ownerId ?? null,
        changedBy: item.changedBy ?? "SYSTEM",
        reason: item.reason ?? "",
        outcome: item.outcome ?? null,
        createdAtMillis: item.createdAt?.toMillis?.() ?? null,
      };
    }),
    users: authUsers.users.map((user) => ({
      uid: user.uid,
      email: user.email ?? "",
      displayName: user.displayName ?? "",
      disabled: user.disabled,
      isAdmin: user.customClaims?.admin === true,
    })),
    nextUserPageToken: authUsers.pageToken ?? null,
  };
});

export const reviewReport = onCall({ region: REGION }, async (request) => {
  const adminId = await requireAdmin(request);
  const reportId = request.data?.reportId;
  const decision = request.data?.decision;
  const reason = typeof request.data?.reason === "string" ? request.data.reason.trim() : "";
  if (
    typeof reportId !== "string" ||
    reportId.length === 0 ||
    reportId.length > 128 ||
    reportId.includes("/") ||
    (decision !== "APPROVE" && decision !== "REJECT") ||
    reason.length < 3 ||
    reason.length > REASON_LIMIT
  ) {
    throw new HttpsError(
      "invalid-argument",
      "A report, an approval or rejection decision, and a 3–500 character reason are required.",
    );
  }

  const reportReference = db.collection(REPORTS).doc(reportId);
  const queueReference = db.collection(MODERATION_QUEUE).doc(reportId);
  const historyReference = reportReference.collection(STATUS_HISTORY).doc();
  const initialHistoryReference = reportReference.collection(STATUS_HISTORY).doc("initial");
  const moderationRecordReference = db.collection(MODERATION_RECORDS).doc(historyReference.id);
  await db.runTransaction(async (transaction) => {
    const [reportSnapshot, queueSnapshot, initialHistorySnapshot] = await Promise.all([
      transaction.get(reportReference),
      transaction.get(queueReference),
      transaction.get(initialHistoryReference),
    ]);
    if (!reportSnapshot.exists || !queueSnapshot.exists) {
      throw new HttpsError("not-found", "This report is not in the moderation queue.");
    }
    if (queueSnapshot.get("state") !== "PENDING") {
      throw new HttpsError("failed-precondition", "This report has already been reviewed.");
    }

    const report = reportSnapshot.data();
    const ownerId = report?.ownerId;
    if (typeof ownerId !== "string" || !isReportStatus(report?.status)) {
      throw new HttpsError("failed-precondition", "This report has invalid moderation data.");
    }
    const previousStatus = report.status;
    const newStatus: ReportStatus = decision === "APPROVE"
      ? previousStatus === "RESOLVED" ? "RESOLVED" : "ACTIVE"
      : "CLOSED";
    const changedAt = FieldValue.serverTimestamp();

    if (!initialHistorySnapshot.exists) {
      transaction.create(initialHistoryReference, {
        reportId,
        ownerId,
        previousStatus: null,
        newStatus: previousStatus,
        changedBy: ownerId,
        actorRole: "OWNER",
        reason: "Initial status recorded.",
        changedAt: report.createdAt ?? FieldValue.serverTimestamp(),
      });
    }
    if (previousStatus !== newStatus) {
      transaction.update(reportReference, {
        status: newStatus,
        statusUpdatedAt: changedAt,
        statusUpdatedBy: adminId,
        statusReason: reason,
      });
      transaction.create(historyReference, {
        reportId,
        ownerId,
        previousStatus,
        newStatus,
        changedBy: adminId,
        actorRole: "ADMIN",
        reason,
        changedAt,
      });
    }
    transaction.update(queueReference, {
      state: decision === "APPROVE" ? "APPROVED" : "REJECTED",
      reportStatus: newStatus,
      reviewedBy: adminId,
      reviewReason: reason,
      reviewedAt: changedAt,
      updatedAt: changedAt,
    });
    transaction.create(moderationRecordReference, {
      reportId,
      ownerId,
      action: decision === "APPROVE" ? "REPORT_APPROVED" : "REPORT_REJECTED",
      previousStatus,
      newStatus,
      changedBy: adminId,
      reason,
      createdAt: changedAt,
    });
  });

  const openReportsQuery = db.collection(CONTENT_REPORTS)
    .where("reportId", "==", reportId)
    .where("status", "==", "OPEN")
    .limit(450);
  while (true) {
    const openReports = await openReportsQuery.get();
    if (openReports.empty) break;
    const batch = db.batch();
    for (const contentReport of openReports.docs) {
      batch.update(contentReport.ref, {
        status: "REVIEWED",
        resolution: decision,
        reviewedBy: adminId,
        reviewedAt: FieldValue.serverTimestamp(),
      });
    }
    await batch.commit();
  }
  return { status: decision === "APPROVE" ? "ACTIVE" : "CLOSED" };
});

export const setUserAccountStatus = onCall({ region: REGION }, async (request) => {
  const adminId = await requireAdmin(request);
  const targetUid = request.data?.uid;
  const disabled = request.data?.disabled;
  const reason = typeof request.data?.reason === "string" ? request.data.reason.trim() : "";
  if (
    typeof targetUid !== "string" ||
    targetUid.length === 0 ||
    targetUid.length > 128 ||
    typeof disabled !== "boolean" ||
    reason.length < 3 ||
    reason.length > REASON_LIMIT
  ) {
    throw new HttpsError(
      "invalid-argument",
      "A user, an enabled/disabled value, and a 3–500 character reason are required.",
    );
  }
  if (targetUid === adminId) {
    throw new HttpsError("failed-precondition", "Administrators cannot disable their own account.");
  }

  const auth = getAuth();
  const target = await auth.getUser(targetUid);
  const targetAdmin = await db.collection(ADMINS).doc(targetUid).get();
  if (target.customClaims?.admin === true || targetAdmin.get("active") === true) {
    throw new HttpsError("failed-precondition", "Use a trusted operator to manage another administrator.");
  }
  if (target.disabled === disabled) {
    throw new HttpsError("failed-precondition", "The account already has the requested state.");
  }

  const recordReference = db.collection(MODERATION_RECORDS).doc();
  const userProfileReference = db.collection(USERS).doc(targetUid);
  await recordReference.create({
    action: disabled ? "USER_DISABLE_REQUESTED" : "USER_ENABLE_REQUESTED",
    targetUid,
    changedBy: adminId,
    reason,
    outcome: "PENDING",
    createdAt: FieldValue.serverTimestamp(),
  });
  try {
    await userProfileReference.set({ disabled }, { merge: true });
    await auth.updateUser(targetUid, { disabled });
  } catch (error) {
    await userProfileReference.set({ disabled: target.disabled }, { merge: true });
    await recordReference.update({
      outcome: "FAILED",
      failureCode: typeof error === "object" && error !== null && "code" in error
        ? String(error.code).slice(0, 100)
        : "UNKNOWN",
      completedAt: FieldValue.serverTimestamp(),
    });
    throw new HttpsError("internal", "The account state could not be changed.");
  }
  let refreshTokensRevoked = true;
  if (disabled) {
    try {
      await auth.revokeRefreshTokens(targetUid);
    } catch (error) {
      refreshTokensRevoked = false;
      logger.error("Account disabled, but refresh-token revocation failed.", {
        targetUid,
        errorCode: typeof error === "object" && error !== null && "code" in error
          ? String(error.code)
          : "UNKNOWN",
      });
    }
  }
  await recordReference.update({
    action: disabled ? "USER_DISABLED" : "USER_ENABLED",
    outcome: "SUCCEEDED",
    refreshTokensRevoked,
    completedAt: FieldValue.serverTimestamp(),
  });
  return { uid: targetUid, disabled };
});

export const submitContentReport = onCall({ region: REGION }, async (request) => {
  const uid = (await requireVerifiedUser(request)).uid;
  const reportId = request.data?.reportId;
  const reasonCode = request.data?.reasonCode;
  const details = typeof request.data?.details === "string" ? request.data.details.trim() : "";
  const allowedReasons = ["SPAM", "FRAUD", "INAPPROPRIATE", "OTHER"];
  if (
    typeof reportId !== "string" ||
    reportId.length === 0 ||
    reportId.length > 128 ||
    reportId.includes("/") ||
    typeof reasonCode !== "string" ||
    !allowedReasons.includes(reasonCode) ||
    details.length > REASON_LIMIT
  ) {
    throw new HttpsError("invalid-argument", "Choose a valid reason and provide at most 500 characters.");
  }

  const reportReference = db.collection(REPORTS).doc(reportId);
  const contentReportReference = db.collection(CONTENT_REPORTS).doc(`${reportId}_${uid}`);
  const rateLimitReference = db.collection(CONTENT_REPORT_RATE_LIMITS).doc(uid);
  const nowMillis = Date.now();
  const isRateLimited = await db.runTransaction(async (transaction) => {
    const [reportSnapshot, existingReport, rateLimitSnapshot] = await Promise.all([
      transaction.get(reportReference),
      transaction.get(contentReportReference),
      transaction.get(rateLimitReference),
    ]);
    if (!reportSnapshot.exists) {
      throw new HttpsError("not-found", "This report is unavailable.");
    }
    if (reportSnapshot.get("ownerId") === uid) {
      throw new HttpsError("permission-denied", "You cannot report your own content.");
    }
    if (!["ACTIVE", "RESOLVED"].includes(String(reportSnapshot.get("status")))) {
      throw new HttpsError("failed-precondition", "Only published reports can be reported.");
    }
    if (existingReport.exists) {
      throw new HttpsError("already-exists", "You have already reported this content.");
    }

    const oldWindowMillis = rateLimitSnapshot.get("windowStartedAt")?.toMillis?.() ?? 0;
    const oldCount = rateLimitSnapshot.get("submissionCount");
    const sameWindow = nowMillis - oldWindowMillis < CONTENT_REPORT_WINDOW_MS;
    const submissionCount = sameWindow && typeof oldCount === "number" ? oldCount : 0;
    if (submissionCount >= CONTENT_REPORT_WINDOW_LIMIT) return true;

    transaction.create(contentReportReference, {
      reportId,
      reporterId: uid,
      reasonCode,
      details,
      status: "OPEN",
      createdAt: FieldValue.serverTimestamp(),
    });
    transaction.set(rateLimitReference, {
      windowStartedAt: sameWindow
        ? rateLimitSnapshot.get("windowStartedAt")
        : Timestamp.fromMillis(nowMillis),
      submissionCount: submissionCount + 1,
      updatedAt: FieldValue.serverTimestamp(),
    });
    return false;
  });
  if (isRateLimited) {
    await db.collection(MODERATION_RECORDS).add({
      action: "CONTENT_REPORT_RATE_LIMITED",
      targetUid: uid,
      changedBy: uid,
      reason: "More than five content reports were submitted within ten minutes.",
      createdAt: FieldValue.serverTimestamp(),
    });
    throw new HttpsError("resource-exhausted", "You have reached the content-report limit. Try again later.");
  }
  return { submitted: true };
});

export const onReportCreated = onDocumentCreated(
  { document: `${REPORTS}/{reportId}`, region: REGION, retry: true },
  async (event) => {
    const snapshot = event.data;
    if (!snapshot) return;
    const reportId = event.params.reportId;
    const report = snapshot.data();
    const ownerId = report.ownerId;
    const status = isReportStatus(report.status) ? report.status : "UNDER_REVIEW";

    const initialHistory = snapshot.ref.collection(STATUS_HISTORY).doc("initial");
    const queueReference = db.collection(MODERATION_QUEUE).doc(reportId);
    const reportStillExists = await db.runTransaction(async (transaction) => {
      const [currentReport, existingHistory, existingQueue] = await Promise.all([
        transaction.get(snapshot.ref),
        transaction.get(initialHistory),
        transaction.get(queueReference),
      ]);
      if (!currentReport.exists) return false;
      if (typeof ownerId === "string" && !existingHistory.exists) {
        transaction.create(initialHistory, {
          reportId,
          ownerId,
          previousStatus: null,
          newStatus: status,
          changedBy: ownerId,
          actorRole: "OWNER",
          reason: "Report created.",
          changedAt: report.createdAt ?? FieldValue.serverTimestamp(),
        });
      }
      if (!existingQueue.exists) {
        transaction.create(queueReference, {
          reportId,
          ownerId: typeof ownerId === "string" ? ownerId : "",
          title: typeof report.title === "string" ? report.title : "Untitled report",
          category: typeof report.category === "string" ? report.category : "UNKNOWN",
          reportStatus: status,
          queueType: "SUBMISSION",
          state: "PENDING",
          priority: "NORMAL",
          contentReportCount: 0,
          reasonCodes: [],
          createdAt: FieldValue.serverTimestamp(),
          updatedAt: FieldValue.serverTimestamp(),
        });
      }
      return true;
    });
    if (!reportStillExists) return;

    const admins = await db.collection(ADMINS)
      .where("active", "==", true)
      .get();
    await Promise.all(admins.docs.map((admin) =>
      createNotification(
        `report-${reportId}-admin-${admin.id}`,
        admin.id,
        "MODERATION",
        "Report needs moderation",
        `Review ${typeof report.title === "string" ? report.title : "a new community report"}.`,
        { reportId },
      ),
    ));
  },
);

export const onReportDeleted = onDocumentDeleted(
  { document: `${REPORTS}/{reportId}`, region: REGION, retry: true },
  async (event) => {
    const report = event.data?.data();
    if (!report) return;
    const reportId = event.params.reportId;
    const queueReference = db.collection(MODERATION_QUEUE).doc(reportId);
    const queueSnapshot = await queueReference.get();
    if (queueSnapshot.exists && queueSnapshot.get("state") === "PENDING") {
      await queueReference.update({
        state: "WITHDRAWN",
        reportStatus: "DELETED",
        updatedAt: FieldValue.serverTimestamp(),
      });
    }

    const openReportsQuery = db.collection(CONTENT_REPORTS)
      .where("reportId", "==", reportId)
      .where("status", "==", "OPEN")
      .limit(450);
    while (true) {
      const openReports = await openReportsQuery.get();
      if (openReports.empty) break;
      const batch = db.batch();
      for (const contentReport of openReports.docs) {
        batch.update(contentReport.ref, {
          status: "REVIEWED",
          resolution: "REPORT_DELETED",
          reviewedAt: FieldValue.serverTimestamp(),
        });
      }
      await batch.commit();
    }

    await db.collection(MODERATION_RECORDS).doc(`report-deleted-${event.id}`).set({
      reportId,
      ownerId: typeof report.ownerId === "string" ? report.ownerId : "",
      action: "REPORT_DELETED",
      changedBy: typeof report.ownerId === "string" ? report.ownerId : "SYSTEM",
      reason: "The report owner deleted the report.",
      createdAt: FieldValue.serverTimestamp(),
    });
  },
);

export const onContentReportCreated = onDocumentCreated(
  { document: `${CONTENT_REPORTS}/{contentReportId}`, region: REGION, retry: true },
  async (event) => {
    const snapshot = event.data;
    const contentReport = snapshot?.data();
    const reportId = contentReport?.reportId;
    if (!snapshot || typeof reportId !== "string") return;

    const reportReference = db.collection(REPORTS).doc(reportId);
    const queueReference = db.collection(MODERATION_QUEUE).doc(reportId);
    const openReportsQuery = db.collection(CONTENT_REPORTS)
      .where("reportId", "==", reportId)
      .where("status", "==", "OPEN")
      .limit(500);
    const historyReference = reportReference.collection(STATUS_HISTORY)
      .doc(`auto-content-${event.params.contentReportId}`);
    const moderationRecordReference = db.collection(MODERATION_RECORDS)
      .doc(`auto-content-${event.params.contentReportId}`);
    let shouldNotifyAdmins = false;
    await db.runTransaction(async (transaction) => {
      const [reportSnapshot, queueSnapshot, openReportsSnapshot] = await Promise.all([
        transaction.get(reportReference),
        transaction.get(queueReference),
        transaction.get(openReportsQuery),
      ]);
      if (!reportSnapshot.exists) return;

      const report = reportSnapshot.data();
      if (!report) return;
      const currentStatus = isReportStatus(report?.status) ? report.status : "UNDER_REVIEW";
      const reporterIds = new Set<string>();
      const reasonCodes = new Set<string>();
      for (const document of openReportsSnapshot.docs) {
        const data = document.data();
        if (typeof data.reporterId === "string") reporterIds.add(data.reporterId);
        if (typeof data.reasonCode === "string") reasonCodes.add(data.reasonCode);
      }
      const isPublished = currentStatus === "ACTIVE" || currentStatus === "RESOLVED";
      const shouldAutoHold = isPublished && reporterIds.size >= AUTO_REVIEW_REPORT_THRESHOLD;
      const newStatus = shouldAutoHold ? "UNDER_REVIEW" : currentStatus;
      const changedAt = FieldValue.serverTimestamp();

      if (shouldAutoHold) {
        transaction.update(reportReference, {
          status: "UNDER_REVIEW",
          statusUpdatedAt: changedAt,
          statusUpdatedBy: "SYSTEM",
          statusReason: "Multiple independent community reports.",
        });
        transaction.create(historyReference, {
          reportId,
          ownerId: report.ownerId,
          previousStatus: currentStatus,
          newStatus: "UNDER_REVIEW",
          changedBy: "SYSTEM",
          actorRole: "SYSTEM",
          reason: `Automatically held after ${reporterIds.size} distinct users reported this content.`,
          changedAt,
        });
        transaction.create(moderationRecordReference, {
          reportId,
          ownerId: report.ownerId,
          action: "AUTO_FLAGGED_FOR_REVIEW",
          previousStatus: currentStatus,
          newStatus: "UNDER_REVIEW",
          reason: `At least ${AUTO_REVIEW_REPORT_THRESHOLD} distinct users reported this content.`,
          createdAt: changedAt,
        });
      }

      const queueData: Record<string, unknown> = {
        reportId,
        ownerId: typeof report.ownerId === "string" ? report.ownerId : "",
        title: typeof report.title === "string" ? report.title : "Untitled report",
        category: typeof report.category === "string" ? report.category : "UNKNOWN",
        reportStatus: newStatus,
        queueType: "CONTENT",
        state: "PENDING",
        priority: reporterIds.size >= AUTO_REVIEW_REPORT_THRESHOLD ? "HIGH" : "NORMAL",
        contentReportCount: reporterIds.size,
        reasonCodes: [...reasonCodes].slice(0, 4),
        updatedAt: changedAt,
      };
      if (!queueSnapshot.exists) queueData.createdAt = changedAt;
      transaction.set(queueReference, queueData, { merge: true });
      shouldNotifyAdmins = true;
    });

    if (!shouldNotifyAdmins) return;
    const admins = await db.collection(ADMINS)
      .where("active", "==", true)
      .get();
    await Promise.all(admins.docs.map((admin) =>
      createNotification(
        `content-report-${event.params.contentReportId}-admin-${admin.id}`,
        admin.id,
        "MODERATION",
        "Content report submitted",
        "A community report was flagged for review.",
        { reportId },
      ),
    ));
  },
);

export const onReportStatusHistoryCreated = onDocumentCreated(
  {
    document: `${REPORTS}/{reportId}/${STATUS_HISTORY}/{historyId}`,
    region: REGION,
    retry: true,
  },
  async (event) => {
    const history = event.data?.data();
    if (!history || history.actorRole === "OWNER" && history.previousStatus === null) return;
    const ownerId = history.ownerId;
    const newStatus = isReportStatus(history.newStatus) ? history.newStatus : null;
    if (typeof ownerId !== "string" || newStatus === null) return;

    const isModeration = newStatus === "UNDER_REVIEW" || newStatus === "CLOSED";
    const reason = typeof history.reason === "string" && history.reason.length > 0
      ? ` ${history.reason}`
      : "";
    await createNotification(
      `status-${event.params.reportId}-${event.params.historyId}`,
      ownerId,
      isModeration ? "MODERATION" : "REPORT_UPDATE",
      isModeration ? "Report moderation update" : "Report status updated",
      `Your report is now ${statusLabel(newStatus)}.${reason}`,
      { reportId: event.params.reportId },
    );
  },
);

export const onReportDetailsUpdated = onDocumentUpdated(
  { document: `${REPORTS}/{reportId}`, region: REGION, retry: true },
  async (event) => {
    const before = event.data?.before.data();
    const after = event.data?.after.data();
    if (!before || !after || before.status !== after.status) return;
    const changedDetails = [
      "title",
      "description",
      "locality",
      "location",
      "itemCategory",
      "animalType",
      "breed",
      "color",
    ].some((field) => before[field] !== after[field]);
    if (!changedDetails) return;

    const reportId = event.params.reportId;
    const ownerId = after.ownerId;
    if (typeof ownerId !== "string") return;
    const recipients = new Set<string>();
    const [contactRequests, conversations] = await Promise.all([
      db.collection(CONTACT_REQUESTS).where("reportId", "==", reportId).get(),
      db.collection(CONVERSATIONS).where("reportId", "==", reportId).get(),
    ]);

    for (const request of contactRequests.docs) {
      const requestData = request.data();
      if (
        (requestData.status === "PENDING" || requestData.status === "ACCEPTED") &&
        typeof requestData.senderId === "string" &&
        requestData.senderId !== ownerId
      ) {
        recipients.add(requestData.senderId);
      }
    }
    for (const conversation of conversations.docs) {
      const participants = conversation.get("participants");
      if (Array.isArray(participants)) {
        for (const participant of participants) {
          if (typeof participant === "string" && participant !== ownerId) {
            recipients.add(participant);
          }
        }
      }
    }

    const reportTitle = typeof after.title === "string" ? after.title : "a report";
    await Promise.all([...recipients].map((recipientId) =>
      createNotification(
        `report-edit-${event.id}-${recipientId}`,
        recipientId,
        "REPORT_UPDATE",
        "Report details updated",
        `The owner updated ${reportTitle}.`,
        { reportId },
      ),
    ));
  },
);

export const onMessageCreated = onDocumentCreated(
  {
    document: `${CONVERSATIONS}/{conversationId}/messages/{messageId}`,
    region: REGION,
    retry: true,
  },
  async (event) => {
    const message = event.data?.data();
    if (!message || typeof message.recipientId !== "string") return;
    const conversation = await db.collection(CONVERSATIONS)
      .doc(event.params.conversationId)
      .get();
    const reportTitle = conversation.get("reportTitle");
    const body = "You have a new private message.";
    await createNotification(
      `message-${event.params.conversationId}-${event.params.messageId}`,
      message.recipientId,
      "MESSAGE",
      typeof reportTitle === "string" && reportTitle.length > 0
        ? `Message about ${reportTitle}`
        : "New Tracecraft message",
      body.slice(0, 300),
      { conversationId: event.params.conversationId },
    );
  },
);

export const onContactRequestCreated = onDocumentCreated(
  { document: `${CONTACT_REQUESTS}/{requestId}`, region: REGION, retry: true },
  async (event) => {
    const request = event.data?.data();
    if (!request || typeof request.recipientId !== "string") return;
    const context: NotificationContext = {
      contactRequestId: event.params.requestId,
    };
    if (typeof request.reportId === "string") context.reportId = request.reportId;
    await createNotification(
      `contact-${event.params.requestId}-created`,
      request.recipientId,
      "CONTACT_REQUEST",
      "New contact request",
      `Someone requested to contact you about ${typeof request.reportTitle === "string" ? request.reportTitle : "a report"}.`,
      context,
    );
  },
);

export const onContactRequestUpdated = onDocumentUpdated(
  { document: `${CONTACT_REQUESTS}/{requestId}`, region: REGION, retry: true },
  async (event) => {
    const before = event.data?.before.data();
    const after = event.data?.after.data();
    if (
      !before ||
      !after ||
      before.status !== "PENDING" ||
      (after.status !== "ACCEPTED" && after.status !== "DECLINED") ||
      typeof after.senderId !== "string"
    ) {
      return;
    }
    const context: NotificationContext = {
      contactRequestId: event.params.requestId,
    };
    if (typeof after.reportId === "string") context.reportId = after.reportId;
    await createNotification(
      `contact-${event.params.requestId}-${after.status.toLowerCase()}`,
      after.senderId,
      "CONTACT_RESPONSE",
      after.status === "ACCEPTED" ? "Contact request accepted" : "Contact request declined",
      `Your request about ${typeof after.reportTitle === "string" ? after.reportTitle : "a report"} was ${after.status.toLowerCase()}.`,
      context,
    );
  },
);

export const onNotificationCreated = onDocumentCreated(
  { document: `${NOTIFICATIONS}/{notificationId}`, region: REGION, retry: true },
  async (event) => {
    const snapshot = event.data;
    const notification = snapshot?.data();
    if (!snapshot || !notification || typeof notification.userId !== "string") return;

    const devices = await db.collection(USERS)
      .doc(notification.userId)
      .collection("devices")
      .get();
    const tokenDocuments = devices.docs.filter((document) =>
      typeof document.get("token") === "string" && document.get("token").length > 0,
    );
    if (tokenDocuments.length === 0) {
      await snapshot.ref.update({ deliveryState: "NO_DEVICE" });
      return;
    }

    const data: Record<string, string> = { notificationId: snapshot.id };
    for (const key of [
      "type",
      "reportId",
      "conversationId",
      "contactRequestId",
    ] as const) {
      if (typeof notification[key] === "string") data[key] = notification[key];
    }
    const pushContent = (() => {
      switch (notification.type) {
        case "MESSAGE":
          return { title: "New private message", body: "Open Tracecraft to read it." };
        case "CONTACT_REQUEST":
          return { title: "New contact request", body: "Open Tracecraft to view the request." };
        case "CONTACT_RESPONSE":
          return { title: "Contact request update", body: "Open Tracecraft to view the update." };
        case "MODERATION":
          return { title: "Report moderation update", body: "Open Tracecraft to view the details." };
        case "REPORT_UPDATE":
          return { title: "Report update", body: "Open Tracecraft to view the latest changes." };
        default:
          return { title: "Tracecraft update", body: "Open Tracecraft to view the update." };
      }
    })();

    let successCount = 0;
    let failureCount = 0;
    for (let offset = 0; offset < tokenDocuments.length; offset += 500) {
      const batch = tokenDocuments.slice(offset, offset + 500);
      const message: MulticastMessage = {
        tokens: batch.map((document) => document.get("token") as string),
        notification: pushContent,
        data,
        android: {
          priority: "high",
          notification: { channelId: "tracecraft_community_alerts" },
        },
      };
      const response = await getMessaging().sendEachForMulticast(message);
      successCount += response.successCount;
      failureCount += response.failureCount;

      const invalidTokens = response.responses
        .map((result, index) => ({ result, document: batch[index] }))
        .filter(({ result }) =>
          !result.success &&
          (
            result.error?.code === "messaging/invalid-registration-token" ||
            result.error?.code === "messaging/registration-token-not-registered"
          ),
        );
      await Promise.all(invalidTokens.map(({ document }) => document?.ref.delete()));
    }

    await snapshot.ref.update({
      deliveryState: failureCount === 0 ? "SENT" : successCount > 0 ? "PARTIAL" : "FAILED",
      pushSentAt: FieldValue.serverTimestamp(),
      pushSuccessCount: successCount,
      pushFailureCount: failureCount,
    });
    if (failureCount > 0) {
      logger.warn("Some notification tokens could not receive a push.", {
        notificationId: snapshot.id,
        successCount,
        failureCount,
      });
    }
  },
);
