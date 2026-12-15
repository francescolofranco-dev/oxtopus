import { FieldValue, getFirestore } from "firebase-admin/firestore";
import * as logger from "firebase-functions/logger";
import { HttpsError, onCall } from "firebase-functions/v2/https";
import { getEmailConfig, RESEND_API_KEY } from "../config";
import { dispatchTripNotification } from "../notifications/dispatcher";
import { ExpenseDoc, MemberDoc, TripActivityLogDoc, TripDoc } from "../types";

interface JoinTripRequest {
  shareToken?: unknown;
  claimedMemberSyncKey?: unknown;
  newMemberName?: unknown;
  newMemberColor?: unknown;
  newMemberSyncKey?: unknown;
}

interface LeaveTripRequest {
  shareToken?: unknown;
}

interface RemoveTripMemberRequest {
  shareToken?: unknown;
  memberSyncKey?: unknown;
}

export interface JoinTripInput {
  uid: string;
  shareToken: string;
  claimedMemberSyncKey: string | null;
  newMemberName: string | null;
  newMemberColor: string;
  newMemberSyncKey: string | null;
}

export interface JoinTripTransactionStore {
  getTrip(): Promise<TripDoc | null>;
  findClaimedMemberByUid(uid: string): Promise<Partial<MemberDoc> | null>;
  getMemberBySyncKey(syncKey: string): Promise<Partial<MemberDoc> | null>;
  setMember(syncKey: string, data: Partial<MemberDoc>): void;
  updateTrip(data: Partial<TripDoc>): void;
  setActivityLog?(syncKey: string, data: TripActivityLogDoc): void;
}

export interface JoinTripTransactionResult {
  trip: TripDoc;
  shouldNotify: boolean;
  joinedMemberName: string;
  joinedMemberSyncKey: string | null;
  updatedMemberUids: string[];
}

export interface LeaveTripTransactionStore {
  getTrip(): Promise<TripDoc | null>;
  findClaimedMemberByUid(uid: string): Promise<Partial<MemberDoc> | null>;
  getUserDisplayName(uid: string): Promise<string | null>;
  hasActiveExpensesForMember(memberSyncKey: string): Promise<boolean>;
  deleteTrip(): void;
  deleteMember(memberSyncKey: string): void;
  markMemberLeft(memberSyncKey: string, now: number): void;
  removeMemberUid(uid: string, now: number): void;
  setActivityLog?(syncKey: string, data: TripActivityLogDoc): void;
}

export interface LeaveTripTransactionResult {
  deleted: boolean;
  remainingMembers: number;
  shouldNotify: boolean;
  tripName: string;
  currencyCode: string;
  leftMemberName: string;
  remainingMemberUids: string[];
}

export interface RemoveTripMemberTransactionStore {
  getTrip(): Promise<TripDoc | null>;
  getMemberBySyncKey(syncKey: string): Promise<Partial<MemberDoc> | null>;
  deleteMember(syncKey: string): void;
  updateTripMemberUids(memberUids: string[], now: number): void;
}

export interface RemoveTripMemberTransactionResult {
  removed: boolean;
  removedUid: string | null;
}

