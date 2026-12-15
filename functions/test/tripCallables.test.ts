import { describe, expect, it } from "vitest";
import {
  executeJoinTripTransaction,
  executeLeaveTripTransaction,
  executeRemoveTripMemberTransaction,
  JoinTripTransactionStore,
  LeaveTripTransactionStore,
  RemoveTripMemberTransactionStore,
} from "../src/callables/tripCallables";
import { ExpenseDoc, MemberDoc, TripActivityLogDoc, TripDoc } from "../src/types";

function createInMemoryStore(initialTrip: TripDoc | null, initialMembers: MemberDoc[] = []) {
  let trip: TripDoc | null = initialTrip ? { ...initialTrip, memberUids: [...initialTrip.memberUids] } : null;
  const members = new Map<string, Partial<MemberDoc>>(
    initialMembers.map((m) => [m.syncKey, { ...m }])
  );
  const activityLogs = new Map<string, TripActivityLogDoc>();
  let tripUpdates = 0;

  const store: JoinTripTransactionStore = {
    async getTrip() {
      return trip;
    },
    async findClaimedMemberByUid(uid: string) {
      for (const member of members.values()) {
        if (member.claimedByUid === uid) {
          return member;
        }
      }
      return null;
    },
    async getMemberBySyncKey(syncKey: string) {
      return members.get(syncKey) ?? null;
    },
    setMember(syncKey: string, data: Partial<MemberDoc>) {
      const existing = members.get(syncKey) ?? {};
      members.set(syncKey, { ...existing, ...data });
    },
    updateTrip(data: Partial<TripDoc>) {
      tripUpdates += 1;
      if (trip) {
        trip = { ...trip, ...data };
      }
    },
    setActivityLog(syncKey: string, data: TripActivityLogDoc) {
      activityLogs.set(syncKey, data);
    },
  };

  return {
    store,
    getTrip: () => trip,
    getMembers: () => Array.from(members.values()),
    getActivityLogs: () => Array.from(activityLogs.values()),
    getTripUpdates: () => tripUpdates,
  };
}

function makeBaseTrip(memberUids: string[] = ["creator-uid"]): TripDoc {
  return {
    shareToken: "trip-share-token-123",
    name: "Rome Weekend",
    iconKey: "PLANE",
    colorKey: "MINT",
    currencyCode: "EUR",
    simplifyDebts: true,
    isManuallySettled: false,
    createdAtEpochMs: 1_700_000_000_000,
    updatedAtEpochMs: 1_700_000_000_000,
    memberUids,
  };
}

