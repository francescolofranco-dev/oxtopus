import { Firestore, getFirestore } from "firebase-admin/firestore";
import {
  onDocumentDeleted,
  onDocumentUpdated,
  onDocumentWritten,
} from "firebase-functions/v2/firestore";
import { getEmailConfig, RESEND_API_KEY } from "../config";
import { dispatchTripNotification } from "../notifications/dispatcher";
import { EmailServiceConfig } from "../notifications/emailService";
import { MessagingLike } from "../notifications/pushService";
import { ExpenseDoc, MemberDoc, TripDoc, UserProfileDoc } from "../types";
import {
  deleteStorageFileQuietly,
  deleteStoragePrefixQuietly,
} from "../utils/storageCleanup";

function normalizeSplits(
  splits: ExpenseDoc["splits"] | undefined
): Array<{ memberSyncKey: string; owedAmountCents: number }> {
  return (splits || [])
    .map((split) => ({
      memberSyncKey: split.memberSyncKey,
      owedAmountCents:
        split.owedAmountCents ??
        (split as unknown as { amountCents?: number }).amountCents ??
        0,
    }))
    .sort((a, b) => {
      const keyCmp = a.memberSyncKey.localeCompare(b.memberSyncKey);
      return keyCmp !== 0 ? keyCmp : a.owedAmountCents - b.owedAmountCents;
    });
}

function hasMaterialExpenseChange(
  before: ExpenseDoc,
  after: ExpenseDoc,
  tripCurrencyCode: string
): boolean {
  if (before.description !== after.description) return true;
  if (before.totalAmountCents !== after.totalAmountCents) return true;
  if (before.paidByMemberSyncKey !== after.paidByMemberSyncKey) return true;
  if (before.splitType !== after.splitType) return true;
  if ((before.notes || "") !== (after.notes || "")) return true;
  if (before.isSettlement !== after.isSettlement) return true;
  const beforeCurrency = (before.currencyCode || tripCurrencyCode || "EUR").toUpperCase();
  const afterCurrency = (after.currencyCode || tripCurrencyCode || "EUR").toUpperCase();
  if (beforeCurrency !== afterCurrency) return true;
  return (
    JSON.stringify(normalizeSplits(before.splits)) !==
    JSON.stringify(normalizeSplits(after.splits))
  );
}

async function resolveMemberDisplayName(
  tripRef: FirebaseFirestore.DocumentReference,
  memberSyncKey: string | undefined,
  fallback: string
): Promise<string> {
  if (!memberSyncKey) return fallback;
  const memberSnap = await tripRef.collection("members").doc(memberSyncKey).get();
  if (!memberSnap.exists) return fallback;
  const member = memberSnap.data() as Partial<MemberDoc>;
  return member.name?.trim() || fallback;
}

export interface TriggerHandlerOptions {
  messagingClient?: MessagingLike;
  deleteFile?: (path?: string | null) => Promise<void>;
}

export async function handleExpenseWritten(
  db: Firestore,
  shareToken: string,
  expenseSyncKey: string,
  before: ExpenseDoc | null,
  after: ExpenseDoc | null,
  emailConfig: EmailServiceConfig,
  options: TriggerHandlerOptions = {}
): Promise<void> {
  const deleteFile = options.deleteFile ?? deleteStorageFileQuietly;
  const messagingClient = options.messagingClient;

  if (before && !after) {
    await deleteFile(before.receiptPhotoStoragePath);
    return;
  }

  if (!after) return;

  // Clean up replaced or deleted receipt photos
  if (
    before?.receiptPhotoStoragePath &&
    before.receiptPhotoStoragePath !== after.receiptPhotoStoragePath
  ) {
    await deleteFile(before.receiptPhotoStoragePath);
  }

  const tripRef = db.collection("trips").doc(shareToken);
  const tripSnap = await tripRef.get();
  if (!tripSnap.exists) return;

  const trip = tripSnap.data() as TripDoc;
  const memberUids = Array.isArray(trip.memberUids) ? trip.memberUids : [];
  const tripCurrencyCode = trip.currencyCode || "EUR";
  const expenseCurrencyCode = after.currencyCode || tripCurrencyCode;

  if (after.deleted === true) {
    await deleteFile(after.receiptPhotoStoragePath);
    if (before && before.deleted !== true) {
      const actorName = after.deletedByName?.trim() || after.actorName?.trim() || "Someone";
      await dispatchTripNotification(
        db,
        {
          eventType: "expense_deleted",
          shareToken,
          tripName: trip.name,
          currencyCode: expenseCurrencyCode,
          actorUid: after.deletedByUid ?? after.actorUid ?? null,
          actorName,
          memberUids,
          expenseSyncKey,
          expenseDescription: after.description,
          amountCents: after.totalAmountCents,
        },
        emailConfig,
        messagingClient
      );
    }
    return;
  }

  if (!before || before.deleted === true) {
    const paidByName = await resolveMemberDisplayName(
      tripRef,
      after.paidByMemberSyncKey,
      after.actorName?.trim() || "Someone"
    );
    const actorName = after.actorName?.trim() || paidByName;
    await dispatchTripNotification(
      db,
      {
        eventType: after.isSettlement ? "settlement_recorded" : "expense_added",
        shareToken,
        tripName: trip.name,
        currencyCode: expenseCurrencyCode,
        actorUid: after.actorUid ?? null,
        actorName,
        paidByName,
        memberUids,
        expenseSyncKey,
        expenseDescription: after.description,
        amountCents: after.totalAmountCents,
        notes: after.notes,
      },
      emailConfig,
      messagingClient
    );
    return;
  }

  if (after.silentUpdate === true) {
    return;
  }

  if (hasMaterialExpenseChange(before, after, tripCurrencyCode)) {
    const paidByName = await resolveMemberDisplayName(
      tripRef,
      after.paidByMemberSyncKey,
      after.actorName?.trim() || "Someone"
    );
    const actorName = after.actorName?.trim() || paidByName;
    await dispatchTripNotification(
      db,
      {
        eventType: "expense_updated",
        shareToken,
        tripName: trip.name,
        currencyCode: expenseCurrencyCode,
        actorUid: after.actorUid ?? null,
        actorName,
        paidByName,
        memberUids,
        expenseSyncKey,
        expenseDescription: after.description,
        amountCents: after.totalAmountCents,
        notes: after.notes,
      },
      emailConfig,
      messagingClient
    );
  }
}