export async function executeJoinTripTransaction(
  store: JoinTripTransactionStore,
  input: JoinTripInput,
  now: number = Date.now()
): Promise<JoinTripTransactionResult> {
  const {
    uid,
    claimedMemberSyncKey,
    newMemberName,
    newMemberColor,
    newMemberSyncKey,
  } = input;

  const trip = await store.getTrip();
  if (!trip) {
    throw new HttpsError("not-found", "Trip not found in cloud yet.");
  }

  const currentMemberUids = Array.isArray(trip.memberUids) ? trip.memberUids : [];
  const wasAlreadyMember = currentMemberUids.includes(uid);
  const existingClaimed = await store.findClaimedMemberByUid(uid);

  if (existingClaimed) {
    const joinedMemberName = existingClaimed.name || newMemberName || "A friend";
    const joinedMemberSyncKey = existingClaimed.syncKey ?? null;
    if (wasAlreadyMember) {
      return {
        trip,
        shouldNotify: false,
        joinedMemberName,
        joinedMemberSyncKey,
        updatedMemberUids: currentMemberUids,
      };
    }

    const updatedMemberUids = [...currentMemberUids, uid];
    store.updateTrip({
      memberUids: updatedMemberUids,
      updatedAtEpochMs: now,
      lastActorUid: uid,
      lastActorName: joinedMemberName,
    });
    const joinLogKey = `join_${uid}_${now}`;
    store.setActivityLog?.(joinLogKey, {
      syncKey: joinLogKey,
      eventType: "member_joined",
      actorMemberSyncKey: joinedMemberSyncKey,
      actorUid: uid,
      actorName: joinedMemberName,
      title: joinedMemberName,
      detail: "Joined via invite link",
      amountCents: null,
      currencyCode: null,
      relatedExpenseSyncKey: null,
      createdAtEpochMs: now,
    });
    return {
      trip: {
        ...trip,
        memberUids: updatedMemberUids,
        updatedAtEpochMs: now,
      },
      shouldNotify: true,
      joinedMemberName,
      joinedMemberSyncKey,
      updatedMemberUids,
    };
  }

  let joinedMemberName = newMemberName ?? "A friend";
  let joinedMemberSyncKey: string | null = null;

  if (wasAlreadyMember) {
    if (claimedMemberSyncKey) {
      const existingMember = await store.getMemberBySyncKey(claimedMemberSyncKey);
      if (existingMember?.claimedByUid && existingMember.claimedByUid !== uid) {
        throw new HttpsError(
          "already-exists",
          "That member has already been claimed by another participant."
        );
      }
      if (existingMember && (!existingMember.claimedByUid || existingMember.claimedByUid === uid)) {
        joinedMemberName = existingMember.name || joinedMemberName;
        joinedMemberSyncKey = claimedMemberSyncKey;
        store.setMember(claimedMemberSyncKey, {
          claimedByUid: uid,
          leftTrip: false,
          updatedAtEpochMs: now,
        });
      }
    }

    return {
      trip,
      shouldNotify: false,
      joinedMemberName,
      joinedMemberSyncKey,
      updatedMemberUids: currentMemberUids,
    };
  }

  const updatedMemberUids = [...currentMemberUids, uid];

  if (claimedMemberSyncKey) {
    const existingMember = await store.getMemberBySyncKey(claimedMemberSyncKey);
    if (existingMember?.claimedByUid && existingMember.claimedByUid !== uid) {
      throw new HttpsError(
        "already-exists",
        "That member has already been claimed by another participant."
      );
    }
    if (existingMember && (!existingMember.claimedByUid || existingMember.claimedByUid === uid)) {
      joinedMemberName = existingMember.name || joinedMemberName;
      joinedMemberSyncKey = claimedMemberSyncKey;
      store.setMember(claimedMemberSyncKey, {
        claimedByUid: uid,
        leftTrip: false,
        updatedAtEpochMs: now,
      });
    }
  } else if (newMemberName && newMemberSyncKey) {
    joinedMemberSyncKey = newMemberSyncKey;
    const newMemberDoc: MemberDoc = {
      syncKey: newMemberSyncKey,
      name: newMemberName,
      avatarColorKey: newMemberColor,
      claimedByUid: uid,
      updatedAtEpochMs: now,
    };
    store.setMember(newMemberSyncKey, newMemberDoc);
  }

  store.updateTrip({
    memberUids: updatedMemberUids,
    updatedAtEpochMs: now,
    lastActorUid: uid,
    lastActorName: joinedMemberName,
  });

  const joinLogKey = `join_${uid}_${now}`;
  store.setActivityLog?.(joinLogKey, {
    syncKey: joinLogKey,
    eventType: "member_joined",
    actorMemberSyncKey: joinedMemberSyncKey,
    actorUid: uid,
    actorName: joinedMemberName,
    title: joinedMemberName,
    detail: "Joined via invite link",
    amountCents: null,
    currencyCode: null,
    relatedExpenseSyncKey: null,
    createdAtEpochMs: now,
  });

  return {
    trip: {
      ...trip,
      memberUids: updatedMemberUids,
      updatedAtEpochMs: now,
    },
    shouldNotify: true,
    joinedMemberName,
    joinedMemberSyncKey,
    updatedMemberUids,
  };
}