describe("executeJoinTripTransaction", () => {
  it("creates member doc, adds uid, and sets shouldNotify=true on first-time join", async () => {
    const mem = createInMemoryStore(makeBaseTrip(["creator-uid"]), [
      { syncKey: "m-creator", name: "Alex", avatarColorKey: "SAND", claimedByUid: "creator-uid" },
    ]);

    const result = await executeJoinTripTransaction(
      mem.store,
      {
        uid: "elena-uid",
        shareToken: "trip-share-token-123",
        claimedMemberSyncKey: null,
        newMemberName: "Elena",
        newMemberColor: "MINT",
        newMemberSyncKey: "m-elena-1",
      },
      1_700_000_010_000
    );

    expect(result.shouldNotify).toBe(true);
    expect(result.joinedMemberName).toBe("Elena");
    expect(result.updatedMemberUids).toEqual(["creator-uid", "elena-uid"]);
    expect(mem.getMembers()).toHaveLength(2);
    expect(mem.getMembers().find((m) => m.syncKey === "m-elena-1")?.claimedByUid).toBe("elena-uid");
    expect(mem.getTripUpdates()).toBe(1);
    expect(mem.getActivityLogs()).toHaveLength(1);
    expect(mem.getActivityLogs()[0]).toMatchObject({
      eventType: "member_joined",
      actorUid: "elena-uid",
      actorMemberSyncKey: "m-elena-1",
      actorName: "Elena",
      createdAtEpochMs: 1_700_000_010_000,
    });
  });

  it("does not create a second member doc or update tripRef when already joined with claimedByUid", async () => {
    const mem = createInMemoryStore(makeBaseTrip(["creator-uid", "elena-uid"]), [
      { syncKey: "m-creator", name: "Alex", avatarColorKey: "SAND", claimedByUid: "creator-uid" },
      { syncKey: "m-elena-1", name: "Elena", avatarColorKey: "MINT", claimedByUid: "elena-uid" },
    ]);

    const result = await executeJoinTripTransaction(
      mem.store,
      {
        uid: "elena-uid",
        shareToken: "trip-share-token-123",
        claimedMemberSyncKey: null,
        newMemberName: "Elena",
        newMemberColor: "MINT",
        newMemberSyncKey: "m-elena-2",
      },
      1_700_000_020_000
    );

    expect(result.shouldNotify).toBe(false);
    expect(result.joinedMemberName).toBe("Elena");
    expect(result.updatedMemberUids).toEqual(["creator-uid", "elena-uid"]);
    expect(mem.getMembers()).toHaveLength(2);
    expect(mem.getMembers().find((m) => m.syncKey === "m-elena-2")).toBeUndefined();
    expect(mem.getTripUpdates()).toBe(0);
  });

  it("does not claim a second member doc when uid already owns a member doc", async () => {
    const mem = createInMemoryStore(makeBaseTrip(["creator-uid", "elena-uid"]), [
      { syncKey: "m-creator", name: "Alex", avatarColorKey: "SAND", claimedByUid: "creator-uid" },
      { syncKey: "m-elena-1", name: "Elena", avatarColorKey: "MINT", claimedByUid: "elena-uid" },
      { syncKey: "m-unclaimed", name: "Marco", avatarColorKey: "CORAL" },
    ]);

    const result = await executeJoinTripTransaction(
      mem.store,
      {
        uid: "elena-uid",
        shareToken: "trip-share-token-123",
        claimedMemberSyncKey: "m-unclaimed",
        newMemberName: null,
        newMemberColor: "MINT",
        newMemberSyncKey: null,
      },
      1_700_000_030_000
    );

    expect(result.shouldNotify).toBe(false);
    expect(result.joinedMemberName).toBe("Elena");
    expect(mem.getMembers().find((m) => m.syncKey === "m-unclaimed")?.claimedByUid).toBeUndefined();
    expect(mem.getTripUpdates()).toBe(0);
  });

  it("re-adds uid and reuses existing member doc when re-joining after leaving", async () => {
    const mem = createInMemoryStore(makeBaseTrip(["creator-uid"]), [
      { syncKey: "m-creator", name: "Alex", avatarColorKey: "SAND", claimedByUid: "creator-uid" },
      { syncKey: "m-elena-1", name: "Elena", avatarColorKey: "MINT", claimedByUid: "elena-uid" },
    ]);

    const result = await executeJoinTripTransaction(
      mem.store,
      {
        uid: "elena-uid",
        shareToken: "trip-share-token-123",
        claimedMemberSyncKey: null,
        newMemberName: "Elena New",
        newMemberColor: "CORAL",
        newMemberSyncKey: "m-elena-2",
      },
      1_700_000_040_000
    );

    expect(result.shouldNotify).toBe(true);
    expect(result.joinedMemberName).toBe("Elena");
    expect(result.updatedMemberUids).toEqual(["creator-uid", "elena-uid"]);
    expect(mem.getMembers()).toHaveLength(2);
    expect(mem.getMembers().find((m) => m.syncKey === "m-elena-2")).toBeUndefined();
    expect(mem.getTripUpdates()).toBe(1);
  });

  it("does not create a duplicate member doc when uid is already in memberUids without a claimed doc", async () => {
    const mem = createInMemoryStore(makeBaseTrip(["creator-uid", "elena-uid"]), [
      { syncKey: "m-creator", name: "Alex", avatarColorKey: "SAND", claimedByUid: "creator-uid" },
    ]);

    const result = await executeJoinTripTransaction(
      mem.store,
      {
        uid: "elena-uid",
        shareToken: "trip-share-token-123",
        claimedMemberSyncKey: null,
        newMemberName: "Elena",
        newMemberColor: "MINT",
        newMemberSyncKey: "m-elena-2",
      },
      1_700_000_050_000
    );

    expect(result.shouldNotify).toBe(false);
    expect(mem.getMembers()).toHaveLength(1);
    expect(mem.getMembers().find((m) => m.syncKey === "m-elena-2")).toBeUndefined();
    expect(mem.getTripUpdates()).toBe(0);
    expect(mem.getActivityLogs()).toHaveLength(0);
  });

  it("rejects claiming a member slot already claimed by another uid", async () => {
    const mem = createInMemoryStore(makeBaseTrip(["creator-uid", "elena-uid"]), [
      { syncKey: "m-creator", name: "Alex", avatarColorKey: "SAND", claimedByUid: "creator-uid" },
      { syncKey: "m-elena", name: "Elena", avatarColorKey: "MINT", claimedByUid: "elena-uid" },
    ]);

    await expect(
      executeJoinTripTransaction(mem.store, {
        uid: "marco-uid",
        shareToken: "trip-share-token-123",
        claimedMemberSyncKey: "m-elena",
        newMemberName: null,
        newMemberColor: "MINT",
        newMemberSyncKey: null,
      })
    ).rejects.toThrow("already been claimed");
  });
});

