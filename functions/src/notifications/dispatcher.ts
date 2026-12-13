import * as logger from "firebase-functions/logger";
import { Firestore } from "firebase-admin/firestore";
import { TripNotificationPayload } from "../types";
import { loadTripRecipients } from "../utils/recipients";
import { EmailServiceConfig, sendTripEmails } from "./emailService";
import { MessagingLike, sendTripPushNotifications } from "./pushService";

export async function dispatchTripNotification(
  db: Firestore,
  payload: TripNotificationPayload,
  emailConfig: EmailServiceConfig,
  messagingClient?: MessagingLike
): Promise<void> {
  const recipients = await loadTripRecipients(
    db,
    payload.memberUids,
    payload.actorUid,
    payload.eventType
  );
  if (recipients.fcmTargets.length === 0 && recipients.emailTargets.length === 0) {
    logger.info("Skipping trip notification: no eligible recipients", {
      eventType: payload.eventType,
      shareToken: payload.shareToken,
      memberUidCount: payload.memberUids.length,
      actorUid: payload.actorUid,
    });
    return;
  }

  const results = await Promise.allSettled([
    sendTripPushNotifications(db, payload, recipients.fcmTargets, messagingClient),
    sendTripEmails(payload, recipients.emailTargets, emailConfig),
  ]);

  const channels = ["push", "email"] as const;
  results.forEach((result, index) => {
    if (result.status === "rejected") {
      logger.error("Notification channel failed", {
        channel: channels[index],
        eventType: payload.eventType,
        shareToken: payload.shareToken,
        error: result.reason instanceof Error ? result.reason.message : String(result.reason),
      });
    }
  });
}
