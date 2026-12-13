import * as logger from "firebase-functions/logger";
import { Resend } from "resend";
import { EmailTarget, TripNotificationPayload } from "../types";
import { buildTripEmail } from "./emailTemplates";

export interface EmailServiceConfig {
  apiKey?: string;
  fromEmail: string;
  appBaseUrl: string;
}

export interface EmailSendPayload {
  from: string;
  to: string[];
  subject: string;
  html: string;
  text: string;
}

export interface ResendLike {
  emails: {
    send(payload: EmailSendPayload): Promise<{ data: unknown; error: unknown }>;
  };
  batch?: {
    send(payloads: EmailSendPayload[]): Promise<{ data: unknown; error: unknown }>;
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
  const builtPayloads: Array<{ target: EmailTarget; email: EmailSendPayload }> = targets.map(
    (target) => {
      const built = buildTripEmail(payload, target.displayName, config.appBaseUrl);
      return {
        target,
        email: {
          from: config.fromEmail,
          to: [target.email],
          subject: built.subject,
          html: built.html,
          text: built.text,
        },
      };
    }
  );

  let sent = 0;
  let failed = 0;

  if (builtPayloads.length > 1 && client.batch?.send) {
    for (let i = 0; i < builtPayloads.length; i += 100) {
      const chunk = builtPayloads.slice(i, i + 100);
      try {
        const { error } = await client.batch.send(chunk.map((item) => item.email));
        if (error) {
          throw new Error(typeof error === "string" ? error : JSON.stringify(error));
        }
        sent += chunk.length;
      } catch (err) {
        failed += chunk.length;
        logger.error("Failed to send trip email batch via Resend", {
          eventType: payload.eventType,
          shareToken: payload.shareToken,
          uids: chunk.map((c) => c.target.uid),
          reason: err instanceof Error ? err.message : String(err),
        });
      }
    }
  } else {
    for (const item of builtPayloads) {
      try {
        const { error } = await client.emails.send(item.email);
        if (error) {
          throw new Error(typeof error === "string" ? error : JSON.stringify(error));
        }
        sent += 1;
      } catch (err) {
        failed += 1;
        logger.error("Failed to send trip email via Resend", {
          eventType: payload.eventType,
          shareToken: payload.shareToken,
          uid: item.target.uid,
          reason: err instanceof Error ? err.message : String(err),
        });
      }
    }
  }

  logger.info("Processed Resend email notifications", {
    eventType: payload.eventType,
    shareToken: payload.shareToken,
    sent,
    failed,
  });

  return { sent, failed };
}
