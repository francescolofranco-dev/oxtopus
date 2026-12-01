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
    const tripSnap = await tx.get(tripRef);
    if (!tripSnap.exists) {
      throw new HttpsError("not-found", "Trip not found in cloud yet.");
    }

    const trip = tripSnap.data() as TripDoc;
    const currentMemberUids = Array.isArray(trip.memberUids) ? trip.memberUids : [];
    const wasAlreadyMember = currentMemberUids.includes(uid);
    const updatedMemberUids = wasAlreadyMember ? currentMemberUids : [...currentMemberUids, uid];

    let joinedMemberName = newMemberName ?? "A friend";
    let createdNewMember = false;

    if (claimedMemberSyncKey) {
      const memberRef = tripRef.collection("members").doc(claimedMemberSyncKey);
      const memberSnap = await tx.get(memberRef);
      if (memberSnap.exists) {
        const existingMember = memberSnap.data() as Partial<MemberDoc>;
        joinedMemberName = existingMember.name || joinedMemberName;
        tx.set(
          memberRef,
          {
            claimedByUid: uid,
            updatedAtEpochMs: Date.now(),
          },
          { merge: true }
        );
      }
    } else if (newMemberName && newMemberSyncKey) {
      const memberRef = tripRef.collection("members").doc(newMemberSyncKey);
      const memberSnap = await tx.get(memberRef);
      createdNewMember = !memberSnap.exists;
      const newMemberDoc: MemberDoc = {
        syncKey: newMemberSyncKey,
        name: newMemberName,
        avatarColorKey: newMemberColor,
        claimedByUid: uid,
        updatedAtEpochMs: Date.now(),
      };
      tx.set(memberRef, newMemberDoc, { merge: true });
    }

    const now = Date.now();
    tx.update(tripRef, {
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
      } as TripDoc,
      shouldNotify: !wasAlreadyMember || createdNewMember,
      joinedMemberName,
      updatedMemberUids,
    };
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
