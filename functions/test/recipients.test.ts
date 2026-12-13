import { describe, expect, it } from "vitest";
import { UserProfileDoc } from "../src/types";
import { selectNotificationRecipients } from "../src/utils/recipients";

describe("selectNotificationRecipients", () => {
  it("excludes actor, respects opt-outs, and deduplicates tokens and emails", () => {
    const profiles = new Map<string, UserProfileDoc>([
      [
        "actor",
        {
          uid: "actor",
          displayName: "Actor",
          email: "actor@example.com",
          fcmTokens: ["tok-actor"],
          pushNotificationsEnabled: true,
          emailNotificationsEnabled: true,
        },
      ],
      [
        "u2",
        {
          uid: "u2",
          displayName: "Elena",
          email: "Elena@Example.com",
          fcmTokens: ["tok-shared", "tok-u2"],
          pushNotificationsEnabled: true,
          emailNotificationsEnabled: true,
        },
      ],
      [
        "u3",
        {
          uid: "u3",
          displayName: "Marco",
          email: "elena@example.com", // duplicate email normalized
          fcmTokens: ["tok-shared", "tok-u3"],
          pushNotificationsEnabled: true,
          emailNotificationsEnabled: true,
        },
      ],
      [
        "u4",
        {
          uid: "u4",
          displayName: "Muted",
          email: "muted@example.com",
          fcmTokens: ["tok-muted"],
          pushNotificationsEnabled: false,
          emailNotificationsEnabled: false,
        },
      ],
      [
        "u5",
        {
          uid: "u5",
          displayName: "InvalidEmail",
          email: "not-an-email",
          fcmTokens: [],
          pushNotificationsEnabled: true,
          emailNotificationsEnabled: true,
        },
      ],
    ]);

    const result = selectNotificationRecipients(
      ["actor", "u2", "u3", "u4", "u5", "u2"],
      "actor",
      profiles
    );

    expect(result.fcmTargets).toEqual([
      { uid: "u2", token: "tok-shared" },
      { uid: "u2", token: "tok-u2" },
      { uid: "u3", token: "tok-u3" },
    ]);

    expect(result.emailTargets).toEqual([
      { uid: "u2", email: "Elena@Example.com", displayName: "Elena" },
    ]);
  });

  it("respects per-event push and email preferences, master toggles, and defaults", () => {
    const profiles = new Map<string, UserProfileDoc>([
      [
        "u-push-optout",
        {
          uid: "u-push-optout",
          displayName: "PushOptOut",
          email: "pushoptout@example.com",
          fcmTokens: ["tok-push-optout"],
          pushNotificationsEnabled: true,
          emailNotificationsEnabled: true,
          pushNotificationPreferences: { expense_updated: false },
          emailNotificationPreferences: { expense_updated: true },
        },
      ],
      [
        "u-email-optout",
        {
          uid: "u-email-optout",
          displayName: "EmailOptOut",
          email: "emailoptout@example.com",
          fcmTokens: ["tok-email-optout"],
          pushNotificationsEnabled: true,
          emailNotificationsEnabled: true,
          pushNotificationPreferences: { expense_updated: true },
          emailNotificationPreferences: { expense_updated: false },
        },
      ],
      [
        "u-master-off",
        {
          uid: "u-master-off",
          displayName: "MasterOff",
          email: "masteroff@example.com",
          fcmTokens: ["tok-master-off"],
          pushNotificationsEnabled: false,
          emailNotificationsEnabled: false,
          pushNotificationPreferences: { expense_updated: true },
          emailNotificationPreferences: { expense_updated: true },
        },
      ],
      [
        "u-defaults",
        {
          uid: "u-defaults",
          displayName: "Defaults",
          email: "defaults@example.com",
          fcmTokens: ["tok-defaults"],
        },
      ],
    ]);

    const updatedRes = selectNotificationRecipients(
      ["u-push-optout", "u-email-optout", "u-master-off", "u-defaults"],
      null,
      profiles,
      "expense_updated"
    );

    expect(updatedRes.fcmTargets).toEqual([
      { uid: "u-email-optout", token: "tok-email-optout" },
      { uid: "u-defaults", token: "tok-defaults" },
    ]);
    expect(updatedRes.emailTargets).toEqual([
      { uid: "u-push-optout", email: "pushoptout@example.com", displayName: "PushOptOut" },
      { uid: "u-defaults", email: "defaults@example.com", displayName: "Defaults" },
    ]);

    const addedRes = selectNotificationRecipients(
      ["u-push-optout", "u-email-optout", "u-master-off", "u-defaults"],
      null,
      profiles,
      "expense_added"
    );

    expect(addedRes.fcmTargets).toEqual([
      { uid: "u-push-optout", token: "tok-push-optout" },
      { uid: "u-email-optout", token: "tok-email-optout" },
      { uid: "u-defaults", token: "tok-defaults" },
    ]);
    expect(addedRes.emailTargets).toEqual([
      { uid: "u-push-optout", email: "pushoptout@example.com", displayName: "PushOptOut" },
      { uid: "u-email-optout", email: "emailoptout@example.com", displayName: "EmailOptOut" },
      { uid: "u-defaults", email: "defaults@example.com", displayName: "Defaults" },
    ]);
  });
});
