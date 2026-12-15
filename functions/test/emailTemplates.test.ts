import { describe, expect, it } from "vitest";
import { buildTripEmail, escapeHtml } from "../src/notifications/emailTemplates";
import { TripNotificationPayload } from "../src/types";

describe("emailTemplates", () => {
  it("escapes HTML characters safely", () => {
    expect(escapeHtml(`<script>alert("x&y")</script>`)).toBe(
      "&lt;script&gt;alert(&quot;x&amp;y&quot;)&lt;/script&gt;"
    );
  });

  it("builds expense_added email with escaped content and trip deep link", () => {
    const payload: TripNotificationPayload = {
      eventType: "expense_added",
      shareToken: "abc1234567890",
      tripName: "Lisbon <2026>",
      currencyCode: "EUR",
      actorUid: "u1",
      actorName: "Francesco",
      paidByName: "Francesco",
      memberUids: ["u1", "u2"],
      expenseDescription: "Dinner & drinks",
      amountCents: 6450,
      notes: "Split evenly",
    };

    const built = buildTripEmail(payload, "Elena", "https://lofrancolabs.dev/");
    expect(built.subject).toBe('[Oxtopus] Francesco added "Dinner & drinks" (€64.50) in Lisbon <2026>');
    expect(built.html).toContain("Hi Elena,");
    expect(built.html).toContain("€64.50");
    expect(built.html).toContain("Dinner &amp; drinks");
    expect(built.html).toContain("Lisbon &lt;2026&gt;");
    expect(built.html).toContain("https://lofrancolabs.dev/o?trip=abc1234567890");
    expect(built.text).toContain("Note: Split evenly");
  });

  it("builds settlement_recorded and member_joined emails", () => {
    const settlement = buildTripEmail(
      {
        eventType: "settlement_recorded",
        shareToken: "tok1234567890",
        tripName: "Alps Ski",
        currencyCode: "CHF",
        actorUid: "u1",
        actorName: "Alex",
        paidByName: "Alex",
        memberUids: ["u1", "u2"],
        amountCents: 4000,
      },
      "Sam",
      "https://lofrancolabs.dev"
    );
    expect(settlement.subject).toBe("[Oxtopus] Settlement recorded (CHF 40.00) in Alps Ski");
    expect(settlement.html).toContain("SETTLEMENT");

    const joined = buildTripEmail(
      {
        eventType: "member_joined",
        shareToken: "tok1234567890",
        tripName: "Alps Ski",
        currencyCode: "CHF",
        actorUid: "u2",
        actorName: "Marco",
        joinedMemberName: "Marco",
        memberUids: ["u1", "u2"],
      },
      "Alex",
      "https://lofrancolabs.dev"
    );
    expect(joined.subject).toBe('[Oxtopus] Marco joined "Alps Ski"');
    expect(joined.html).toContain("Marco joined Alps Ski");

    const left = buildTripEmail(
      {
        eventType: "member_left",
        shareToken: "tok1234567890",
        tripName: "Alps Ski",
        currencyCode: "CHF",
        actorUid: "u2",
        actorName: "Marco",
        leftMemberName: "Marco",
        memberUids: ["u1"],
      },
      "Alex",
      "https://lofrancolabs.dev"
    );
    expect(left.subject).toBe('[Oxtopus] Marco left "Alps Ski"');
    expect(left.html).toContain("MEMBER LEFT");
    expect(left.html).toContain("Marco left Alps Ski");
  });
});
