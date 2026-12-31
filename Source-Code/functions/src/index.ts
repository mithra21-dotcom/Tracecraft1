import { getApps, initializeApp } from "firebase-admin/app";
import { FieldValue, getFirestore } from "firebase-admin/firestore";
import { getMessaging, type MulticastMessage } from "firebase-admin/messaging";
import { logger } from "firebase-functions";
import { onDocumentCreated, onDocumentUpdated } from "firebase-functions/v2/firestore";
import { HttpsError, onCall } from "firebase-functions/v2/https";

if (getApps().length === 0) {
  initializeApp();
}

const db = getFirestore();
const REGION = "us-central1";
const REPORTS = "reports";
const USERS = "users";
const MODERATORS = "moderators";
const NOTIFICATIONS = "notifications";
const CONTACT_REQUESTS = "contactRequests";
const MODERATION_RECORDS = "moderationRecords";
const CONVERSATIONS = "conversations";
const STATUS_HISTORY = "statusHistory";
const MESSAGE_LIMIT = 4_000;
const REASON_LIMIT = 500;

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
  const uid = request.auth?.uid;
  if (!uid || request.auth?.token.email_verified !== true) {
    throw new HttpsError("unauthenticated", "Sign in with a verified email to update report status.");
  }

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

  const isModerator = request.auth.token.moderator === true;
  if (
    isModerator &&
    (requestedStatus === "UNDER_REVIEW" || requestedStatus === "CLOSED") &&
    reason.length < 3
  ) {
    throw new HttpsError("invalid-argument", "Enter a moderation reason.");
  }

  const reportReference = db.collection(REPORTS).doc(reportId);
  const historyReference = reportReference.collection(STATUS_HISTORY).doc();
  const initialHistoryReference = reportReference.collection(STATUS_HISTORY).doc("initial");
  await db.runTransaction(async (transaction) => {
    const [reportSnapshot, initialHistorySnapshot] = await Promise.all([
      transaction.get(reportReference),
      transaction.get(initialHistoryReference),
    ]);
    if (!reportSnapshot.exists) {
      throw new HttpsError("not-found", "This report no longer exists.");
    }

    const report = reportSnapshot.data();
    const ownerId = report?.ownerId;
    const currentStatus = isReportStatus(report?.status) ? report.status : "ACTIVE";
    if (!isModerator && ownerId !== uid) {
      throw new HttpsError("permission-denied", "Only the report owner or a moderator can update its status.");
    }
    if (
      !isModerator &&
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

    const reasonText = reason || (isModerator ? "Moderator status update." : "");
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
      actorRole: isModerator ? "MODERATOR" : "OWNER",
      reason: reasonText,
      changedAt,
    });
    if (isModerator) {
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

export const onReportCreated = onDocumentCreated(
  { document: `${REPORTS}/{reportId}`, region: REGION, retry: true },
  async (event) => {
    const snapshot = event.data;
    if (!snapshot) return;
    const reportId = event.params.reportId;
    const report = snapshot.data();
    const ownerId = report.ownerId;
    const status = isReportStatus(report.status) ? report.status : "ACTIVE";

    if (typeof ownerId === "string") {
      const initialHistory = snapshot.ref.collection(STATUS_HISTORY).doc("initial");
      await db.runTransaction(async (transaction) => {
        const existing = await transaction.get(initialHistory);
        if (existing.exists) return;
        transaction.create(initialHistory, {
          reportId,
          ownerId,
          previousStatus: null,
          newStatus: status,
          changedBy: ownerId,
          actorRole: "OWNER",
          reason: "Report created.",
          changedAt: FieldValue.serverTimestamp(),
        });
      });
    }

    const moderators = await db.collection(MODERATORS)
      .where("active", "==", true)
      .get();
    await Promise.all(moderators.docs.map((moderator) =>
      createNotification(
        `report-${reportId}-moderator-${moderator.id}`,
        moderator.id,
        "MODERATION",
        "Report needs moderation",
        `Review ${typeof report.title === "string" ? report.title : "a new community report"}.`,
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

    let successCount = 0;
    let failureCount = 0;
    for (let offset = 0; offset < tokenDocuments.length; offset += 500) {
      const batch = tokenDocuments.slice(offset, offset + 500);
      const message: MulticastMessage = {
        tokens: batch.map((document) => document.get("token") as string),
        notification: {
          title: typeof notification.title === "string" ? notification.title : "Tracecraft",
          body: typeof notification.body === "string" ? notification.body : "You have an update.",
        },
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
