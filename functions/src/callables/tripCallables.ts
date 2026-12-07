import { FieldValue, getFirestore } from "firebase-admin/firestore";
import { HttpsError, onCall } from "firebase-functions/v2/https";
import { getEmailConfig, RESEND_API_KEY } from "../config";
import { dispatchTripNotification } from "../notifications/dispatcher";
import { ExpenseDoc, MemberDoc, TripDoc } from "../types";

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
}

export interface JoinTripTransactionResult {
  trip: TripDoc;
  shouldNotify: boolean;
  joinedMemberName: string;
  updatedMemberUids: string[];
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
    if (wasAlreadyMember) {
      return {
        trip,
        shouldNotify: false,
        joinedMemberName,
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
    return {
      trip: {
        ...trip,
        memberUids: updatedMemberUids,
        updatedAtEpochMs: now,
      },
      shouldNotify: true,
      joinedMemberName,
      updatedMemberUids,
    };
  }

  let joinedMemberName = newMemberName ?? "A friend";

  if (wasAlreadyMember) {
    if (claimedMemberSyncKey) {
      const existingMember = await store.getMemberBySyncKey(claimedMemberSyncKey);
      if (existingMember && (!existingMember.claimedByUid || existingMember.claimedByUid === uid)) {
        joinedMemberName = existingMember.name || joinedMemberName;
        store.setMember(claimedMemberSyncKey, {
          claimedByUid: uid,
          updatedAtEpochMs: now,
        });
      }
    }

    return {
      trip,
      shouldNotify: false,
      joinedMemberName,
      updatedMemberUids: currentMemberUids,
    };
  }

  const updatedMemberUids = [...currentMemberUids, uid];

  if (claimedMemberSyncKey) {
    const existingMember = await store.getMemberBySyncKey(claimedMemberSyncKey);
    if (existingMember && (!existingMember.claimedByUid || existingMember.claimedByUid === uid)) {
      joinedMemberName = existingMember.name || joinedMemberName;
      store.setMember(claimedMemberSyncKey, {
        claimedByUid: uid,
        updatedAtEpochMs: now,
      });
    }
  } else if (newMemberName && newMemberSyncKey) {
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

  return {
    trip: {
      ...trip,
      memberUids: updatedMemberUids,
      updatedAtEpochMs: now,
    },
    shouldNotify: true,
    joinedMemberName,
    updatedMemberUids,
  };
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

  const [membersSnap, expensesSnap] = await Promise.all([
    tripRef.collection("members").get(),
    tripRef.collection("expenses").get(),
  ]);

  const members = membersSnap.docs.map((doc) => doc.data() as MemberDoc);
  const expenses = expensesSnap.docs
    .map((doc) => doc.data() as ExpenseDoc)
    .filter((exp) => exp.deleted !== true);

  if (txResult.shouldNotify) {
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
  }

  return {
    trip: txResult.trip,
    members,
    expenses,
  };
});

export const leaveTrip = onCall(async (request) => {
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

  const result = await db.runTransaction(async (tx) => {
    const tripSnap = await tx.get(tripRef);
    if (!tripSnap.exists) {
      return { deleted: false, remainingMembers: 0 };
    }

    const trip = tripSnap.data() as TripDoc;
    const remaining = (Array.isArray(trip.memberUids) ? trip.memberUids : []).filter(
      (id) => id !== uid
    );

    if (remaining.length === 0) {
      tx.delete(tripRef);
      return { deleted: true, remainingMembers: 0 };
    }

    tx.update(tripRef, {
      memberUids: FieldValue.arrayRemove(uid),
      updatedAtEpochMs: Date.now(),
    });
    return { deleted: false, remainingMembers: remaining.length };
  });

  return result;
});