describe("executeLeaveTripTransaction", () => {
  function createLeaveStore(
    initialTrip: TripDoc | null,
    initialMembers: MemberDoc[] = [],
    userDisplayNames: Record<string, string> = {},
    initialExpenses: Partial<ExpenseDoc>[] = []
  ) {
    let trip: TripDoc | null = initialTrip ? { ...initialTrip, memberUids: [...initialTrip.memberUids] } : null;
    const members = new Map<string, Partial<MemberDoc>>(
      initialMembers.map((m) => [m.syncKey, { ...m }])
    );
    const activityLogs = new Map<string, TripActivityLogDoc>();
    let deleted = false;

    const store: LeaveTripTransactionStore = {
      async getTrip() {
        return trip;
      },
      async findClaimedMemberByUid(uid: string) {
        for (const member of members.values()) {
          if (member.claimedByUid === uid) {
            return member;
          }
        }
        return null;
      },
      async getUserDisplayName(uid: string) {
        return userDisplayNames[uid] ?? null;
      },
      async hasActiveExpensesForMember(memberSyncKey: string) {
        return initialExpenses.some((exp) => {
          if (exp.deleted === true) return false;
          if (exp.paidByMemberSyncKey === memberSyncKey) return true;
          return (
            Array.isArray(exp.splits) &&
            exp.splits.some(
              (s) => s.memberSyncKey === memberSyncKey && (s.owedAmountCents ?? 0) > 0
            )
          );
        });
      },
      deleteTrip() {
        deleted = true;
        trip = null;
      },
      deleteMember(memberSyncKey: string) {
        members.delete(memberSyncKey);
      },
      markMemberLeft(memberSyncKey: string, now: number) {
        const existing = members.get(memberSyncKey);
        if (existing) {
          members.set(memberSyncKey, {
            ...existing,
            claimedByUid: null,
            leftTrip: true,
            updatedAtEpochMs: now,
          });
        }
      },
      removeMemberUid(uid: string, now: number) {
        if (trip) {
          trip = {
            ...trip,
            memberUids: trip.memberUids.filter((id) => id !== uid),
            updatedAtEpochMs: now,
          };
        }
      },
      setActivityLog(syncKey: string, data: TripActivityLogDoc) {
        activityLogs.set(syncKey, data);
      },
    };

    return {
      store,
      getTrip: () => trip,
      getMember: (syncKey: string) => members.get(syncKey),
      isDeleted: () => deleted,
      getActivityLogs: () => Array.from(activityLogs.values()),
    };
  }

  it("deletes member doc, records activity log, and requests notification when leaving with no active expenses", async () => {
    const mem = createLeaveStore(
      makeBaseTrip(["creator-uid", "elena-uid"]),
      [
        { syncKey: "m-creator", name: "Alex", avatarColorKey: "SAND", claimedByUid: "creator-uid" },
        { syncKey: "m-elena", name: "Elena", avatarColorKey: "MINT", claimedByUid: "elena-uid" },
      ]
    );

    const result = await executeLeaveTripTransaction(mem.store, "elena-uid", 1_700_000_090_000);

    expect(result).toEqual({
      deleted: false,
      remainingMembers: 1,
      shouldNotify: true,
      tripName: "Rome Weekend",
      currencyCode: "EUR",
      leftMemberName: "Elena",
      remainingMemberUids: ["creator-uid"],
    });
    expect(mem.isDeleted()).toBe(false);
    expect(mem.getTrip()?.memberUids).toEqual(["creator-uid"]);
    expect(mem.getMember("m-elena")).toBeUndefined();
    expect(mem.getActivityLogs()).toHaveLength(1);
    expect(mem.getActivityLogs()[0]).toMatchObject({
      eventType: "member_left",
      actorUid: "elena-uid",
      actorMemberSyncKey: "m-elena",
      actorName: "Elena",
      createdAtEpochMs: 1_700_000_090_000,
    });
  });

  it("marks member as leftTrip when they have active expenses (as payer or split participant)", async () => {
    const memAsPayer = createLeaveStore(
      makeBaseTrip(["creator-uid", "elena-uid"]),
      [
        { syncKey: "m-creator", name: "Alex", avatarColorKey: "SAND", claimedByUid: "creator-uid" },
        { syncKey: "m-elena", name: "Elena", avatarColorKey: "MINT", claimedByUid: "elena-uid" },
      ],
      {},
      [
        {
          syncKey: "exp-1",
          paidByMemberSyncKey: "m-elena",
          deleted: false,
          splits: [{ memberSyncKey: "m-creator", owedAmountCents: 1000 }],
        },
      ]
    );

    const resPayer = await executeLeaveTripTransaction(memAsPayer.store, "elena-uid", 1_700_000_091_000);
    expect(resPayer.shouldNotify).toBe(true);
    expect(memAsPayer.getMember("m-elena")).toMatchObject({
      syncKey: "m-elena",
      name: "Elena",
      claimedByUid: null,
      leftTrip: true,
      updatedAtEpochMs: 1_700_000_091_000,
    });

    const memAsSplit = createLeaveStore(
      makeBaseTrip(["creator-uid", "elena-uid"]),
      [
        { syncKey: "m-creator", name: "Alex", avatarColorKey: "SAND", claimedByUid: "creator-uid" },
        { syncKey: "m-elena", name: "Elena", avatarColorKey: "MINT", claimedByUid: "elena-uid" },
      ],
      {},
      [
        {
          syncKey: "exp-2",
          paidByMemberSyncKey: "m-creator",
          deleted: false,
          splits: [{ memberSyncKey: "m-elena", owedAmountCents: 500 }],
        },
      ]
    );

    await executeLeaveTripTransaction(memAsSplit.store, "elena-uid", 1_700_000_092_000);
    expect(memAsSplit.getMember("m-elena")).toMatchObject({
      claimedByUid: null,
      leftTrip: true,
    });
  });

  it("deletes the trip without writing an activity log or notifying when the last member leaves", async () => {
    const mem = createLeaveStore(makeBaseTrip(["creator-uid"]), [
      { syncKey: "m-creator", name: "Alex", avatarColorKey: "SAND", claimedByUid: "creator-uid" },
    ]);

    const result = await executeLeaveTripTransaction(mem.store, "creator-uid", 1_700_000_095_000);

    expect(result).toEqual({
      deleted: true,
      remainingMembers: 0,
      shouldNotify: false,
      tripName: "Rome Weekend",
      currencyCode: "EUR",
      leftMemberName: "",
      remainingMemberUids: [],
    });
    expect(mem.isDeleted()).toBe(true);
    expect(mem.getActivityLogs()).toHaveLength(0);
  });

  it("rejects non-members trying to leave a trip", async () => {
    const mem = createLeaveStore(makeBaseTrip(["creator-uid"]), [
      { syncKey: "m-creator", name: "Alex", avatarColorKey: "SAND", claimedByUid: "creator-uid" },
    ]);

    await expect(executeLeaveTripTransaction(mem.store, "outsider-uid")).rejects.toThrow(
      "not a member"
    );
    expect(mem.isDeleted()).toBe(false);
    expect(mem.getTrip()?.memberUids).toEqual(["creator-uid"]);
  });
});

