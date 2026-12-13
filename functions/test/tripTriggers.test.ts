import { describe, expect, it, vi } from "vitest";
import { EmailServiceConfig } from "../src/notifications/emailService";
import { MessagingLike, TRIP_NOTIFICATION_CHANNEL_ID } from "../src/notifications/pushService";
import { handleExpenseWritten, handleTripUpdated } from "../src/triggers/tripTriggers";
import { ExpenseDoc, MemberDoc, TripDoc, UserProfileDoc } from "../src/types";

interface InMemoryStore {
  trips: Map<string, TripDoc>;
  members: Map<string, Partial<MemberDoc>>;
  users: Map<string, UserProfileDoc>;
}

function createInMemoryFirestore(store: InMemoryStore): FirebaseFirestore.Firestore {
  const userUpdateSpy = vi.fn().mockResolvedValue(undefined);

  const db = {
    collection: (name: string) => {
      if (name === "trips") {
        return {
          doc: (shareToken: string) => ({
            get: async () => {
              const data = store.trips.get(shareToken);
              return { exists: data !== undefined, data: () => data };
            },
            collection: (sub: string) => {
              if (sub !== "members") {
                throw new Error(`Unexpected subcollection: ${sub}`);
              }
              return {
                doc: (memberSyncKey: string) => ({
                  get: async () => {
                    const data = store.members.get(`${shareToken}/${memberSyncKey}`);
                    return { exists: data !== undefined, data: () => data };
                  },
                }),
              };
            },
          }),
        };
      }

      if (name === "users") {
        return {
          doc: (uid: string) => ({
            __uid: uid,
            update: userUpdateSpy,
          }),
        };
      }

      throw new Error(`Unexpected collection: ${name}`);
    },
    getAll: async (...refs: Array<{ __uid?: string }>) =>
      refs.map((ref) => {
        const uid = ref.__uid ?? "";
        const data = store.users.get(uid);
        return {
          id: uid,
          exists: data !== undefined,
          data: () => data,
        };
      }),
  };

  return db as unknown as FirebaseFirestore.Firestore;
}

const disabledEmailConfig: EmailServiceConfig = {
  apiKey: "",
  fromEmail: "Oxtopus <notifications@lofrancolabs.dev>",
  appBaseUrl: "https://lofrancolabs.dev",
};

function createBaseStore(): InMemoryStore {
  return {
    trips: new Map([
      [
        "trip-rome",
        {
          shareToken: "trip-rome",
          name: "Rome Weekend",
          currencyCode: "EUR",
          memberUids: ["u1", "u2", "u3"],
          isManuallySettled: false,
        },
      ],
    ]),
    members: new Map([
      ["trip-rome/m1", { syncKey: "m1", name: "Francesco", claimedByUid: "u1" }],
      ["trip-rome/m2", { syncKey: "m2", name: "Elena", claimedByUid: "u2" }],
    ]),
    users: new Map([
      [
        "u1",
        {
          uid: "u1",
          displayName: "Francesco",
          pushNotificationsEnabled: true,
          fcmTokens: ["token-u1"],
        },
      ],
      [
        "u2",
        {
          uid: "u2",
          displayName: "Elena",
          pushNotificationsEnabled: true,
          fcmTokens: ["token-u2-a", "token-u2-a"],
        },
      ],
      [
        "u3",
        {
          uid: "u3",
          displayName: "Marco",
          pushNotificationsEnabled: false,
          fcmTokens: ["token-u3-disabled"],
        },
      ],
    ]),
  };
}

function createMessagingMock(): MessagingLike & {
  sendEachForMulticast: ReturnType<typeof vi.fn>;
} {
  return {
    sendEachForMulticast: vi.fn().mockResolvedValue({
      successCount: 1,
      failureCount: 0,
      responses: [{ success: true }],
    }),
  };
}

