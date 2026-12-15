export interface TripDoc {
  shareToken: string;
  name: string;
  iconKey: string;
  colorKey: string;
  currencyCode: string;
  simplifyDebts: boolean;
  isManuallySettled: boolean;
  coverPhotoStoragePath?: string | null;
  createdAtEpochMs: number;
  updatedAtEpochMs: number;
  memberUids: string[];
  lastActorUid?: string | null;
  lastActorName?: string | null;
}

export interface MemberDoc {
  syncKey: string;
  name: string;
  avatarColorKey: string;
  avatarStoragePath?: string | null;
  claimedByUid?: string | null;
  leftTrip?: boolean;
  updatedAtEpochMs?: number;
}

export interface ExpenseSplitDoc {
  memberSyncKey: string;
  owedAmountCents: number;
}

export interface ExpenseDoc {
  syncKey: string;
  description: string;
  totalAmountCents: number;
  paidByMemberSyncKey: string;
  splitType: string;
  categoryIconKey: string;
  isSettlement: boolean;
  createdAtEpochMs: number;
  updatedAtEpochMs: number;
  notes: string;
  splits: ExpenseSplitDoc[];
  receiptPhotoStoragePath?: string | null;
  currencyCode?: string | null;
  silentUpdate?: boolean;
  deleted?: boolean;
  deletedByUid?: string | null;
  deletedByName?: string | null;
  actorUid?: string | null;
  actorName?: string | null;
}

export type TripActivityEventType =
  | "trip_created"
  | "trip_updated"
  | "currency_converted"
  | "member_joined"
  | "member_removed"
  | "member_left"
  | "expense_added"
  | "expense_updated"
  | "expense_deleted"
  | "settlement_recorded"
  | "trip_settled"
  | "trip_reopened";

export interface TripActivityLogDoc {
  syncKey: string;
  eventType: TripActivityEventType;
  actorMemberSyncKey?: string | null;
  actorUid?: string | null;
  actorName: string;
  title: string;
  detail: string;
  amountCents?: number | null;
  currencyCode?: string | null;
  relatedExpenseSyncKey?: string | null;
  createdAtEpochMs: number;
}

export type NotificationEventType =
  | "expense_added"
  | "expense_updated"
  | "expense_deleted"
  | "settlement_recorded"
  | "trip_settled"
  | "trip_reopened"
  | "member_joined"
  | "member_left";

export type NotificationChannelPreferences = Partial<Record<NotificationEventType, boolean>>;

export interface UserProfileDoc {
  uid: string;
  displayName?: string;
  email?: string;
  avatarStoragePath?: string | null;
  pushNotificationsEnabled?: boolean;
  emailNotificationsEnabled?: boolean;
  pushNotificationPreferences?: NotificationChannelPreferences;
  emailNotificationPreferences?: NotificationChannelPreferences;
  fcmTokens?: string[];
  updatedAtEpochMs?: number;
}

export interface TripNotificationPayload {
  eventType: NotificationEventType;
  shareToken: string;
  tripName: string;
  currencyCode: string;
  actorUid: string | null;
  actorName: string;
  memberUids: string[];
  expenseSyncKey?: string;
  expenseDescription?: string;
  amountCents?: number;
  paidByName?: string;
  notes?: string;
  joinedMemberName?: string;
  leftMemberName?: string;
}

export interface FcmTarget {
  uid: string;
  token: string;
}

export interface EmailTarget {
  uid: string;
  email: string;
  displayName: string;
}

export interface ResolvedRecipients {
  fcmTargets: FcmTarget[];
  emailTargets: EmailTarget[];
}