export async function executeLeaveTripTransaction(
  store: LeaveTripTransactionStore,
  uid: string,
  now: number = Date.now()
): Promise<LeaveTripTransactionResult> {
  const trip = await store.getTrip();
  if (!trip) {
    return {
      deleted: false,
      remainingMembers: 0,
      shouldNotify: false,
      tripName: "",
      currencyCode: "EUR",
      leftMemberName: "",
      remainingMemberUids: [],
    };
  }

  const currentUids = Array.isArray(trip.memberUids) ? trip.memberUids : [];
  const wasMember = currentUids.includes(uid);
  if (!wasMember) {
    throw new HttpsError("permission-denied", "You are not a member of this trip.");
  }

  const remaining = currentUids.filter((id) => id !== uid);

  if (remaining.length === 0) {
    store.deleteTrip();
    return {
      deleted: true,
      remainingMembers: 0,
      shouldNotify: false,
      tripName: trip.name,
      currencyCode: trip.currencyCode || "EUR",
      leftMemberName: "",
      remainingMemberUids: [],
    };
  }

  // Perform all reads before any writes (Firestore transaction requirement).
  const claimed = await store.findClaimedMemberByUid(uid);
  const fallbackDisplayName = claimed?.name?.trim()
    ? null
    : await store.getUserDisplayName(uid);
  const hasExpenses = claimed?.syncKey
    ? await store.hasActiveExpensesForMember(claimed.syncKey)
    : false;

  const actorName = claimed?.name?.trim() || fallbackDisplayName?.trim() || "A member";

  if (claimed?.syncKey) {
    if (hasExpenses) {
      store.markMemberLeft(claimed.syncKey, now);
    } else {
      store.deleteMember(claimed.syncKey);
    }
  }

  const leaveLogKey = `leave_${uid}_${now}`;
  store.setActivityLog?.(leaveLogKey, {
    syncKey: leaveLogKey,
    eventType: "member_left",
    actorMemberSyncKey: claimed?.syncKey ?? null,
    actorUid: uid,
    actorName,
    title: actorName,
    detail: "Left the trip",
    amountCents: null,
    currencyCode: null,
    relatedExpenseSyncKey: null,
    createdAtEpochMs: now,
  });

  store.removeMemberUid(uid, now);
  return {
    deleted: false,
    remainingMembers: remaining.length,
    shouldNotify: true,
    tripName: trip.name,
    currencyCode: trip.currencyCode || "EUR",
    leftMemberName: actorName,
    remainingMemberUids: remaining,
  };
}

export async function executeRemoveTripMemberTransaction(
  store: RemoveTripMemberTransactionStore,
  actorUid: string,
  memberSyncKey: string,
  now: number = Date.now()
): Promise<RemoveTripMemberTransactionResult> {
  const trip = await store.getTrip();
  if (!trip) {
    throw new HttpsError("not-found", "Trip not found.");
  }

  const currentUids = Array.isArray(trip.memberUids) ? trip.memberUids : [];
  if (!currentUids.includes(actorUid)) {
    throw new HttpsError("permission-denied", "You are not a member of this trip.");
  }

  const member = await store.getMemberBySyncKey(memberSyncKey);
  if (!member) {
    return { removed: false, removedUid: null };
  }

  store.deleteMember(memberSyncKey);

  const claimedUid = member.claimedByUid?.trim() || null;
  if (claimedUid && claimedUid !== actorUid && currentUids.includes(claimedUid)) {
    const remainingUids = currentUids.filter((id) => id !== claimedUid);
    if (remainingUids.length >= 1) {
      store.updateTripMemberUids(remainingUids, now);
    }
    return { removed: true, removedUid: claimedUid };
  }

  return { removed: true, removedUid: null };
}

