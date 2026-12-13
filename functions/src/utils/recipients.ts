import { Firestore } from "firebase-admin/firestore";
import {
  EmailTarget,
  FcmTarget,
  NotificationChannelPreferences,
  NotificationEventType,
  ResolvedRecipients,
  UserProfileDoc,
} from "../types";

const EMAIL_REGEX = /^[^\s@]+@[^\s@]+\.[^\s@]{2,}$/;

export function isValidEmail(email: unknown): email is string {
  return typeof email === "string" && EMAIL_REGEX.test(email.trim());
}

export function isChannelEventEnabled(
  channelEnabled: boolean | undefined,
  eventPreferences: NotificationChannelPreferences | undefined,
  eventType?: NotificationEventType
): boolean {
  if (channelEnabled === false) {
    return false;
  }
  if (!eventType || !eventPreferences) {
    return true;
  }
  return eventPreferences[eventType] !== false;
}

/**
 * Pure recipient filter & deduplicator:
 * - Excludes the actor who triggered the event
 * - Respects per-user pushNotificationsEnabled & emailNotificationsEnabled preferences
 *   as well as per-event pushNotificationPreferences & emailNotificationPreferences
 * - Deduplicates FCM tokens and case-normalized email addresses
 */
export function selectNotificationRecipients(
  memberUids: string[],
  actorUid: string | null,
  profilesByUid: Map<string, UserProfileDoc>,
  eventType?: NotificationEventType
): ResolvedRecipients {
  const uniqueUids = Array.from(new Set(memberUids.filter((u) => u && u !== actorUid)));
  const seenTokens = new Set<string>();
  const seenEmails = new Set<string>();

  const fcmTargets: FcmTarget[] = [];
  const emailTargets: EmailTarget[] = [];

  for (const uid of uniqueUids) {
    const profile = profilesByUid.get(uid);
    if (!profile) continue;

    if (
      isChannelEventEnabled(
        profile.pushNotificationsEnabled,
        profile.pushNotificationPreferences,
        eventType
      ) &&
      Array.isArray(profile.fcmTokens)
    ) {
      for (const rawToken of profile.fcmTokens) {
        const token = typeof rawToken === "string" ? rawToken.trim() : "";
        if (token && !seenTokens.has(token)) {
          seenTokens.add(token);
          fcmTargets.push({ uid, token });
        }
      }
    }

    if (
      isChannelEventEnabled(
        profile.emailNotificationsEnabled,
        profile.emailNotificationPreferences,
        eventType
      ) &&
      isValidEmail(profile.email)
    ) {
      const normalized = profile.email.trim().toLowerCase();
      if (!seenEmails.has(normalized)) {
        seenEmails.add(normalized);
        emailTargets.push({
          uid,
          email: profile.email.trim(),
          displayName: profile.displayName?.trim() || "Friend",
        });
      }
    }
  }

  return { fcmTargets, emailTargets };
}

export async function loadTripRecipients(
  db: Firestore,
  memberUids: string[],
  actorUid: string | null,
  eventType?: NotificationEventType
): Promise<ResolvedRecipients> {
  const targetUids = Array.from(new Set(memberUids.filter((u) => u && u !== actorUid)));
  if (targetUids.length === 0) {
    return { fcmTargets: [], emailTargets: [] };
  }

  const refs = targetUids.map((uid) => db.collection("users").doc(uid));
  const snapshots = await db.getAll(...refs);
  const profilesByUid = new Map<string, UserProfileDoc>();

  for (const snap of snapshots) {
    if (snap.exists) {
      const data = snap.data() as Partial<UserProfileDoc>;
      profilesByUid.set(snap.id, {
        uid: snap.id,
        ...data,
      });
    }
  }

  return selectNotificationRecipients(targetUids, actorUid, profilesByUid, eventType);
}