describe("executeRemoveTripMemberTransaction", () => {
  it("deletes member doc and revokes claimedByUid from trip memberUids", async () => {
    let trip: TripDoc | null = makeBaseTrip(["creator-uid", "elena-uid"]);
    const members = new Map<string, Partial<MemberDoc>>([
      ["m-creator", { syncKey: "m-creator", name: "Alex", claimedByUid: "creator-uid" }],
      ["m-elena", { syncKey: "m-elena", name: "Elena", claimedByUid: "elena-uid" }],
    ]);

    const store: RemoveTripMemberTransactionStore = {
      async getTrip() {
        return trip;
      },
      async getMemberBySyncKey(syncKey: string) {
        return members.get(syncKey) ?? null;
      },
      deleteMember(syncKey: string) {
        members.delete(syncKey);
      },
      updateTripMemberUids(memberUids: string[], now: number) {
        if (trip) {
          trip = { ...trip, memberUids, updatedAtEpochMs: now };
        }
      },
    };

    const result = await executeRemoveTripMemberTransaction(
      store,
      "creator-uid",
      "m-elena",
      1_700_000_100_000
    );

    expect(result).toEqual({ removed: true, removedUid: "elena-uid" });
    expect(members.has("m-elena")).toBe(false);
    expect(trip?.memberUids).toEqual(["creator-uid"]);
  });
});
