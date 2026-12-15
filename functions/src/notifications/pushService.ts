import * as logger from "firebase-functions/logger";
import { FieldValue, Firestore } from "firebase-admin/firestore";
import { getMessaging, MulticastMessage } from "firebase-admin/messaging";
import { FcmTarget, TripNotificationPayload } from "../types";
import { formatCurrencyCents } from "../utils/currency";

export const TRIP_NOTIFICATION_CHANNEL_ID = "oxtopus_trip_activity";

export interface BuiltPushContent {
  title: string;
  body: string;
  data: Record<string, string>;
}

const INVALID_TOKEN_CODES = new Set([
  "messaging/registration-token-not-registered",
  "messaging/invalid-registration-token",
  "messaging/mismatched-credential",
]);

export function buildPushContent(payload: TripNotificationPayload): BuiltPushContent {
  const tripName = payload.tripName || "Shared trip";
  const actor = payload.actorName || "Someone";
  const amount =
    typeof payload.amountCents === "number"
      ? formatCurrencyCents(payload.amountCents, payload.currencyCode)
      : null;

  let title = tripName;
  let body = `${actor} updated ${tripName}`;

  switch (payload.eventType) {
    case "expense_added": {
      const desc = payload.expenseDescription || "New expense";
      title = `${tripName} · New expense`;
      body = amount
        ? `${actor} added "${desc}" (${amount})`
        : `${actor} added "${desc}"`;
      break;
    }
    case "expense_updated": {
      const desc = payload.expenseDescription || "Expense";
      title = `${tripName} · Expense updated`;
      body = amount
        ? `${actor} updated "${desc}" (${amount})`
        : `${actor} updated "${desc}"`;
      break;
    }
    case "expense_deleted": {
      const desc = payload.expenseDescription || "Expense";
      title = `${tripName} · Expense removed`;
      body = `${actor} removed "${desc}"`;
      break;
    }
    case "settlement_recorded": {
      title = `${tripName} · Settlement`;
      body = amount
        ? `${payload.paidByName || actor} recorded a ${amount} settlement`
        : `${payload.paidByName || actor} recorded a settlement`;
      break;
    }
    case "trip_settled": {
      title = `${tripName} · Settled`;
      body = `${actor} marked the trip as settled`;
      break;
    }
    case "trip_reopened": {
      title = `${tripName} · Reopened`;
      body = `${actor} reopened the trip`;
      break;
    }
    case "member_joined": {
      const joiner = payload.joinedMemberName || actor;
      title = `${tripName} · New member`;
      body = `${joiner} joined the trip`;
      break;
    }
    case "member_left": {
      const leaver = payload.leftMemberName || actor;
      title = `${tripName} · Member left`;
      body = `${leaver} left the trip`;
      break;
    }
  }

  return {
    title,
    body,
    data: {
      eventType: payload.eventType,
      shareToken: payload.shareToken,
      tripName,
      title,
      body,
      ...(payload.expenseSyncKey ? { expenseSyncKey: payload.expenseSyncKey } : {}),
    },
  };
}

export interface MessagingLike {
  sendEachForMulticast(message: MulticastMessage): Promise<{
    successCount: number;
    failureCount: number;
    responses: Array<{
      success: boolean;
      error?: { code?: string; message?: string };
    }>;
  }>;
}

export async function sendTripPushNotifications(
  db: Firestore,
  payload: TripNotificationPayload,
  targets: FcmTarget[],
  messagingClient?: MessagingLike
): Promise<{ sent: number; prunedTokens: number }> {
  if (targets.length === 0) {
    return { sent: 0, prunedTokens: 0 };
  }

  const client: MessagingLike = messagingClient ?? getMessaging();
  const content = buildPushContent(payload);
  const invalidTokensByUid = new Map<string, string[]>();
  const failedErrors: Array<{ uid: string; code: string; message?: string }> = [];
  let sent = 0;

  // FCM allows up to 500 tokens per multicast request
  for (let i = 0; i < targets.length; i += 500) {
    const chunk = targets.slice(i, i + 500);
    const response = await client.sendEachForMulticast({
      tokens: chunk.map((t) => t.token),
      notification: {
        title: content.title,
        body: content.body,
      },
      data: content.data,
      android: {
        priority: "high",
        notification: {
          channelId: TRIP_NOTIFICATION_CHANNEL_ID,
        },
      },
      apns: {
        headers: {
          "apns-priority": "10",
          "apns-push-type": "alert",
        },
        payload: {
          aps: {
            sound: "default",
            "mutable-content": 1,
          },
        },
      },
    });

    sent += response.successCount;
    response.responses.forEach((res, idx) => {
      if (!res.success) {
        const target = chunk[idx];
        const code = res.error?.code ?? "unknown";
        if (target) {
          failedErrors.push({
            uid: target.uid,
            code,
            ...(res.error?.message ? { message: res.error.message } : {}),
          });
        }
        if (res.error?.code && INVALID_TOKEN_CODES.has(res.error.code) && target) {
          const existing = invalidTokensByUid.get(target.uid) ?? [];
          existing.push(target.token);
          invalidTokensByUid.set(target.uid, existing);
        }
      }
    });
  }

  if (failedErrors.length > 0) {
    logger.warn("Some FCM notifications failed", {
      eventType: payload.eventType,
      shareToken: payload.shareToken,
      failureCount: failedErrors.length,
      errors: failedErrors,
    });
  }

  let prunedTokens = 0;
  if (invalidTokensByUid.size > 0) {
    const pruneOps: Promise<unknown>[] = [];
    for (const [uid, tokens] of invalidTokensByUid.entries()) {
      prunedTokens += tokens.length;
      pruneOps.push(
        db
          .collection("users")
          .doc(uid)
          .update({ fcmTokens: FieldValue.arrayRemove(...tokens) })
          .catch((err) => {
            logger.warn("Failed to prune stale FCM token", { uid, err });
          })
      );
    }
    await Promise.all(pruneOps);
  }

  logger.info("Processed FCM notifications", {
    eventType: payload.eventType,
    shareToken: payload.shareToken,
    sent,
    prunedTokens,
  });

  return { sent, prunedTokens };
}
