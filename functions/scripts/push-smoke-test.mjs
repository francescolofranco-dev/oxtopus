#!/usr/bin/env node
import { execFileSync } from "node:child_process";
import { existsSync } from "node:fs";
import { homedir } from "node:os";
import { join } from "node:path";
import { getApps, initializeApp } from "firebase-admin/app";
import { getFirestore } from "firebase-admin/firestore";
import { getMessaging } from "firebase-admin/messaging";

const TRIP_NOTIFICATION_CHANNEL_ID = "oxtopus_trip_activity";

function hasApplicationDefaultCredentials() {
  if (process.env.GOOGLE_APPLICATION_CREDENTIALS) return true;
  const defaultAdcPath = join(
    homedir(),
    ".config",
    "gcloud",
    "application_default_credentials.json"
  );
  return existsSync(defaultAdcPath);
}

function getGcloudAccessToken() {
  try {
    const token = execFileSync("gcloud", ["auth", "print-access-token"], {
      encoding: "utf8",
      stdio: ["ignore", "pipe", "pipe"],
    }).trim();
    return token || null;
  } catch {
    return null;
  }
}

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
    msg.includes("PERMISSION_DENIED") ||
    msg.includes("Failed to initialize Google Cloud Firestore client")
  ) {
    console.error("\nFirebase Admin SDK credentials are missing or unauthorized.");
    console.error("Run one of the following before re-running:");
    console.error("  gcloud auth application-default login");
    console.error("  # or: export GOOGLE_APPLICATION_CREDENTIALS=/path/to/service-account.json");
  }
}

function buildSmokeContent(dryRun) {
  const title = "Oxtopus · Notification smoke test";
  const body = dryRun
    ? "Dry-run validation of FCM & APNs delivery"
    : "Push notifications are working on this device!";
  return {
    title,
    body,
    data: {
      eventType: "smoke_test",
      shareToken: "",
      tripName: "Oxtopus Smoke Test",
      title,
      body,
    },
  };
}