const baseExpense: ExpenseDoc = {
  syncKey: "exp-1",
  description: "Gelato",
  totalAmountCents: 1200,
  paidByMemberSyncKey: "m1",
  splitType: "equal",
  splits: [
    { memberSyncKey: "m1", amountCents: 600 },
    { memberSyncKey: "m2", amountCents: 600 },
  ],
  isSettlement: false,
  actorUid: "u1",
  actorName: "Francesco",
  deleted: false,
};

describe("tripTriggers end-to-end notification pipeline", () => {
  it("dispatches FCM push for expense_added to eligible recipients with Android and APNs config", async () => {
    const db = createInMemoryFirestore(createBaseStore());
    const messaging = createMessagingMock();
    const deleteFile = vi.fn().mockResolvedValue(undefined);

    await handleExpenseWritten(
      db,
      "trip-rome",
      "exp-1",
      null,
      baseExpense,
      disabledEmailConfig,
      { messagingClient: messaging, deleteFile }
    );

    expect(messaging.sendEachForMulticast).toHaveBeenCalledTimes(1);
    expect(messaging.sendEachForMulticast).toHaveBeenCalledWith({
      tokens: ["token-u2-a"],
      notification: {
        title: "Rome Weekend · New expense",
        body: 'Francesco added "Gelato" (€12.00)',
      },
      data: {
        eventType: "expense_added",
        shareToken: "trip-rome",
        tripName: "Rome Weekend",
        title: "Rome Weekend · New expense",
        body: 'Francesco added "Gelato" (€12.00)',
        expenseSyncKey: "exp-1",
      },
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
  });

  it("dispatches settlement_recorded when a new expense is marked as settlement", async () => {
    const db = createInMemoryFirestore(createBaseStore());
    const messaging = createMessagingMock();

    await handleExpenseWritten(
      db,
      "trip-rome",
      "exp-settle",
      null,
      { ...baseExpense, syncKey: "exp-settle", isSettlement: true, totalAmountCents: 2500 },
      disabledEmailConfig,
      { messagingClient: messaging, deleteFile: vi.fn().mockResolvedValue(undefined) }
    );

    expect(messaging.sendEachForMulticast).toHaveBeenCalledTimes(1);
    expect(messaging.sendEachForMulticast).toHaveBeenCalledWith(
      expect.objectContaining({
        data: expect.objectContaining({
          eventType: "settlement_recorded",
          shareToken: "trip-rome",
        }),
      })
    );
  });

  it("dispatches expense_updated only on material changes", async () => {
    const db = createInMemoryFirestore(createBaseStore());
    const messaging = createMessagingMock();
    const deleteFile = vi.fn().mockResolvedValue(undefined);

    await handleExpenseWritten(
      db,
      "trip-rome",
      "exp-1",
      baseExpense,
      { ...baseExpense, updatedAtEpochMs: 999999 },
      disabledEmailConfig,
      { messagingClient: messaging, deleteFile }
    );
    expect(messaging.sendEachForMulticast).not.toHaveBeenCalled();

    await handleExpenseWritten(
      db,
      "trip-rome",
      "exp-1",
      baseExpense,
      { ...baseExpense, totalAmountCents: 1850 },
      disabledEmailConfig,
      { messagingClient: messaging, deleteFile }
    );
    expect(messaging.sendEachForMulticast).toHaveBeenCalledTimes(1);
    expect(messaging.sendEachForMulticast).toHaveBeenCalledWith(
      expect.objectContaining({
        data: expect.objectContaining({ eventType: "expense_updated" }),
      })
    );
  });

  it("dispatches expense_deleted once on soft-delete and cleans up receipt photo", async () => {
    const db = createInMemoryFirestore(createBaseStore());
    const messaging = createMessagingMock();
    const deleteFile = vi.fn().mockResolvedValue(undefined);

    const softDeleted: ExpenseDoc = {
      ...baseExpense,
      deleted: true,
      deletedByUid: "u1",
      deletedByName: "Francesco",
      receiptPhotoStoragePath: "trips/trip-rome/receipts/exp-1.jpg",
    };

    await handleExpenseWritten(
      db,
      "trip-rome",
      "exp-1",
      baseExpense,
      softDeleted,
      disabledEmailConfig,
      { messagingClient: messaging, deleteFile }
    );

    expect(deleteFile).toHaveBeenCalledWith("trips/trip-rome/receipts/exp-1.jpg");
    expect(messaging.sendEachForMulticast).toHaveBeenCalledTimes(1);
    expect(messaging.sendEachForMulticast).toHaveBeenCalledWith(
      expect.objectContaining({
        data: expect.objectContaining({ eventType: "expense_deleted" }),
      })
    );

    // Re-writing an already deleted expense must not send another notification
    await handleExpenseWritten(
      db,
      "trip-rome",
      "exp-1",
      softDeleted,
      softDeleted,
      disabledEmailConfig,
      { messagingClient: messaging, deleteFile }
    );
    expect(messaging.sendEachForMulticast).toHaveBeenCalledTimes(1);
  });

  it("dispatches trip_settled and trip_reopened only when isManuallySettled changes", async () => {
    const store = createBaseStore();
    const db = createInMemoryFirestore(store);
    const messaging = createMessagingMock();
    const deleteFile = vi.fn().mockResolvedValue(undefined);

    const openTrip: TripDoc = {
      ...store.trips.get("trip-rome")!,
      isManuallySettled: false,
      lastActorUid: "u1",
      lastActorName: "Francesco",
    };

    // Non-settled update should not notify
    await handleTripUpdated(
      db,
      "trip-rome",
      openTrip,
      { ...openTrip, name: "Rome Trip Renamed" },
      disabledEmailConfig,
      { messagingClient: messaging, deleteFile }
    );
    expect(messaging.sendEachForMulticast).not.toHaveBeenCalled();

    const settledTrip: TripDoc = { ...openTrip, isManuallySettled: true };
    await handleTripUpdated(db, "trip-rome", openTrip, settledTrip, disabledEmailConfig, {
      messagingClient: messaging,
      deleteFile,
    });
    expect(messaging.sendEachForMulticast).toHaveBeenNthCalledWith(
      1,
      expect.objectContaining({
        data: expect.objectContaining({ eventType: "trip_settled" }),
      })
    );

    await handleTripUpdated(db, "trip-rome", settledTrip, openTrip, disabledEmailConfig, {
      messagingClient: messaging,
      deleteFile,
    });
    expect(messaging.sendEachForMulticast).toHaveBeenNthCalledWith(
      2,
      expect.objectContaining({
        data: expect.objectContaining({ eventType: "trip_reopened" }),
      })
    );
  });

  it("skips push notifications when actor is the only trip member", async () => {
    const store = createBaseStore();
    store.trips.set("trip-solo", {
      shareToken: "trip-solo",
      name: "Solo Trip",
      currencyCode: "EUR",
      memberUids: ["u1"],
      isManuallySettled: false,
    });
    const db = createInMemoryFirestore(store);
    const messaging = createMessagingMock();

    await handleExpenseWritten(
      db,
      "trip-solo",
      "exp-solo",
      null,
      baseExpense,
      disabledEmailConfig,
      { messagingClient: messaging, deleteFile: vi.fn().mockResolvedValue(undefined) }
    );

    expect(messaging.sendEachForMulticast).not.toHaveBeenCalled();
  });

  it("uses per-expense currencyCode for notifications and triggers on currency-only edits", async () => {
    const db = createInMemoryFirestore(createBaseStore());
    const messaging = createMessagingMock();
    const deleteFile = vi.fn().mockResolvedValue(undefined);

    const jpyExpense: ExpenseDoc = {
      ...baseExpense,
      syncKey: "exp-jpy",
      description: "Ramen",
      totalAmountCents: 250000,
      currencyCode: "JPY",
    };

    await handleExpenseWritten(db, "trip-rome", "exp-jpy", null, jpyExpense, disabledEmailConfig, {
      messagingClient: messaging,
      deleteFile,
    });

    expect(messaging.sendEachForMulticast).toHaveBeenCalledTimes(1);
    expect(messaging.sendEachForMulticast).toHaveBeenNthCalledWith(
      1,
      expect.objectContaining({
        notification: {
          title: "Rome Weekend · New expense",
          body: 'Francesco added "Ramen" (¥2,500)',
        },
      })
    );

    await handleExpenseWritten(
      db,
      "trip-rome",
      "exp-jpy",
      jpyExpense,
      { ...jpyExpense, currencyCode: "USD" },
      disabledEmailConfig,
      { messagingClient: messaging, deleteFile }
    );
    expect(messaging.sendEachForMulticast).toHaveBeenCalledTimes(2);
    expect(messaging.sendEachForMulticast).toHaveBeenNthCalledWith(
      2,
      expect.objectContaining({
        notification: {
          title: "Rome Weekend · Expense updated",
          body: 'Francesco updated "Ramen" ($2,500.00)',
        },
      })
    );
  });

  it("ignores split order permutations and silentUpdate=true on expense updates", async () => {
    const db = createInMemoryFirestore(createBaseStore());
    const messaging = createMessagingMock();
    const deleteFile = vi.fn().mockResolvedValue(undefined);

    const reorderedSplits: ExpenseDoc = {
      ...baseExpense,
      splits: [...baseExpense.splits].reverse(),
    };
    await handleExpenseWritten(
      db,
      "trip-rome",
      "exp-1",
      baseExpense,
      reorderedSplits,
      disabledEmailConfig,
      { messagingClient: messaging, deleteFile }
    );
    expect(messaging.sendEachForMulticast).not.toHaveBeenCalled();

    await handleExpenseWritten(
      db,
      "trip-rome",
      "exp-1",
      baseExpense,
      { ...baseExpense, totalAmountCents: 1850, silentUpdate: true },
      disabledEmailConfig,
      { messagingClient: messaging, deleteFile }
    );
    expect(messaging.sendEachForMulticast).not.toHaveBeenCalled();
  });

  it("attributes expense_added to the actor rather than paidByName", async () => {
    const db = createInMemoryFirestore(createBaseStore());
    const messaging = createMessagingMock();
    const deleteFile = vi.fn().mockResolvedValue(undefined);

    await handleExpenseWritten(
      db,
      "trip-rome",
      "exp-other-payer",
      null,
      {
        ...baseExpense,
        syncKey: "exp-other-payer",
        paidByMemberSyncKey: "m2",
        actorUid: "u1",
        actorName: "Francesco",
      },
      disabledEmailConfig,
      { messagingClient: messaging, deleteFile }
    );

    expect(messaging.sendEachForMulticast).toHaveBeenCalledWith(
      expect.objectContaining({
        notification: {
          title: "Rome Weekend · New expense",
          body: 'Francesco added "Gelato" (€12.00)',
        },
      })
    );
  });

  it("respects per-event push preferences across expense_added and expense_updated", async () => {
    const store = createBaseStore();
    store.users.set("u2", {
      uid: "u2",
      displayName: "Elena",
      pushNotificationsEnabled: true,
      fcmTokens: ["token-u2-a"],
      pushNotificationPreferences: {
        expense_added: true,
        expense_updated: false,
      },
    });
    const db = createInMemoryFirestore(store);
    const messaging = createMessagingMock();
    const deleteFile = vi.fn().mockResolvedValue(undefined);

    await handleExpenseWritten(db, "trip-rome", "exp-1", null, baseExpense, disabledEmailConfig, {
      messagingClient: messaging,
      deleteFile,
    });
    expect(messaging.sendEachForMulticast).toHaveBeenCalledTimes(1);

    const updatedExpense: ExpenseDoc = {
      ...baseExpense,
      totalAmountCents: 3000,
    };
    await handleExpenseWritten(
      db,
      "trip-rome",
      "exp-1",
      baseExpense,
      updatedExpense,
      disabledEmailConfig,
      { messagingClient: messaging, deleteFile }
    );
    expect(messaging.sendEachForMulticast).toHaveBeenCalledTimes(1);
  });
});
