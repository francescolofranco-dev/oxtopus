import { TripNotificationPayload } from "../types";
import { formatCurrencyCents } from "../utils/currency";

export function escapeHtml(value: string): string {
  return value
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&#39;");
}

interface BuiltEmail {
  subject: string;
  html: string;
  text: string;
}

export function buildTripEmail(
  payload: TripNotificationPayload,
  recipientName: string,
  appBaseUrl: string
): BuiltEmail {
  const tripName = payload.tripName || "Shared trip";
  const actor = payload.actorName || "Someone";
  const formattedAmount =
    typeof payload.amountCents === "number"
      ? formatCurrencyCents(payload.amountCents, payload.currencyCode)
      : null;

  let subject = `[Oxtopus] Update in ${tripName}`;
  let badge = "TRIP UPDATE";
  let headline = `${actor} updated ${tripName}`;
  let summaryLine = `There is new activity in ${tripName}.`;

  switch (payload.eventType) {
    case "expense_added": {
      const desc = payload.expenseDescription || "New expense";
      subject = formattedAmount
        ? `[Oxtopus] ${actor} added "${desc}" (${formattedAmount}) in ${tripName}`
        : `[Oxtopus] ${actor} added "${desc}" in ${tripName}`;
      badge = "NEW EXPENSE";
      headline = desc;
      summaryLine = formattedAmount
        ? `${payload.paidByName || actor} paid ${formattedAmount}.`
        : `${payload.paidByName || actor} added an expense.`;
      break;
    }
    case "expense_updated": {
      const desc = payload.expenseDescription || "Expense";
      subject = formattedAmount
        ? `[Oxtopus] ${actor} updated "${desc}" (${formattedAmount}) in ${tripName}`
        : `[Oxtopus] ${actor} updated "${desc}" in ${tripName}`;
      badge = "EXPENSE UPDATED";
      headline = desc;
      summaryLine = formattedAmount
        ? `${actor} updated this expense (now ${formattedAmount}).`
        : `${actor} updated this expense.`;
      break;
    }
    case "expense_deleted": {
      const desc = payload.expenseDescription || "Expense";
      subject = `[Oxtopus] ${actor} removed "${desc}" in ${tripName}`;
      badge = "EXPENSE REMOVED";
      headline = desc;
      summaryLine = formattedAmount
        ? `${actor} deleted "${desc}" (${formattedAmount}).`
        : `${actor} deleted "${desc}".`;
      break;
    }
    case "settlement_recorded": {
      subject = formattedAmount
        ? `[Oxtopus] Settlement recorded (${formattedAmount}) in ${tripName}`
        : `[Oxtopus] Settlement recorded in ${tripName}`;
      badge = "SETTLEMENT";
      headline = payload.expenseDescription || "Settlement recorded";
      summaryLine = formattedAmount
        ? `${payload.paidByName || actor} recorded a payment of ${formattedAmount}.`
        : `${payload.paidByName || actor} recorded a settlement.`;
      break;
    }
    case "trip_settled": {
      subject = `[Oxtopus] "${tripName}" is now settled`;
      badge = "TRIP SETTLED";
      headline = `${tripName} settled`;
      summaryLine = `${actor} marked all balances in ${tripName} as settled.`;
      break;
    }
    case "trip_reopened": {
      subject = `[Oxtopus] "${tripName}" was reopened`;
      badge = "TRIP REOPENED";
      headline = `${tripName} reopened`;
      summaryLine = `${actor} reopened ${tripName} for new expenses.`;
      break;
    }
    case "member_joined": {
      const joiner = payload.joinedMemberName || actor;
      subject = `[Oxtopus] ${joiner} joined "${tripName}"`;
      badge = "NEW MEMBER";
      headline = `${joiner} joined ${tripName}`;
      summaryLine = `${joiner} joined your shared trip on Oxtopus.`;
      break;
    }
    case "member_left": {
      const leaver = payload.leftMemberName || actor;
      subject = `[Oxtopus] ${leaver} left "${tripName}"`;
      badge = "MEMBER LEFT";
      headline = `${leaver} left ${tripName}`;
      summaryLine = `${leaver} left your shared trip on Oxtopus.`;
      break;
    }
  }

  const normalizedBase = (appBaseUrl || "https://lofrancolabs.dev").replace(/\/+$/, "");
  const tripUrl = `${normalizedBase}/o?trip=${encodeURIComponent(payload.shareToken)}`;
  const safeGreetingName = escapeHtml(recipientName || "Friend");
  const safeTripName = escapeHtml(tripName);
  const safeBadge = escapeHtml(badge);
  const safeHeadline = escapeHtml(headline);
  const safeSummary = escapeHtml(summaryLine);
  const safeNotes = payload.notes?.trim() ? escapeHtml(payload.notes.trim()) : "";
  const safeAmount = formattedAmount ? escapeHtml(formattedAmount) : "";

  const notesBlock = safeNotes
    ? `<p style="margin:12px 0 0;padding:10px 12px;background:#F8FAFC;border-radius:10px;border:1px solid #E2E8F0;color:#475569;font-size:13px;line-height:1.45;">Note: ${safeNotes}</p>`
    : "";

  const amountBadge = safeAmount
    ? `<div style="margin-top:8px;font-size:24px;font-weight:800;color:#0F766E;font-variant-numeric:tabular-nums;">${safeAmount}</div>`
    : "";

  const html = `<!doctype html>
<html lang="en">
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width,initial-scale=1" />
  <title>${escapeHtml(subject)}</title>
</head>
<body style="margin:0;padding:0;background-color:#F3F7F6;font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,Helvetica,Arial,sans-serif;color:#0F172A;">
  <table role="presentation" width="100%" cellspacing="0" cellpadding="0" style="background-color:#F3F7F6;padding:28px 16px;">
    <tr>
      <td align="center">
        <table role="presentation" width="100%" cellspacing="0" cellpadding="0" style="max-width:520px;background-color:#FFFFFF;border-radius:20px;border:1px solid #D9EBE6;overflow:hidden;">
          <tr>
            <td style="background-color:#0F766E;padding:20px 24px;">
              <div style="font-size:18px;font-weight:800;color:#FFFFFF;letter-spacing:-0.2px;">Oxtopus</div>
              <div style="font-size:12px;color:#CCFBF1;margin-top:2px;">${safeTripName}</div>
            </td>
          </tr>
          <tr>
            <td style="padding:24px;">
              <p style="margin:0 0 14px;font-size:14px;color:#475569;">Hi ${safeGreetingName},</p>
              <div style="display:inline-block;padding:4px 10px;border-radius:999px;background-color:#CCFBF1;color:#0F766E;font-size:11px;font-weight:700;letter-spacing:0.6px;">${safeBadge}</div>
              <h1 style="margin:10px 0 6px;font-size:20px;line-height:1.3;font-weight:800;color:#0F172A;">${safeHeadline}</h1>
              ${amountBadge}
              <p style="margin:10px 0 0;font-size:15px;line-height:1.5;color:#334155;">${safeSummary}</p>
              ${notesBlock}
              <div style="margin-top:22px;">
                <a href="${escapeHtml(tripUrl)}" style="display:inline-block;background-color:#0F766E;color:#FFFFFF;text-decoration:none;font-size:14px;font-weight:700;padding:12px 20px;border-radius:12px;">Open trip in Oxtopus</a>
              </div>
            </td>
          </tr>
          <tr>
            <td style="padding:14px 24px 20px;border-top:1px solid #EEF2F6;font-size:12px;color:#64748B;line-height:1.45;">
              You are receiving this because you added your email address for trip alerts in Oxtopus. You can turn off email alerts anytime in Settings → Notifications.
            </td>
          </tr>
        </table>
      </td>
    </tr>
  </table>
</body>
</html>`;

  const textLines = [
    `Hi ${recipientName || "Friend"},`,
    "",
    `${badge} · ${tripName}`,
    headline + (formattedAmount ? ` (${formattedAmount})` : ""),
    summaryLine,
    ...(payload.notes?.trim() ? [`Note: ${payload.notes.trim()}`] : []),
    "",
    `Open trip: ${tripUrl}`,
  ];

  return {
    subject,
    html,
    text: textLines.join("\n"),
  };
}
