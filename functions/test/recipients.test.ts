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
});
