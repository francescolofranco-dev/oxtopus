import * as logger from "firebase-functions/logger";
import { Resend } from "resend";
import { EmailTarget, TripNotificationPayload } from "../types";
import { buildTripEmail } from "./emailTemplates";

export interface EmailServiceConfig {
  apiKey?: string;
  fromEmail: string;
  appBaseUrl: string;
}

export interface ResendLike {
  emails: {
    send(payload: {
      from: string;
      to: string[];
      subject: string;
      html: string;
      text: string;
    }): Promise<{ data: unknown; error: unknown }>;
  };
}

export async function sendTripEmails(
  payload: TripNotificationPayload,
  targets: EmailTarget[],
  config: EmailServiceConfig,
  resendClient?: ResendLike
): Promise<{ sent: number; failed: number }> {
  if (targets.length === 0) {
    return { sent: 0, failed: 0 };
  }

  const apiKey = config.apiKey?.trim();
  if ((!apiKey || apiKey.toLowerCase() === "unconfigured") && !resendClient) {
    logger.warn("RESEND_API_KEY is not configured; skipping email notifications", {
      eventType: payload.eventType,
      shareToken: payload.shareToken,
      recipientCount: targets.length,
    });
    return { sent: 0, failed: 0 };
  }

  const client: ResendLike = resendClient ?? new Resend(apiKey);
  const results = await Promise.allSettled(
    targets.map(async (target) => {
      const built = buildTripEmail(payload, target.displayName, config.appBaseUrl);
      const { error } = await client.emails.send({
        from: config.fromEmail,
        to: [target.email],
        subject: built.subject,
        html: built.html,
        text: built.text,
      });
      if (error) {
        throw new Error(typeof error === "string" ? error : JSON.stringify(error));
      }
      return target.email;
    })
  );

  let sent = 0;
  let failed = 0;
  results.forEach((result, idx) => {
    if (result.status === "fulfilled") {
      sent += 1;
    } else {
      failed += 1;
      logger.error("Failed to send trip email via Resend", {
        eventType: payload.eventType,
        shareToken: payload.shareToken,
        uid: targets[idx]?.uid,
        reason: result.reason instanceof Error ? result.reason.message : String(result.reason),
      });
    }
  });

  logger.info("Processed Resend email notifications", {
    eventType: payload.eventType,
    shareToken: payload.shareToken,
    sent,
    failed,
  });

  return { sent, failed };
}
