import { describe, expect, it, vi } from "vitest";
import { sendTripEmails } from "../src/notifications/emailService";
import { buildPushContent, sendTripPushNotifications } from "../src/notifications/pushService";
import { TripNotificationPayload } from "../src/types";

const basePayload: TripNotificationPayload = {
  eventType: "expense_added",
  shareToken: "trip-abc1234567",
  tripName: "Rome Weekend",
  currencyCode: "EUR",
  actorUid: "u1",
  actorName: "Francesco",
  paidByName: "Francesco",
  memberUids: ["u1", "u2"],
  expenseSyncKey: "exp-1",
  expenseDescription: "Gelato",
  amountCents: 1200,
};

describe("pushService & emailService", () => {
  it("builds push notification content and prunes invalid FCM tokens", async () => {
    const content = buildPushContent(basePayload);
    expect(content.title).toBe("Rome Weekend · New expense");
    expect(content.body).toBe('Francesco added "Gelato" (€12.00)');
    expect(content.data.shareToken).toBe("trip-abc1234567");

    const updateMock = vi.fn().mockResolvedValue(undefined);
    const dbMock = {
      collection: () => ({
        doc: () => ({
          update: updateMock,
        }),
      }),
    } as unknown as FirebaseFirestore.Firestore;

    const messagingMock = {
      sendEachForMulticast: vi.fn().mockResolvedValue({
        successCount: 1,
        failureCount: 2,
        responses: [
          { success: true },
          { success: false, error: { code: "messaging/registration-token-not-registered" } },
          { success: false, error: { code: "messaging/mismatched-credential" } },
        ],
      }),
    };

    const res = await sendTripPushNotifications(
      dbMock,
      basePayload,
      [
        { uid: "u2", token: "good-token" },
        { uid: "u2", token: "dead-token" },
        { uid: "u2", token: "mismatched-token" },
      ],
      messagingMock
    );

    expect(res).toEqual({ sent: 1, prunedTokens: 2 });
    expect(updateMock).toHaveBeenCalledTimes(1);
    expect(messagingMock.sendEachForMulticast).toHaveBeenCalledWith(
      expect.objectContaining({
        apns: expect.objectContaining({
          headers: { "apns-priority": "10", "apns-push-type": "alert" },
          payload: expect.objectContaining({
            aps: expect.objectContaining({ sound: "default" }),
          }),
        }),
      })
    );
  });

  it("does not prune tokens on non-registration APNs/FCM errors", async () => {
    const updateMock = vi.fn().mockResolvedValue(undefined);
    const dbMock = {
      collection: () => ({
        doc: () => ({
          update: updateMock,
        }),
      }),
    } as unknown as FirebaseFirestore.Firestore;

    const messagingMock = {
      sendEachForMulticast: vi.fn().mockResolvedValue({
        successCount: 0,
        failureCount: 1,
        responses: [
          {
            success: false,
            error: {
              code: "messaging/third-party-auth-error",
              message: "Auth error from APNS",
            },
          },
        ],
      }),
    };

    const res = await sendTripPushNotifications(
      dbMock,
      basePayload,
      [{ uid: "u2", token: "ios-token" }],
      messagingMock
    );

    expect(res).toEqual({ sent: 0, prunedTokens: 0 });
    expect(updateMock).not.toHaveBeenCalled();
  });

  it("skips Resend gracefully when apiKey is missing or unconfigured and sends when provided", async () => {
    const skipped = await sendTripEmails(
      basePayload,
      [{ uid: "u2", email: "elena@example.com", displayName: "Elena" }],
      { apiKey: "", fromEmail: "Oxtopus <notifications@lofrancolabs.dev>", appBaseUrl: "https://lofrancolabs.dev" }
    );
    expect(skipped).toEqual({ sent: 0, failed: 0 });

    const skippedPlaceholder = await sendTripEmails(
      basePayload,
      [{ uid: "u2", email: "elena@example.com", displayName: "Elena" }],
      { apiKey: "unconfigured", fromEmail: "Oxtopus <notifications@lofrancolabs.dev>", appBaseUrl: "https://lofrancolabs.dev" }
    );
    expect(skippedPlaceholder).toEqual({ sent: 0, failed: 0 });

    const sendMock = vi.fn().mockResolvedValue({ data: { id: "em_1" }, error: null });
    const sent = await sendTripEmails(
      basePayload,
      [{ uid: "u2", email: "elena@example.com", displayName: "Elena" }],
      { apiKey: "re_test_123", fromEmail: "Oxtopus <notifications@lofrancolabs.dev>", appBaseUrl: "https://lofrancolabs.dev" },
      { emails: { send: sendMock } }
    );
    expect(sent).toEqual({ sent: 1, failed: 0 });
    expect(sendMock).toHaveBeenCalledWith(
      expect.objectContaining({
        from: "Oxtopus <notifications@lofrancolabs.dev>",
        to: ["elena@example.com"],
      })
    );

    const batchSendMock = vi.fn().mockResolvedValue({ data: [{ id: "em_1" }, { id: "em_2" }], error: null });
    const batchResult = await sendTripEmails(
      basePayload,
      [
        { uid: "u2", email: "elena@example.com", displayName: "Elena" },
        { uid: "u3", email: "marco@example.com", displayName: "Marco" },
      ],
      { apiKey: "re_test_123", fromEmail: "Oxtopus <notifications@lofrancolabs.dev>", appBaseUrl: "https://lofrancolabs.dev" },
      { emails: { send: sendMock }, batch: { send: batchSendMock } }
    );
    expect(batchResult).toEqual({ sent: 2, failed: 0 });
    expect(batchSendMock).toHaveBeenCalledTimes(1);
    expect(batchSendMock.mock.calls[0][0]).toHaveLength(2);
  });

  it("builds push notification content for member_left", () => {
    const content = buildPushContent({
      eventType: "member_left",
      shareToken: "trip-abc1234567",
      tripName: "Rome Weekend",
      currencyCode: "EUR",
      actorUid: "u2",
      actorName: "Elena",
      leftMemberName: "Elena",
      memberUids: ["u1"],
    });
    expect(content.title).toBe("Rome Weekend · Member left");
    expect(content.body).toBe("Elena left the trip");
    expect(content.data.eventType).toBe("member_left");
  });
});