function printUserRows(rows) {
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

function parseUserDocRest(doc) {
  const uid = typeof doc.name === "string" ? doc.name.split("/").pop() : "";
  const fields = doc.fields || {};
  const displayName = fields.displayName?.stringValue || "(unnamed)";
  const pushEnabled =
    fields.pushNotificationsEnabled?.booleanValue !== undefined
      ? fields.pushNotificationsEnabled.booleanValue
      : true;
  const rawTokens = fields.fcmTokens?.arrayValue?.values || [];
  const tokens = rawTokens
    .map((v) => (typeof v?.stringValue === "string" ? v.stringValue.trim() : ""))
    .filter(Boolean);
  return { uid, displayName, pushEnabled, tokens };
}

async function firestoreRestFetch(project, accessToken, path) {
  const url = `https://firestore.googleapis.com/v1/projects/${encodeURIComponent(project)}/databases/(default)/documents/${path}`;
  const res = await fetch(url, {
    headers: {
      Authorization: `Bearer ${accessToken}`,
      "x-goog-user-project": project,
      "Content-Type": "application/json",
    },
  });
  if (res.status === 404) return null;
  const json = await res.json();
  if (!res.ok) {
    throw new Error(json?.error?.message || `Firestore REST error (${res.status})`);
  }
  return json;
}

async function listUsersRest(project, accessToken) {
  const rows = [];
  let pageToken = "";

  do {
    const query = pageToken
      ? `users?pageSize=200&pageToken=${encodeURIComponent(pageToken)}`
      : "users?pageSize=200";
    const json = await firestoreRestFetch(project, accessToken, query);
    const docs = Array.isArray(json?.documents) ? json.documents : [];
    for (const doc of docs) {
      const parsed = parseUserDocRest(doc);
      if (parsed.tokens.length === 0) continue;
      rows.push({
        uid: parsed.uid,
        displayName: parsed.displayName,
        pushEnabled: parsed.pushEnabled,
        tokenCount: parsed.tokens.length,
        tokens: parsed.tokens.map(maskToken),
      });
    }
    pageToken = json?.nextPageToken || "";
  } while (pageToken);

  printUserRows(rows);
}

async function getUserRest(project, accessToken, uid) {
  const doc = await firestoreRestFetch(
    project,
    accessToken,
    `users/${encodeURIComponent(uid)}`
  );
  if (!doc) return null;
  return parseUserDocRest(doc);
}

async function sendSmokePushRest(project, accessToken, tokens, dryRun) {
  if (tokens.length === 0) {
    console.error("No target FCM tokens provided.");
    process.exitCode = 1;
    return;
  }

  const content = buildSmokeContent(dryRun);
  const url = `https://fcm.googleapis.com/v1/projects/${encodeURIComponent(project)}/messages:send`;
  const results = [];
  let successCount = 0;
  let failureCount = 0;

  for (const token of tokens) {
    const res = await fetch(url, {
      method: "POST",
      headers: {
        Authorization: `Bearer ${accessToken}`,
        "x-goog-user-project": project,
        "Content-Type": "application/json",
      },
      body: JSON.stringify({
        validate_only: dryRun,
        message: {
          token,
          notification: {
            title: content.title,
            body: content.body,
          },
          data: content.data,
          android: {
            priority: "HIGH",
            notification: {
              channel_id: TRIP_NOTIFICATION_CHANNEL_ID,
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
        },
      }),
    });

    const json = await res.json().catch(() => ({}));
    if (res.ok) {
      successCount++;
      results.push({
        token,
        success: true,
        messageId: json.name || "(dry-run)",
      });
    } else {
      failureCount++;
      const details = Array.isArray(json?.error?.details) ? json.error.details : [];
      const fcmDetail = details.find((d) => typeof d?.errorCode === "string");
      const code = fcmDetail?.errorCode || json?.error?.status || `HTTP_${res.status}`;
      results.push({
        token,
        success: false,
        code,
        message: json?.error?.message || "",
      });
    }
  }

  console.log(
    `Result (${dryRun ? "dry-run" : "live"}): successCount=${successCount}, failureCount=${failureCount}\n`
  );
  for (const r of results) {
    const masked = maskToken(r.token);
    if (r.success) {
      console.log(`  OK   ${masked}  messageId=${r.messageId}`);
    } else {
      console.log(`  FAIL ${masked}  code=${r.code}  message=${r.message}`);
    }
  }

  if (failureCount > 0) {
    process.exitCode = 1;
  }
}

async function listUsersAdmin() {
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

  printUserRows(rows);
}

async function sendSmokePushAdmin(tokens, dryRun) {
  if (tokens.length === 0) {
    console.error("No target FCM tokens provided.");
    process.exitCode = 1;
    return;
  }

  const content = buildSmokeContent(dryRun);
  const message = {
    tokens,
    notification: { title: content.title, body: content.body },
    data: content.data,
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

  const useAdmin = hasApplicationDefaultCredentials();
  const gcloudToken = useAdmin ? null : getGcloudAccessToken();

  if (!useAdmin && !gcloudToken) {
    printCredentialHelp(new Error("Could not load the default credentials"));
    process.exitCode = 1;
    return;
  }

  try {
    if (!useAdmin && gcloudToken) {
      if (args.list) {
        await listUsersRest(args.project, gcloudToken);
        return;
      }

      let tokens = [];
      if (args.token) {
        tokens = [args.token.trim()];
      } else if (args.uid) {
        const user = await getUserRest(args.project, gcloudToken, args.uid);
        if (!user) {
          console.error(`User users/${args.uid} not found.`);
          process.exitCode = 1;
          return;
        }
        if (!user.pushEnabled) {
          console.warn(`Warning: users/${args.uid} has pushNotificationsEnabled=false.`);
        }
        tokens = user.tokens;
        if (tokens.length === 0) {
          console.error(`User users/${args.uid} has no registered fcmTokens.`);
          process.exitCode = 1;
          return;
        }
      }

      await sendSmokePushRest(args.project, gcloudToken, tokens, args.dryRun);
      return;
    }

    if (getApps().length === 0) {
      initializeApp({ projectId: args.project });
    }

    if (args.list) {
      await listUsersAdmin();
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

    await sendSmokePushAdmin(tokens, args.dryRun);
  } catch (err) {
    console.error("Smoke test failed:", err instanceof Error ? err.message : err);
    printCredentialHelp(err);
    process.exitCode = 1;
  }
}

await main();
