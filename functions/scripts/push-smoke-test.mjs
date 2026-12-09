#!/usr/bin/env node
import { getApps, initializeApp } from "firebase-admin/app";
import { getFirestore } from "firebase-admin/firestore";
import { getMessaging } from "firebase-admin/messaging";

const TRIP_NOTIFICATION_CHANNEL_ID = "oxtopus_trip_activity";

function parseArgs(argv) {
  const args = {
    project: "oxtopus-app",
    list: false,
    uid: null,
    token: null,
    dryRun: false,
    help: false,
  };

  for (let i = 0; i < argv.length; i++) {
    const arg = argv[i];
    if (arg === "--list") {
      args.list = true;
    } else if (arg === "--dry-run") {
      args.dryRun = true;
    } else if (arg === "--help" || arg === "-h") {
      args.help = true;
    } else if (arg === "--project" && argv[i + 1]) {
      args.project = argv[++i];
    } else if (arg === "--uid" && argv[i + 1]) {
      args.uid = argv[++i];
    } else if (arg === "--token" && argv[i + 1]) {
      args.token = argv[++i];
    } else {
      console.error(`Unknown or incomplete argument: ${arg}`);
      args.help = true;
    }
  }

  return args;
}

function maskToken(token) {
  if (typeof token !== "string" || token.length <= 12) return "***";
  return `${token.slice(0, 6)}...${token.slice(-4)}`;
}

function printUsage() {
  console.log(`Oxtopus Push Notification Smoke Test

Usage:
  npm --prefix functions run test:push-smoke -- [options]

Options:
  --list             List Firestore users with registered fcmTokens (masked)
  --uid <uid>        Send smoke-test push to all fcmTokens for users/<uid>
  --token <token>    Send smoke-test push directly to a single FCM token
  --dry-run          Validate FCM/APNs delivery & credentials without showing a banner
  --project <id>     Firebase project ID (default: oxtopus-app)
  -h, --help         Show this help
`);
}

function printCredentialHelp(err) {
  const msg = err instanceof Error ? err.message : String(err);
  if (
    msg.includes("Could not load the default credentials") ||
    msg.includes("Unable to detect a Project Id") ||
    msg.includes("UNAUTHENTICATED") ||
    msg.includes("PERMISSION_DENIED")
  ) {
    console.error("\nFirebase Admin SDK credentials are missing or unauthorized.");
    console.error("Run one of the following before re-running:");
    console.error("  gcloud auth application-default login");
    console.error("  # or: export GOOGLE_APPLICATION_CREDENTIALS=/path/to/service-account.json");
  }
}

async function listUsersWithTokens() {
  const db = getFirestore();
  const snap = await db.collection("users").get();
  const rows = [];

  for (const doc of snap.docs) {
    const data = doc.data();
    const tokens = Array.isArray(data.fcmTokens)
      ? data.fcmTokens.filter((t) => typeof t === "string" && t.trim().length > 0)
      : [];
    if (tokens.length === 0) continue;

    rows.push({
      uid: doc.id,
      displayName: data.displayName || "(unnamed)",
      pushEnabled: data.pushNotificationsEnabled !== false,
      tokenCount: tokens.length,
      tokens: tokens.map(maskToken),
    });
  }

  if (rows.length === 0) {
    console.log("No users with registered fcmTokens found in Firestore.");
    return;
  }

  console.log(`Found ${rows.length} user(s) with registered FCM tokens:\n`);
  for (const row of rows) {
    console.log(
      `- uid=${row.uid}  name="${row.displayName}"  pushEnabled=${row.pushEnabled}  tokens=${row.tokenCount} [${row.tokens.join(", ")}]`
    );
  }
}

async function sendSmokePush(tokens, dryRun) {
  if (tokens.length === 0) {
    console.error("No target FCM tokens provided.");
    process.exitCode = 1;
    return;
  }

  const title = "Oxtopus · Notification smoke test";
  const body = dryRun
    ? "Dry-run validation of FCM & APNs delivery"
    : "Push notifications are working on this device!";

  const message = {
    tokens,
    notification: { title, body },
    data: {
      eventType: "smoke_test",
      shareToken: "",
      tripName: "Oxtopus Smoke Test",
      title,
      body,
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
  };

  const messaging = getMessaging();
  const response = await messaging.sendEachForMulticast(message, dryRun);

  console.log(
    `Result (${dryRun ? "dry-run" : "live"}): successCount=${response.successCount}, failureCount=${response.failureCount}\n`
  );

  response.responses.forEach((res, idx) => {
    const masked = maskToken(tokens[idx]);
    if (res.success) {
      console.log(`  OK   ${masked}  messageId=${res.messageId ?? "(dry-run)"}`);
    } else {
      console.log(
        `  FAIL ${masked}  code=${res.error?.code ?? "unknown"}  message=${res.error?.message ?? ""}`
      );
    }
  });

  if (response.failureCount > 0) {
    process.exitCode = 1;
  }
}

async function main() {
  const args = parseArgs(process.argv.slice(2));
  if (args.help || (!args.list && !args.uid && !args.token)) {
    printUsage();
    process.exitCode = args.help ? 0 : 1;
    return;
  }

  if (getApps().length === 0) {
    initializeApp({ projectId: args.project });
  }

  try {
    if (args.list) {
      await listUsersWithTokens();
      return;
    }

    let tokens = [];
    if (args.token) {
      tokens = [args.token.trim()];
    } else if (args.uid) {
      const db = getFirestore();
      const userSnap = await db.collection("users").doc(args.uid).get();
      if (!userSnap.exists) {
        console.error(`User users/${args.uid} not found.`);
        process.exitCode = 1;
        return;
      }
      const data = userSnap.data() || {};
      if (data.pushNotificationsEnabled === false) {
        console.warn(`Warning: users/${args.uid} has pushNotificationsEnabled=false.`);
      }
      tokens = Array.isArray(data.fcmTokens)
        ? data.fcmTokens.filter((t) => typeof t === "string" && t.trim().length > 0)
        : [];
      if (tokens.length === 0) {
        console.error(`User users/${args.uid} has no registered fcmTokens.`);
        process.exitCode = 1;
        return;
      }
    }

    await sendSmokePush(tokens, args.dryRun);
  } catch (err) {
    console.error("Smoke test failed:", err instanceof Error ? err.message : err);
    printCredentialHelp(err);
    process.exitCode = 1;
  }
}

await main();