export const joinTrip = onCall({ secrets: [RESEND_API_KEY] }, async (request) => {
  const uid = request.auth?.uid;
  if (!uid) {
    throw new HttpsError("unauthenticated", "Authentication is required to join a trip.");
  }

  const data = (request.data ?? {}) as JoinTripRequest;
  const shareToken = typeof data.shareToken === "string" ? data.shareToken.trim() : "";
  if (shareToken.length < 10) {
    throw new HttpsError("invalid-argument", "A valid trip shareToken is required.");
  }

  const claimedMemberSyncKey =
    typeof data.claimedMemberSyncKey === "string" && data.claimedMemberSyncKey.trim().length > 0
      ? data.claimedMemberSyncKey.trim()
      : null;
  const newMemberName =
    typeof data.newMemberName === "string" && data.newMemberName.trim().length > 0
      ? data.newMemberName.trim().slice(0, 80)
      : null;
  const newMemberColor =
    typeof data.newMemberColor === "string" && data.newMemberColor.trim().length > 0
      ? data.newMemberColor.trim().toUpperCase()
      : "MINT";
  const newMemberSyncKey =
    typeof data.newMemberSyncKey === "string" && data.newMemberSyncKey.trim().length > 0
      ? data.newMemberSyncKey.trim()
      : null;

  const db = getFirestore();
  const tripRef = db.collection("trips").doc(shareToken);

  const txResult = await db.runTransaction(async (tx) => {
    const store: JoinTripTransactionStore = {
      async getTrip() {
        const tripSnap = await tx.get(tripRef);
        return tripSnap.exists ? (tripSnap.data() as TripDoc) : null;
      },
      async findClaimedMemberByUid(targetUid: string) {
        const snap = await tx.get(
          tripRef.collection("members").where("claimedByUid", "==", targetUid).limit(1)
        );
        return snap.empty ? null : (snap.docs[0].data() as Partial<MemberDoc>);
      },
      async getMemberBySyncKey(syncKey: string) {
        const memberSnap = await tx.get(tripRef.collection("members").doc(syncKey));
        return memberSnap.exists ? (memberSnap.data() as Partial<MemberDoc>) : null;
      },
      setMember(syncKey: string, memberData: Partial<MemberDoc>) {
        tx.set(tripRef.collection("members").doc(syncKey), memberData, { merge: true });
      },
      updateTrip(tripData: Partial<TripDoc>) {
        tx.update(tripRef, tripData);
      },
      setActivityLog(syncKey: string, logData: TripActivityLogDoc) {
        tx.set(tripRef.collection("activity").doc(syncKey), logData, { merge: true });
      },
    };

    return executeJoinTripTransaction(store, {
      uid,
      shareToken,
      claimedMemberSyncKey,
      newMemberName,
      newMemberColor,
      newMemberSyncKey,
    });
  });

  const [membersSnap, expensesSnap, activitySnap] = await Promise.all([
    tripRef.collection("members").get(),
    tripRef.collection("expenses").get(),
    tripRef.collection("activity").get(),
  ]);

  const members = membersSnap.docs.map((doc) => doc.data() as MemberDoc);
  const expenses = expensesSnap.docs
    .map((doc) => doc.data() as ExpenseDoc)
    .filter((exp) => exp.deleted !== true);
  const activityLogs = activitySnap.docs.map((doc) => doc.data() as TripActivityLogDoc);

  if (txResult.shouldNotify) {
    try {
      await dispatchTripNotification(
        db,
        {
          eventType: "member_joined",
          shareToken,
          tripName: txResult.trip.name,
          currencyCode: txResult.trip.currencyCode || "EUR",
          actorUid: uid,
          actorName: txResult.joinedMemberName,
          joinedMemberName: txResult.joinedMemberName,
          memberUids: txResult.updatedMemberUids,
        },
        getEmailConfig()
      );
    } catch (err) {
      logger.error("Failed to dispatch member_joined notification", {
        shareToken,
        uid,
        error: err instanceof Error ? err.message : String(err),
      });
    }
  }

  return {
    trip: txResult.trip,
    members,
    expenses,
    activityLogs,
  };
});

