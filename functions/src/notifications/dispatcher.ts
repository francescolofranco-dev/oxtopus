import { Firestore } from "firebase-admin/firestore";
import { TripNotificationPayload } from "../types";
import { loadTripRecipients } from "../utils/recipients";
import { EmailServiceConfig, sendTripEmails } from "./emailService";
import { sendTripPushNotifications } from "./pushService";

export async function dispatchTripNotification(
  db: Firestore,
  payload: TripNotificationPayload,
  emailConfig: EmailServiceConfig
): Promise<void> {
  const recipients = await loadTripRecipients(db, payload.memberUids, payload.actorUid);
  if (recipients.fcmTargets.length === 0 && recipients.emailTargets.length === 0) {
    return;
  }

  await Promise.allSettled([
    sendTripPushNotifications(db, payload, recipients.fcmTargets),
    sendTripEmails(payload, recipients.emailTargets, emailConfig),
  ]);
}