export async function handleTripUpdated(
  db: Firestore,
  shareToken: string,
  before: TripDoc | null,
  after: TripDoc | null,
  emailConfig: EmailServiceConfig,
  options: TriggerHandlerOptions = {}
): Promise<void> {
  if (!before || !after) return;

  const deleteFile = options.deleteFile ?? deleteStorageFileQuietly;
  const messagingClient = options.messagingClient;

  if (
    before.coverPhotoStoragePath &&
    before.coverPhotoStoragePath !== after.coverPhotoStoragePath
  ) {
    await deleteFile(before.coverPhotoStoragePath);
  }

  const settledChanged = before.isManuallySettled !== after.isManuallySettled;
  if (!settledChanged) return;

  const memberUids = Array.isArray(after.memberUids) ? after.memberUids : [];
  const actorName = after.lastActorName?.trim() || "Someone";

  await dispatchTripNotification(
    db,
    {
      eventType: after.isManuallySettled ? "trip_settled" : "trip_reopened",
      shareToken,
      tripName: after.name,
      currencyCode: after.currencyCode || "EUR",
      actorUid: after.lastActorUid ?? null,
      actorName,
      memberUids,
    },
    emailConfig,
    messagingClient
  );
}

export const onExpenseWritten = onDocumentWritten(
  {
    document: "trips/{shareToken}/expenses/{expenseSyncKey}",
    secrets: [RESEND_API_KEY],
  },
  async (event) => {
    const shareToken = event.params.shareToken;
    const expenseSyncKey = event.params.expenseSyncKey;
    const before = event.data?.before.exists
      ? (event.data.before.data() as ExpenseDoc)
      : null;
    const after = event.data?.after.exists
      ? (event.data.after.data() as ExpenseDoc)
      : null;

    await handleExpenseWritten(
      getFirestore(),
      shareToken,
      expenseSyncKey,
      before,
      after,
      getEmailConfig()
    );
  }
);

export const onTripUpdated = onDocumentUpdated(
  {
    document: "trips/{shareToken}",
    secrets: [RESEND_API_KEY],
  },
  async (event) => {
    const shareToken = event.params.shareToken;
    const before = event.data?.before.data() as TripDoc | undefined;
    const after = event.data?.after.data() as TripDoc | undefined;
    await handleTripUpdated(
      getFirestore(),
      shareToken,
      before ?? null,
      after ?? null,
      getEmailConfig()
    );
  }
);

async function deleteSubcollectionInBatches(
  collectionRef: FirebaseFirestore.CollectionReference
): Promise<void> {
  const snapshot = await collectionRef.limit(400).get();
  if (snapshot.empty) return;

  const db = getFirestore();
  const batch = db.batch();
  snapshot.docs.forEach((doc) => batch.delete(doc.ref));
  await batch.commit();

  if (snapshot.size === 400) {
    await deleteSubcollectionInBatches(collectionRef);
  }
}

export const onTripDeleted = onDocumentDeleted("trips/{shareToken}", async (event) => {
  const shareToken = event.params.shareToken;
  const tripRef = getFirestore().collection("trips").doc(shareToken);

  await Promise.all([
    deleteSubcollectionInBatches(tripRef.collection("members")),
    deleteSubcollectionInBatches(tripRef.collection("expenses")),
    deleteSubcollectionInBatches(tripRef.collection("activity")),
    deleteStoragePrefixQuietly(`trips/${shareToken}/`),
  ]);
});

export const onUserUpdated = onDocumentUpdated("users/{uid}", async (event) => {
  const before = event.data?.before.data() as UserProfileDoc | undefined;
  const after = event.data?.after.data() as UserProfileDoc | undefined;
  if (!before || !after) return;

  if (
    before.avatarStoragePath &&
    before.avatarStoragePath !== after.avatarStoragePath
  ) {
    await deleteStorageFileQuietly(before.avatarStoragePath);
  }
});