export const leaveTrip = onCall({ secrets: [RESEND_API_KEY] }, async (request) => {
  const uid = request.auth?.uid;
  if (!uid) {
    throw new HttpsError("unauthenticated", "Authentication is required to leave a trip.");
  }

  const data = (request.data ?? {}) as LeaveTripRequest;
  const shareToken = typeof data.shareToken === "string" ? data.shareToken.trim() : "";
  if (shareToken.length < 10) {
    throw new HttpsError("invalid-argument", "A valid trip shareToken is required.");
  }

  const db = getFirestore();
  const tripRef = db.collection("trips").doc(shareToken);

  const txResult = await db.runTransaction(async (tx) => {
    const store: LeaveTripTransactionStore = {
      async getTrip() {
        const tripSnap = await tx.get(tripRef);
        return tripSnap.exists ? (tripSnap.data() as TripDoc) : null;
      },
      async findClaimedMemberByUid(targetUid: string) {
        const snap = await tx.get(
          tripRef.collection("members").where("claimedByUid", "==", targetUid).limit(1)
        );
        return snap.empty ? null : (snap.docs[0].data() as Partial<MemberDoc>);
      },
      async getUserDisplayName(targetUid: string) {
        const userSnap = await tx.get(db.collection("users").doc(targetUid));
        if (!userSnap.exists) return null;
        const userData = userSnap.data() as { displayName?: string } | undefined;
        return userData?.displayName ?? null;
      },
      async hasActiveExpensesForMember(memberSyncKey: string) {
        const expensesSnap = await tx.get(tripRef.collection("expenses"));
        return expensesSnap.docs.some((doc) => {
          const exp = doc.data() as Partial<ExpenseDoc>;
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
        tx.delete(tripRef);
      },
      deleteMember(memberSyncKey: string) {
        tx.delete(tripRef.collection("members").doc(memberSyncKey));
      },
      markMemberLeft(memberSyncKey: string, now: number) {
        tx.set(
          tripRef.collection("members").doc(memberSyncKey),
          {
            claimedByUid: null,
            leftTrip: true,
            updatedAtEpochMs: now,
          },
          { merge: true }
        );
      },
      removeMemberUid(targetUid: string, now: number) {
        tx.update(tripRef, {
          memberUids: FieldValue.arrayRemove(targetUid),
          updatedAtEpochMs: now,
        });
      },
      setActivityLog(syncKey: string, logData: TripActivityLogDoc) {
        tx.set(tripRef.collection("activity").doc(syncKey), logData, { merge: true });
      },
    };

    return executeLeaveTripTransaction(store, uid);
  });

  if (txResult.shouldNotify) {
    try {
      await dispatchTripNotification(
        db,
        {
          eventType: "member_left",
          shareToken,
          tripName: txResult.tripName,
          currencyCode: txResult.currencyCode,
          actorUid: uid,
          actorName: txResult.leftMemberName,
          leftMemberName: txResult.leftMemberName,
          memberUids: txResult.remainingMemberUids,
        },
        getEmailConfig()
      );
    } catch (err) {
      logger.error("Failed to dispatch member_left notification", {
        shareToken,
        uid,
        error: err instanceof Error ? err.message : String(err),
      });
    }
  }

  return {
    deleted: txResult.deleted,
    remainingMembers: txResult.remainingMembers,
  };
});

export const removeTripMember = onCall(async (request) => {
  const uid = request.auth?.uid;
  if (!uid) {
    throw new HttpsError("unauthenticated", "Authentication is required to remove a member.");
  }

  const data = (request.data ?? {}) as RemoveTripMemberRequest;
  const shareToken = typeof data.shareToken === "string" ? data.shareToken.trim() : "";
  if (shareToken.length < 10) {
    throw new HttpsError("invalid-argument", "A valid trip shareToken is required.");
  }

  const memberSyncKey = typeof data.memberSyncKey === "string" ? data.memberSyncKey.trim() : "";
  if (!memberSyncKey) {
    throw new HttpsError("invalid-argument", "A valid memberSyncKey is required.");
  }

  const db = getFirestore();
  const tripRef = db.collection("trips").doc(shareToken);

  return db.runTransaction(async (tx) => {
    const store: RemoveTripMemberTransactionStore = {
      async getTrip() {
        const tripSnap = await tx.get(tripRef);
        return tripSnap.exists ? (tripSnap.data() as TripDoc) : null;
      },
      async getMemberBySyncKey(syncKey: string) {
        const memberSnap = await tx.get(tripRef.collection("members").doc(syncKey));
        return memberSnap.exists ? (memberSnap.data() as Partial<MemberDoc>) : null;
      },
      deleteMember(syncKey: string) {
        tx.delete(tripRef.collection("members").doc(syncKey));
      },
      updateTripMemberUids(memberUids: string[], now: number) {
        tx.update(tripRef, {
          memberUids,
          updatedAtEpochMs: now,
        });
      },
    };

    return executeRemoveTripMemberTransaction(store, uid, memberSyncKey);
  });
});
