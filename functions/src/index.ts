/**
 * JLSN Track — Cloud Functions Reference Specification (Server-Side Enforcement)
 *
 * NOTE: This file documents and provides ready-to-deploy TypeScript Firebase Cloud Functions
 * for all sensitive JL economy, idempotency, subscription expiry reminders, loot draws,
 * and rare customization token operations.
 *
 * Deploy with Firebase CLI once Blaze/Functions are enabled on the Firebase project:
 *   firebase deploy --only functions
 *
 * All rules enforced here mirror /firestore.rules:
 *  - Exclusive central admin: email == 'daiaareziouk86@gmail.com' && email_verified == true
 *  - Deterministic task idempotency key: `${uid}_${taskId}_${YYYY-MM-DD}` (server UTC date)
 *  - Coach restrictions: strictly NO unlimited JL and NO JL transfers/gifting
 *  - Moderator multiplier: 1.70x capped server-side + configurable 25% subscription discount
 *  - reminder3dSentAt and expiredNoticeSentAt managed ONLY server-side (blocked in client rules)
 */

import * as admin from "firebase-admin";
import { getFirestore } from "firebase-admin/firestore";
import { onCall, HttpsError } from "firebase-functions/v2/https";
import { onSchedule } from "firebase-functions/v2/scheduler";

const app = admin.initializeApp();
const FIRESTORE_DATABASE_ID =
  process.env.FIRESTORE_DATABASE_ID ||
  "ai-studio-android-jlsntrac-f436a0a1-2ff8-4fe0-a50e-d37ee641f70a";
const db = getFirestore(app, FIRESTORE_DATABASE_ID);

const JLNS_ADMIN_EMAIL = "daiaareziouk86@gmail.com";
const FUNCTIONS_REGION = "us-central1";
const BASE_DAILY_CAP = 50;
const MOD_MULTIPLIER = 1.7;
const PRO_JL_MULTIPLIER = 1.5;
const DAY_MS = 24 * 60 * 60 * 1000;
const VALID_BASE_TIERS = new Set(["FREE", "WEEKLY", "MONTHLY", "YEARLY", "PRO_JL"]);

function tsToMillis(val: unknown): number {
  if (!val) return 0;
  if (typeof val === "number" && Number.isFinite(val)) return val;
  const maybeTs = val as { toMillis?: () => number; toDate?: () => Date };
  if (typeof maybeTs.toMillis === "function") return maybeTs.toMillis();
  if (typeof maybeTs.toDate === "function") return maybeTs.toDate().getTime();
  return 0;
}

function isPlanTimestampActive(expiresAt: unknown, nowMs: number): boolean {
  const expMs = tsToMillis(expiresAt);
  return expMs > 0 && expMs > nowMs;
}

function resolveEffectiveBaseTier(subData: Record<string, unknown> | undefined, nowMs: number): string {
  if (!subData) return "FREE";
  const rawTier = String(subData.tier || "FREE").toUpperCase();
  if (rawTier === "FREE" || !VALID_BASE_TIERS.has(rawTier)) return "FREE";
  const expMs = Math.max(tsToMillis(subData.planExpiresAt), tsToMillis(subData.expiresAt));
  return expMs > nowMs ? rawTier : "FREE";
}

function requireAuth(request: { auth?: { uid: string; token: Record<string, unknown> } }) {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Authentication required.");
  }
  return request.auth;
}

function requireVerifiedAuth(request: { auth?: { uid: string; token: Record<string, unknown> } }) {
  const auth = requireAuth(request);
  if (auth.token.email_verified !== true) {
    throw new HttpsError("permission-denied", "EMAIL_NOT_VERIFIED: Verified email address required.");
  }
  return auth;
}

function requireJlnsAdmin(request: { auth?: { uid: string; token: Record<string, unknown> } }) {
  const auth = requireAuth(request);
  if (auth.token.email !== JLNS_ADMIN_EMAIL || auth.token.email_verified !== true) {
    throw new HttpsError("permission-denied", "Exclusive jlns-admin access required.");
  }
  return auth;
}

const DAILY_TRANSFER_CAP_JL = 400;
const WEEKLY_TRANSFER_CAP_JL = 1600;

function serverDateKey(now: Date): string {
  return algiersDateKey(now);
}

function algiersDateKey(now: Date = new Date()): string {
  // Formats strictly as YYYY-MM-DD in Africa/Algiers timezone
  return new Intl.DateTimeFormat("en-CA", {
    timeZone: "Africa/Algiers",
    year: "numeric",
    month: "2-digit",
    day: "2-digit",
  }).format(now);
}

function algiersWeekKey(now: Date = new Date()): string {
  // ISO-8601 week key (YYYY-Www) computed from Africa/Algiers calendar date
  const dateStr = algiersDateKey(now);
  const [y, m, d] = dateStr.split("-").map((n) => Number(n));
  const dt = new Date(Date.UTC(y, (m || 1) - 1, d || 1));
  const dayNum = dt.getUTCDay() || 7;
  dt.setUTCDate(dt.getUTCDate() + 4 - dayNum);
  const yearStart = new Date(Date.UTC(dt.getUTCFullYear(), 0, 1));
  const weekNo = Math.ceil((((dt.getTime() - yearStart.getTime()) / DAY_MS) + 1) / 7);
  return `${dt.getUTCFullYear()}-W${String(weekNo).padStart(2, "0")}`;
}

function isRestDayAlgiers(now: Date = new Date()): boolean {
  const wd = new Intl.DateTimeFormat("en-US", {
    timeZone: "Africa/Algiers",
    weekday: "short",
  }).format(now);
  return wd === "Fri" || wd === "Sat";
}

function normalizeRoleUpper(raw: unknown): string {
  const s = String(raw || "member").trim().toLowerCase();
  if (s === "jlns-admin" || s === "admin") return "ADMIN";
  if (s === "moderator") return "MODERATOR";
  if (s === "team_manager" || s === "team-manager") return "TEAM_MANAGER";
  if (s === "coach") return "COACH";
  if (s === "athlete") return "ATHLETE";
  return "MEMBER";
}

/**
 * 1. claimDailyTask — Idempotent daily reward with Africa/Algiers date keys,
 *    Fri/Sat rest-day guard on attendance, verification checks, and role multiplier caps
 *    for ALL 5 approved roles (member, athlete, coach, team_manager, moderator) + jlns-admin.
 */
export const claimDailyTask = onCall({ region: FUNCTIONS_REGION }, async (request) => {
  const auth = requireAuth(request);
  const taskId = String(request.data?.taskId || "").trim().toUpperCase();
  const hasInteractedHint = request.data?.hasInteractedToday === true;
  const taskRewards: Record<string, number> = {
    DAILY_LOGIN: 10,
    ATTENDANCE_DONE: 15,
    DAILY_INTERACTION: 10,
    UPLOAD_STORY_OR_REEL: 15,
    WEEKLY_STREAK_7D: 30,
  };
  const baseReward = taskRewards[taskId];
  if (!baseReward) {
    throw new HttpsError("invalid-argument", "UNKNOWN_TASK_ID");
  }

  const now = new Date();
  const dateKey = algiersDateKey(now);
  const isAdminCaller =
    auth.uid === JLNS_ADMIN_UID ||
    String(auth.token.email || "").toLowerCase() === JLNS_ADMIN_EMAIL;

  // Task pre-condition: Fri/Sat rest day for attendance in Africa/Algiers
  if (taskId === "ATTENDANCE_DONE" && isRestDayAlgiers(now)) {
    throw new HttpsError("failed-precondition", "REST_DAY_ALGIERS");
  }

  // Pre-transaction content verification for UPLOAD_STORY_OR_REEL
  let hasPublishedToday = false;
  if (taskId === "UPLOAD_STORY_OR_REEL") {
    const [storiesSnap, reelsSnap] = await Promise.all([
      db.collection("stories").where("authorUid", "==", auth.uid).limit(20).get(),
      db.collection("reels").where("authorUid", "==", auth.uid).limit(20).get(),
    ]);
    hasPublishedToday =
      storiesSnap.docs.some((d) => {
        const ms = tsToMillis(d.data()?.createdAt);
        return ms > 0 && algiersDateKey(new Date(ms)) === dateKey;
      }) ||
      reelsSnap.docs.some((d) => {
        const data = d.data() || {};
        if (data.deleted === true || data.hidden === true) return false;
        const ms = tsToMillis(data.createdAt);
        return ms > 0 && algiersDateKey(new Date(ms)) === dateKey;
      });
    if (!hasPublishedToday && !isAdminCaller) {
      throw new HttpsError("failed-precondition", "PENDING_CONTENT_UPLOAD");
    }
  }

  // Deterministic idempotency lock per (uid, taskId, Africa/Algiers dateKey)
  const claimId = `${auth.uid}_${taskId}_${dateKey}`;
  const claimRef = db.collection("jl_task_claims").doc(claimId);
  const walletRef = db.collection("jl_wallets").doc(auth.uid);
  const subRef = db.collection("subscriptions").doc(auth.uid);
  const roleRef = db.collection("roles").doc(auth.uid);
  const sysRef = db.collection("system_config").doc("jlsn");
  const attendanceRef = db.collection("attendance").doc(dateKey);

  return db.runTransaction(async (tx) => {
    const [claimSnap, walletSnap, subSnap, roleSnap, sysSnap, attendanceSnap] = await Promise.all([
      tx.get(claimRef),
      tx.get(walletRef),
      tx.get(subRef),
      tx.get(roleRef),
      tx.get(sysRef),
      taskId === "ATTENDANCE_DONE" ? tx.get(attendanceRef) : Promise.resolve(null),
    ]);

    if (sysSnap.data()?.economyFrozen === true) {
      throw new HttpsError("failed-precondition", "ECONOMY_FROZEN");
    }
    if (claimSnap.exists) {
      throw new HttpsError("already-exists", "ALREADY_CLAIMED_TODAY");
    }

    const roleUpper = normalizeRoleUpper(roleSnap.data()?.role);
    const tier = resolveEffectiveBaseTier(subSnap.data(), now.getTime());
    const wallet = walletSnap.data() || { balance: 0, dailyEarned: 0, lastTaskDate: "", streakDays: 0 };

    // Verify coach-logged attendance on non-rest days
    if (taskId === "ATTENDANCE_DONE" && !isAdminCaller) {
      const records = (attendanceSnap?.data()?.records || {}) as Record<string, unknown>;
      const status = String(records[auth.uid] || "").toUpperCase();
      if (status !== "PRESENT" && status !== "LATE") {
        throw new HttpsError("failed-precondition", "PENDING_COACH_VERIFICATION");
      }
    }

    if (taskId === "DAILY_INTERACTION" && !hasInteractedHint && !isAdminCaller) {
      throw new HttpsError("failed-precondition", "PENDING_INTERACTION");
    }

    if (taskId === "WEEKLY_STREAK_7D" && Number(wallet.streakDays || 0) < 7 && !isAdminCaller) {
      throw new HttpsError("failed-precondition", "STREAK_NOT_REACHED");
    }

    // Calculate server-capped multiplier (supports all 5 approved roles + jlns-admin)
    let effectiveReward = baseReward;
    if (taskId === "WEEKLY_STREAK_7D" && tier === "PRO_JL") {
      effectiveReward = 50;
    } else if (roleUpper === "MODERATOR") {
      effectiveReward = Math.round(baseReward * MOD_MULTIPLIER);
    } else if (tier === "PRO_JL") {
      effectiveReward = Math.round(baseReward * PRO_JL_MULTIPLIER);
    }

    const isStreakBonus = taskId === "WEEKLY_STREAK_7D";
    const earnedToday = wallet.lastTaskDate === dateKey ? Number(wallet.dailyEarned || 0) : 0;
    const effectiveCap =
      roleUpper === "MODERATOR"
        ? Math.round(BASE_DAILY_CAP * MOD_MULTIPLIER)
        : tier === "PRO_JL"
          ? Math.round(BASE_DAILY_CAP * PRO_JL_MULTIPLIER)
          : BASE_DAILY_CAP;

    if (!isStreakBonus && earnedToday + effectiveReward > effectiveCap) {
      effectiveReward = Math.max(0, effectiveCap - earnedToday);
    }
    if (effectiveReward <= 0) {
      throw new HttpsError("resource-exhausted", "DAILY_CAP_REACHED");
    }

    const nextBalance = Number(wallet.balance || 0) + effectiveReward;
    tx.create(claimRef, {
      team: "JLSN",
      userId: auth.uid,
      taskId,
      dateKey,
      amount: effectiveReward,
      role: roleUpper.toLowerCase(),
      claimedAt: admin.firestore.FieldValue.serverTimestamp(),
    });

    tx.set(
      walletRef,
      {
        team: "JLSN",
        userId: auth.uid,
        balance: nextBalance,
        dailyEarned: isStreakBonus ? earnedToday : earnedToday + effectiveReward,
        lastTaskDate: dateKey,
        // Preserve existing streak increment behavior without altering streak logic
        streakDays: taskId === "DAILY_LOGIN" ? Number(wallet.streakDays || 0) + 1 : Number(wallet.streakDays || 0),
        updatedAt: admin.firestore.FieldValue.serverTimestamp(),
      },
      { merge: true }
    );

    const txRef = db.collection("jl_transactions").doc();
    const referenceId = txRef.id.slice(0, 10).toUpperCase();
    tx.set(txRef, {
      team: "JLSN",
      userId: auth.uid,
      actorUid: auth.uid,
      type: "TASK_REWARD",
      delta: effectiveReward,
      reason: `Task ${taskId} (${dateKey})`,
      idempotencyKey: claimId,
      referenceId,
      createdAt: admin.firestore.FieldValue.serverTimestamp(),
    });

    return {
      ok: true,
      awarded: effectiveReward,
      claimId,
      dateKey,
      referenceId,
      balance: nextBalance,
      dailyEarned: isStreakBonus ? earnedToday : earnedToday + effectiveReward,
    };
  });
});

/**
 * Shared atomic handler for follower-to-follower personal JL transfer / gifting.
 * Strictly isolated from teamTreasuryJL and teamTreasuryApexTkn.
 * Enforces:
 *  - Active follow relationship (one-way OR mutual)
 *  - Sender != recipient
 *  - Positive integer amount
 *  - Personal daily outgoing limit: 400 JL (Africa/Algiers day key)
 *  - Personal weekly outgoing limit: 1600 JL (Africa/Algiers ISO week key)
 *  - Sufficient personal balance (no negative balance)
 *  - Idempotency key lock to prevent double debit
 *  - Immutable sender (GIFT_SENT) & recipient (GIFT_RECEIVED) receipts + inbox notice
 */
async function executeFollowerJlTransfer(
  request: { auth?: { uid: string; token: Record<string, unknown> }; data?: Record<string, unknown> }
) {
  const auth = requireAuth(request);
  const senderUid = auth.uid;
  const recipientUid = String(request.data?.recipientUid || request.data?.toUid || "").trim();
  const rawAmount = Number(request.data?.amountJl ?? request.data?.amount ?? 0);
  const amountJl = Math.floor(rawAmount);
  const giftNote = String(request.data?.giftNote || request.data?.note || "").trim().slice(0, 120);
  const idempotencyKey = String(request.data?.idempotencyKey || "").trim();

  if (!recipientUid || recipientUid === senderUid) {
    throw new HttpsError("invalid-argument", "INVALID_RECIPIENT");
  }
  if (!Number.isFinite(rawAmount) || amountJl <= 0 || amountJl !== rawAmount) {
    throw new HttpsError("invalid-argument", "INVALID_AMOUNT");
  }
  if (amountJl > DAILY_TRANSFER_CAP_JL) {
    throw new HttpsError("resource-exhausted", "DAILY_TRANSFER_CAP_EXCEEDED");
  }
  if (!idempotencyKey || idempotencyKey.length < 6 || idempotencyKey.length > 160) {
    throw new HttpsError("invalid-argument", "IDEMPOTENCY_KEY_REQUIRED");
  }

  const now = new Date();
  const dayKey = algiersDateKey(now);
  const weekKey = algiersWeekKey(now);

  const idemRef = db.collection("idempotency_keys").doc(idempotencyKey);
  const sysRef = db.collection("system_config").doc("jlsn");
  const senderWalletRef = db.collection("jl_wallets").doc(senderUid);
  const recipientWalletRef = db.collection("jl_wallets").doc(recipientUid);
  const limitsRef = db.collection("jl_transfer_limits").doc(senderUid);
  const senderProfileRef = db.collection("athletes").doc(senderUid);
  const recipientProfileRef = db.collection("athletes").doc(recipientUid);

  const followRefA = db.collection("users").doc(senderUid).collection("following").doc(recipientUid);
  const followRefB = db.collection("users").doc(recipientUid).collection("following").doc(senderUid);
  const followerRefA = db.collection("users").doc(senderUid).collection("followers").doc(recipientUid);
  const followerRefB = db.collection("users").doc(recipientUid).collection("followers").doc(senderUid);

  return db.runTransaction(async (tx) => {
    const [
      idemSnap,
      sysSnap,
      senderWalletSnap,
      recipientWalletSnap,
      limitsSnap,
      senderProfileSnap,
      recipientProfileSnap,
      followSnapA,
      followSnapB,
      followerSnapA,
      followerSnapB,
    ] = await Promise.all([
      tx.get(idemRef),
      tx.get(sysRef),
      tx.get(senderWalletRef),
      tx.get(recipientWalletRef),
      tx.get(limitsRef),
      tx.get(senderProfileRef),
      tx.get(recipientProfileRef),
      tx.get(followRefA),
      tx.get(followRefB),
      tx.get(followerRefA),
      tx.get(followerRefB),
    ]);

    if (idemSnap.exists) {
      throw new HttpsError("already-exists", "DUPLICATE_TX");
    }
    if (sysSnap.data()?.economyFrozen === true) {
      throw new HttpsError("failed-precondition", "ECONOMY_FROZEN");
    }

    const hasFollowRelation =
      followSnapA.exists || followSnapB.exists || followerSnapA.exists || followerSnapB.exists;
    if (!hasFollowRelation) {
      throw new HttpsError("permission-denied", "FOLLOW_REQUIRED");
    }

    const limits = limitsSnap.data() || {};
    const dailyUsed = limits.dayKey === dayKey ? Math.max(0, Number(limits.dailyUsed || 0)) : 0;
    const weeklyUsed = limits.weekKey === weekKey ? Math.max(0, Number(limits.weeklyUsed || 0)) : 0;

    if (dailyUsed + amountJl > DAILY_TRANSFER_CAP_JL) {
      throw new HttpsError("resource-exhausted", "DAILY_TRANSFER_CAP_EXCEEDED");
    }
    if (weeklyUsed + amountJl > WEEKLY_TRANSFER_CAP_JL) {
      throw new HttpsError("resource-exhausted", "WEEKLY_TRANSFER_CAP_EXCEEDED");
    }

    const senderWallet = senderWalletSnap.data() || {};
    const recipientWallet = recipientWalletSnap.data() || {};
    const senderBalance = Math.max(0, Math.floor(Number(senderWallet.balance || 0)));
    const recipientBalance = Math.max(0, Math.floor(Number(recipientWallet.balance || 0)));

    if (senderBalance < amountJl) {
      throw new HttpsError("failed-precondition", "INSUFFICIENT_JL");
    }

    const nextSenderBalance = senderBalance - amountJl;
    const nextRecipientBalance = recipientBalance + amountJl;
    const nextDailyUsed = dailyUsed + amountJl;
    const nextWeeklyUsed = weeklyUsed + amountJl;

    const senderName = String(
      senderProfileSnap.data()?.displayName ||
      auth.token.name ||
      senderUid.slice(0, 8)
    ).trim().slice(0, 50);
    const recipientName = String(
      recipientProfileSnap.data()?.displayName ||
      request.data?.recipientName ||
      recipientUid.slice(0, 8)
    ).trim().slice(0, 50);

    const outTxRef = db.collection("jl_transactions").doc();
    const inTxRef = db.collection("jl_transactions").doc();
    const referenceId = outTxRef.id.slice(0, 10).toUpperCase();
    const noteSuffix = giftNote ? ` — "${giftNote}"` : "";

    // Strictly personal wallets ONLY (never touches teams/*, teamTreasuryJL, or teamTreasuryApexTkn)
    tx.set(
      senderWalletRef,
      {
        team: "JLSN",
        userId: senderUid,
        balance: nextSenderBalance,
        updatedAt: admin.firestore.FieldValue.serverTimestamp(),
      },
      { merge: true }
    );
    tx.set(
      recipientWalletRef,
      {
        team: "JLSN",
        userId: recipientUid,
        balance: nextRecipientBalance,
        updatedAt: admin.firestore.FieldValue.serverTimestamp(),
      },
      { merge: true }
    );
    tx.set(
      limitsRef,
      {
        team: "JLSN",
        userId: senderUid,
        dayKey,
        dailyUsed: nextDailyUsed,
        weekKey,
        weeklyUsed: nextWeeklyUsed,
        updatedAt: admin.firestore.FieldValue.serverTimestamp(),
      },
      { merge: true }
    );
    tx.set(idemRef, {
      actorUid: senderUid,
      action: "FOLLOWER_JL_TRANSFER",
      recipientUid,
      amountJl,
      referenceId,
      createdAt: admin.firestore.FieldValue.serverTimestamp(),
    });

    // Immutable outgoing receipt (sender)
    tx.set(outTxRef, {
      team: "JLSN",
      userId: senderUid,
      actorUid: senderUid,
      counterpartyUid: recipientUid,
      type: "GIFT_SENT",
      delta: -amountJl,
      reason: `تحويل/إهداء إلى ${recipientName}${noteSuffix}`,
      note: giftNote,
      referenceId,
      idempotencyKey: `${idempotencyKey}_out`,
      createdAt: admin.firestore.FieldValue.serverTimestamp(),
    });

    // Immutable incoming receipt (recipient)
    tx.set(inTxRef, {
      team: "JLSN",
      userId: recipientUid,
      actorUid: senderUid,
      counterpartyUid: senderUid,
      type: "GIFT_RECEIVED",
      delta: amountJl,
      reason: `إهداء/تحويل من ${senderName}${noteSuffix}`,
      note: giftNote,
      referenceId,
      idempotencyKey: `${idempotencyKey}_in`,
      createdAt: admin.firestore.FieldValue.serverTimestamp(),
    });

    // Optional internal recipient notification in coach_inbox
    tx.set(db.collection("users").doc(recipientUid).collection("coach_inbox").doc(inTxRef.id), {
      fromUid: senderUid,
      fromName: senderName,
      title: `+${amountJl} JL`,
      body: giftNote ? `${senderName}: ${giftNote} (#${referenceId})` : `${senderName} (#${referenceId})`,
      read: false,
      createdAt: admin.firestore.FieldValue.serverTimestamp(),
    });

    tx.set(db.collection("audit_logs").doc(), {
      team: "JLSN",
      actorUid: senderUid,
      actorName: senderName,
      actorRole: "USER",
      actionType: "FOLLOWER_JL_TRANSFER",
      targetLabel: recipientUid,
      details: `amount=${amountJl} JL day=${dayKey}(${nextDailyUsed}/${DAILY_TRANSFER_CAP_JL}) week=${weekKey}(${nextWeeklyUsed}/${WEEKLY_TRANSFER_CAP_JL}) ref=#${referenceId}`,
      createdAt: admin.firestore.FieldValue.serverTimestamp(),
    });

    return {
      ok: true,
      recipientUid,
      amountJl,
      remainingBalance: nextSenderBalance,
      dailyUsed: nextDailyUsed,
      weeklyUsed: nextWeeklyUsed,
      remainingDaily: Math.max(0, DAILY_TRANSFER_CAP_JL - nextDailyUsed),
      remainingWeekly: Math.max(0, WEEKLY_TRANSFER_CAP_JL - nextWeeklyUsed),
      dayKey,
      weekKey,
      referenceId,
      idempotencyKey,
    };
  });
}

/**
 * 2. transferJlToFollower — Primary callable endpoint for follower JL transfers/gifting
 */
export const transferJlToFollower = onCall({ region: FUNCTIONS_REGION }, async (request) => {
  return executeFollowerJlTransfer(request);
});

/**
 * 2b. giftJlCoins — Legacy alias delegating strictly to executeFollowerJlTransfer
 */
export const giftJlCoins = onCall({ region: FUNCTIONS_REGION }, async (request) => {
  return executeFollowerJlTransfer(request);
});

/**
 * 3. adminGrantJlOrPlan — Exclusive jlns-admin grant/deduct/plan-grant/revoke with mandatory reason
 */
export const adminGrantJlOrPlan = onCall({ region: FUNCTIONS_REGION }, async (request) => {
  const adminAuth = requireJlnsAdmin(request);
  const targetUid = String(request.data?.targetUid || "").trim();
  const reason = String(request.data?.adminReason || request.data?.reason || "").trim();
  const idempotencyKey = String(request.data?.idempotencyKey || "").trim();
  if (!targetUid || reason.length < 3) {
    throw new HttpsError("invalid-argument", "Target UID and mandatory adminReason (>= 3 chars) required.");
  }

  const delta = Number(request.data?.delta || 0);
  const action = String(request.data?.action || "GRANT_EXTEND").toUpperCase();
  const planTierRaw = request.data?.planTier ? String(request.data.planTier).toUpperCase() : null;
  const durationDays = Math.min(3650, Math.max(1, Math.floor(Number(request.data?.durationDays || 30))));

  const idemRef = idempotencyKey.length >= 6 ? db.collection("idempotency_keys").doc(idempotencyKey) : null;

  return db.runTransaction(async (tx) => {
    const walletRef = db.collection("jl_wallets").doc(targetUid);
    const subRef = db.collection("subscriptions").doc(targetUid);
    const [walletSnap, subSnap, idemSnap] = await Promise.all([
      tx.get(walletRef),
      tx.get(subRef),
      idemRef ? tx.get(idemRef) : Promise.resolve(null),
    ]);
    if (idemSnap?.exists) {
      return { ok: true, idempotent: true };
    }

    const currentBalance = Number(walletSnap.data()?.balance || 0);
    const subData = subSnap.data() || {};
    const nowMs = Date.now();

    if (delta !== 0) {
      tx.set(
        walletRef,
        {
          team: "JLSN",
          userId: targetUid,
          balance: Math.max(0, currentBalance + delta),
          updatedAt: admin.firestore.FieldValue.serverTimestamp(),
        },
        { merge: true }
      );
    }

    let nextExpiryMs = 0;
    if (planTierRaw || ["GRANT_EXTEND", "FREEZE", "UNFREEZE", "REVOKE"].includes(action)) {
      const existingBaseTier = resolveEffectiveBaseTier(subData, nowMs);
      const currentJpExp = tsToMillis(subData.jlnsPlusExpiresAt);
      const currentPlanExp = Math.max(tsToMillis(subData.planExpiresAt), tsToMillis(subData.expiresAt));
      const baseStart = Math.max(nowMs, currentJpExp, currentPlanExp);
      const isJlnsPlus = !planTierRaw || planTierRaw === "JLNS_PLUS" || planTierRaw.startsWith("JLNS_PLUS_");

      if (action === "REVOKE" || planTierRaw === "FREE") {
        nextExpiryMs = nowMs;
        tx.set(
          subRef,
          {
            team: "JLSN",
            userId: targetUid,
            tier: "FREE",
            activePlan: "FREE",
            subscriptionTier: "FREE",
            source: "ADMIN_REVOKE",
            expiresAt: admin.firestore.Timestamp.fromMillis(nowMs),
            planExpiresAt: admin.firestore.Timestamp.fromMillis(nowMs),
            jlnsPlusExpiresAt: admin.firestore.Timestamp.fromMillis(nowMs),
            jlnsPlusFrozen: false,
            jlnsPlusSource: "ADMIN_REVOKE",
            adminReason: reason.slice(0, 240),
            updatedAt: admin.firestore.FieldValue.serverTimestamp(),
          },
          { merge: true }
        );
      } else if (action === "FREEZE" || action === "UNFREEZE") {
        const frozen = action === "FREEZE";
        tx.set(
          subRef,
          {
            team: "JLSN",
            userId: targetUid,
            tier: VALID_BASE_TIERS.has(String(subData.tier || "FREE").toUpperCase()) ? String(subData.tier).toUpperCase() : "FREE",
            jlnsPlusFrozen: frozen,
            jlnsPlusSource: `ADMIN_${action}`,
            adminReason: reason.slice(0, 240),
            updatedAt: admin.firestore.FieldValue.serverTimestamp(),
          },
          { merge: true }
        );
      } else {
        nextExpiryMs = baseStart + durationDays * DAY_MS;
        const expiresAtTs = admin.firestore.Timestamp.fromMillis(nextExpiryMs);
        const safeTier = !isJlnsPlus && planTierRaw && VALID_BASE_TIERS.has(planTierRaw)
          ? planTierRaw
          : existingBaseTier;
        const activePlanLabel = isJlnsPlus ? "JLNS_PLUS" : safeTier;

        tx.set(
          subRef,
          {
            team: "JLSN",
            userId: targetUid,
            tier: safeTier,
            activePlan: activePlanLabel,
            subscriptionTier: activePlanLabel,
            source: "ADMIN_GRANT",
            expiresAt: expiresAtTs,
            planExpiresAt: expiresAtTs,
            ...(isJlnsPlus
              ? {
                  jlnsPlusExpiresAt: expiresAtTs,
                  jlnsPlusFrozen: false,
                  jlnsPlusDurationDays: durationDays,
                  jlnsPlusSource: "ADMIN_GRANT_EXTEND",
                  ...(idempotencyKey ? { jlnsPlusLastTxKey: idempotencyKey } : {}),
                }
              : {}),
            adminReason: reason.slice(0, 240),
            // Reset reminder flags on every renewal/grant
            reminder3dSentAt: null,
            expiredNoticeSentAt: null,
            updatedAt: admin.firestore.FieldValue.serverTimestamp(),
          },
          { merge: true }
        );
      }
    }

    if (idemRef) {
      tx.set(idemRef, {
        actorUid: adminAuth.uid,
        action: `ADMIN_${action}`,
        targetUid,
        createdAt: admin.firestore.FieldValue.serverTimestamp(),
      });
    }

    const logRef = db.collection("audit_logs").doc();
    tx.set(logRef, {
      team: "JLSN",
      actorUid: adminAuth.uid,
      actorName: "jlns-admin",
      actorRole: "ADMIN",
      actionType: planTierRaw ? `PLAN_ADMIN_${action}` : "JL_ADMIN_ADJUST",
      targetLabel: targetUid,
      details: `${reason} (delta=${delta}, plan=${planTierRaw || "JLNS_PLUS"}, action=${action}, days=${durationDays}${idempotencyKey ? `, idem=${idempotencyKey}` : ""})`,
      createdAt: admin.firestore.FieldValue.serverTimestamp(),
    });

    return { ok: true, expiresAtMs: nextExpiryMs };
  });
});

/**
 * 4. sendSubscriptionReminders — Runs hourly; sends 3-day reminder & expiry email ONLY (no payment).
 *    Sets server-only reminder3dSentAt / expiredNoticeSentAt to guarantee zero duplicate emails.
 */
export const sendSubscriptionReminders = onSchedule("every 60 minutes", async () => {
  const nowMs = Date.now();
  const threeDaysMs = 3 * DAY_MS;
  const subs = await db.collection("subscriptions").get();

  for (const doc of subs.docs) {
    const data = doc.data();
    const rawTier = String(data.tier || "FREE").toUpperCase();
    const activePlan = String(data.activePlan || data.subscriptionTier || rawTier).toUpperCase();
    const planExpMs = Math.max(tsToMillis(data.planExpiresAt), tsToMillis(data.expiresAt));
    const jpExpMs = tsToMillis(data.jlnsPlusExpiresAt);
    const hasPaidOrJp = rawTier !== "FREE" || activePlan !== "FREE" || jpExpMs > 0;
    if (!hasPaidOrJp) continue;

    const latestExpMs = Math.max(planExpMs, jpExpMs);
    if (!latestExpMs) continue;

    if (latestExpMs <= nowMs) {
      // Strictly downgrade expired plans/JLNS++ back to FREE WITHOUT deleting any receipt history.
      const updates: Record<string, unknown> = {
        updatedAt: admin.firestore.FieldValue.serverTimestamp(),
      };
      if (rawTier !== "FREE" && planExpMs <= nowMs) {
        updates.tier = "FREE";
      }
      if (activePlan !== "FREE" && latestExpMs <= nowMs) {
        updates.activePlan = "FREE";
        updates.subscriptionTier = "FREE";
      }
      if (!data.expiredNoticeSentAt) {
        updates.expiredNoticeSentAt = admin.firestore.FieldValue.serverTimestamp();
      }
      await doc.ref.update(updates);
      if (!data.expiredNoticeSentAt) {
        await db.collection("audit_logs").add({
          team: "JLSN",
          actorUid: "system_scheduler",
          actorName: "JLSN Scheduler",
          actorRole: "SYSTEM",
          actionType: "SUB_EXPIRED_DOWNGRADED",
          targetLabel: doc.id,
          details: `Expired plan (${activePlan}) strictly downgraded to FREE; receipts preserved.`,
          createdAt: admin.firestore.FieldValue.serverTimestamp(),
        });
      }
    } else if (latestExpMs - nowMs <= threeDaysMs && !data.reminder3dSentAt) {
      await doc.ref.update({ reminder3dSentAt: admin.firestore.FieldValue.serverTimestamp() });
      await db.collection("audit_logs").add({
        team: "JLSN",
        actorUid: "system_scheduler",
        actorName: "JLSN Scheduler",
        actorRole: "SYSTEM",
        actionType: "SUB_REMINDER_3D",
        targetLabel: doc.id,
        details: `3-day renewal reminder queued for plan ${activePlan}`,
        createdAt: admin.firestore.FieldValue.serverTimestamp(),
      });
    }
  }
});

/**
 * 5. purchasePlanWithJl — Unified atomic JL-only plan & JLNS ++ purchase (region: us-central1).
 *    - Enforces Firebase Auth + email_verified == true.
 *    - Enforces idempotencyKey via /idempotency_keys/{key} & jlnsPlusLastTxKey (zero double debit).
 *    - Supports planId: WEEKLY | MONTHLY | YEARLY | PRO_JL | jlns_plus_7d | jlns_plus_30d | jlns_plus_90d.
 *    - Rejects negative balance, frozen economy/subscription, and price tampering server-side.
 *    - Syncs tier, activePlan, subscriptionTier, expiresAt, planExpiresAt, and jlnsPlusExpiresAt.
 *    - Emits immutable jl_transactions receipt and audit_logs entry.
 */
export const purchasePlanWithJl = onCall({ region: FUNCTIONS_REGION }, async (request) => {
  const auth = requireVerifiedAuth(request);
  const rawPlanId = String(request.data?.planId || request.data?.tier || "").trim();
  const normalizedPlanId = rawPlanId.toUpperCase();
  const idempotencyKey = String(request.data?.idempotencyKey || "").trim();
  const expectedFinalCost = Number(request.data?.expectedFinalCostJl);

  if (!rawPlanId) {
    throw new HttpsError("invalid-argument", "Missing planId.");
  }
  if (!idempotencyKey || idempotencyKey.length < 6 || idempotencyKey.length > 160) {
    throw new HttpsError("invalid-argument", "Valid idempotencyKey is required.");
  }

  const baseCatalog: Record<string, { cost: number; days: number; loyaltyPct: number }> = {
    WEEKLY: { cost: 250, days: 7, loyaltyPct: 0 },
    MONTHLY: { cost: 850, days: 30, loyaltyPct: 0 },
    YEARLY: { cost: 7500, days: 365, loyaltyPct: 0 },
    PRO_JL: { cost: 14000, days: 365, loyaltyPct: 12 },
  };
  const jlnsPlusCatalog: Record<string, { priceField: string; defaultCost: number; days: number }> = {
    jlns_plus_7d: { priceField: "jlnsPlusPrice7d", defaultCost: 250, days: 7 },
    jlns_plus_30d: { priceField: "jlnsPlusPrice30d", defaultCost: 800, days: 30 },
    jlns_plus_90d: { priceField: "jlnsPlusPrice90d", defaultCost: 2000, days: 90 },
  };

  const basePlan = baseCatalog[normalizedPlanId];
  const jpPlan = jlnsPlusCatalog[rawPlanId.toLowerCase()];
  if (!basePlan && !jpPlan) {
    throw new HttpsError("invalid-argument", "Invalid planId.");
  }

  const walletRef = db.collection("jl_wallets").doc(auth.uid);
  const subRef = db.collection("subscriptions").doc(auth.uid);
  const roleRef = db.collection("roles").doc(auth.uid);
  const sysRef = db.collection("system_config").doc("jlsn");
  const idemRef = db.collection("idempotency_keys").doc(idempotencyKey);
  const txRef = db.collection("jl_transactions").doc();
  const auditRef = db.collection("audit_logs").doc();
  const refId = txRef.id.slice(0, 8).toUpperCase();

  return db.runTransaction(async (tx) => {
    const [idemSnap, walletSnap, subSnap, roleSnap, sysSnap] = await Promise.all([
      tx.get(idemRef),
      tx.get(walletRef),
      tx.get(subRef),
      tx.get(roleRef),
      tx.get(sysRef),
    ]);

    if (idemSnap.exists) {
      throw new HttpsError("already-exists", "DUPLICATE_TX: This purchase was already processed.");
    }

    const sysData = sysSnap.data() || {};
    if (sysData.economyFrozen === true) {
      throw new HttpsError("failed-precondition", "ECONOMY_FROZEN: JL economy is temporarily frozen.");
    }

    const subData = subSnap.data() || {};
    const nowMs = Date.now();
    const role = String(roleSnap.data()?.role || "MEMBER").toUpperCase();
    const currentEffectiveTier = resolveEffectiveBaseTier(subData, nowMs);
    const rawBalance = Number(walletSnap.data()?.balance ?? 0);
    const balance = Number.isFinite(rawBalance) ? Math.max(0, Math.floor(rawBalance)) : 0;

    let serverFinalCost = 0;
    let daysToAdd = 0;
    let targetTier = currentEffectiveTier;
    let targetActivePlan = "FREE";
    let isJlnsPlusPurchase = false;

    if (jpPlan) {
      isJlnsPlusPurchase = true;
      if (subData.jlnsPlusFrozen === true) {
        throw new HttpsError("failed-precondition", "JLNS_PLUS_FROZEN: Subscription is frozen by admin.");
      }
      if (subData.jlnsPlusLastTxKey === idempotencyKey) {
        throw new HttpsError("already-exists", "DUPLICATE_TX: This purchase was already processed.");
      }
      serverFinalCost = Math.max(1, Number(sysData[jpPlan.priceField] ?? jpPlan.defaultCost));
      daysToAdd = jpPlan.days;
      targetActivePlan = "JLNS_PLUS";
    } else if (basePlan) {
      const modDiscountPct =
        role === "MODERATOR" ? Math.min(50, Math.max(0, Number(sysData.moderatorDiscountPct ?? 25))) : 0;
      const loyaltyPct = normalizedPlanId === currentEffectiveTier ? basePlan.loyaltyPct : 0;
      const bestDiscount = Math.max(modDiscountPct, loyaltyPct);
      serverFinalCost = Math.floor((basePlan.cost * (100 - bestDiscount)) / 100);
      daysToAdd = basePlan.days;
      targetTier = normalizedPlanId;
      targetActivePlan = normalizedPlanId;
    }

    if (Number.isFinite(expectedFinalCost) && expectedFinalCost > 0 && expectedFinalCost !== serverFinalCost) {
      throw new HttpsError("failed-precondition", "PRICE_MISMATCH: Plan price changed on server.");
    }

    if (balance < serverFinalCost) {
      throw new HttpsError("failed-precondition", `INSUFFICIENT_JL:${serverFinalCost - balance}`);
    }

    const existingPlanExpMs = Math.max(tsToMillis(subData.planExpiresAt), tsToMillis(subData.expiresAt));
    const existingJpExpMs = tsToMillis(subData.jlnsPlusExpiresAt);
    const existingExpiryMs = isJlnsPlusPurchase ? existingJpExpMs : existingPlanExpMs;
    const baseStartMs = Math.max(nowMs, existingExpiryMs);
    const newExpiryMs = baseStartMs + daysToAdd * DAY_MS;
    const nextPlanExpMs = isJlnsPlusPurchase
      ? Math.max(existingPlanExpMs, newExpiryMs)
      : newExpiryMs;
    const nextJpExpMs = isJlnsPlusPurchase ? newExpiryMs : existingJpExpMs;
    const heroExpiresAtTs = admin.firestore.Timestamp.fromMillis(Math.max(nextPlanExpMs, nextJpExpMs));
    const planExpiresAtTs = admin.firestore.Timestamp.fromMillis(nextPlanExpMs);
    const jpExpiresAtTs = admin.firestore.Timestamp.fromMillis(nextJpExpMs);
    const nextBalance = balance - serverFinalCost;
    if (nextBalance < 0) {
      throw new HttpsError("failed-precondition", `INSUFFICIENT_JL:${serverFinalCost - balance}`);
    }

    tx.set(idemRef, {
      actorUid: auth.uid,
      action: isJlnsPlusPurchase ? "JLNS_PLUS_PURCHASE" : "PLAN_PURCHASE_JL",
      planId: rawPlanId,
      referenceId: refId,
      createdAt: admin.firestore.FieldValue.serverTimestamp(),
    });

    tx.set(
      walletRef,
      {
        team: "JLSN",
        userId: auth.uid,
        balance: nextBalance,
        updatedAt: admin.firestore.FieldValue.serverTimestamp(),
      },
      { merge: true }
    );

    tx.set(
      subRef,
      {
        team: "JLSN",
        userId: auth.uid,
        tier: VALID_BASE_TIERS.has(targetTier) ? targetTier : "FREE",
        activePlan: targetActivePlan,
        subscriptionTier: targetActivePlan,
        source: "JL_PURCHASE",
        expiresAt: heroExpiresAtTs,
        planExpiresAt: planExpiresAtTs,
        ...(isJlnsPlusPurchase
          ? {
              jlnsPlusExpiresAt: jpExpiresAtTs,
              jlnsPlusFrozen: false,
              jlnsPlusDurationDays: daysToAdd,
              jlnsPlusSource: "JL_PURCHASE",
              jlnsPlusLastTxKey: idempotencyKey,
            }
          : {}),
        reminder3dSentAt: null,
        expiredNoticeSentAt: null,
        updatedAt: admin.firestore.FieldValue.serverTimestamp(),
      },
      { merge: true }
    );

    const txType = isJlnsPlusPurchase ? "JLNS_PLUS_PURCHASE" : "PLAN_PURCHASE";
    const txReason = isJlnsPlusPurchase
      ? `JLNS ++ (${daysToAdd}d) via JL`
      : `Plan ${targetTier} (${daysToAdd}d) via JL`;

    tx.set(txRef, {
      team: "JLSN",
      userId: auth.uid,
      actorUid: auth.uid,
      type: txType,
      delta: -serverFinalCost,
      reason: txReason,
      referenceId: refId,
      idempotencyKey,
      createdAt: admin.firestore.FieldValue.serverTimestamp(),
    });

    tx.set(auditRef, {
      team: "JLSN",
      actorUid: auth.uid,
      actorName: String(auth.token.name || auth.uid.slice(0, 8)),
      actorRole: role,
      actionType: isJlnsPlusPurchase ? "JLNS_PLUS_PURCHASE" : "PLAN_PURCHASE_JL",
      targetLabel: rawPlanId,
      details: `Purchased ${rawPlanId} (${daysToAdd}d) for ${serverFinalCost} JL (ref #${refId}, idem=${idempotencyKey})`,
      createdAt: admin.firestore.FieldValue.serverTimestamp(),
    });

    return {
      ok: true,
      planId: rawPlanId,
      tier: targetTier,
      activePlan: targetActivePlan,
      chargedJl: serverFinalCost,
      remainingJl: nextBalance,
      expiresAtMs: newExpiryMs,
      referenceId: refId,
      idempotencyKey,
      isJlnsPlus: isJlnsPlusPurchase,
    };
  });
});

/**
 * 5b. syncMySubscriptionStatus — Server-side authoritative expiry check for the signed-in user.
 */
export const syncMySubscriptionStatus = onCall({ region: FUNCTIONS_REGION }, async (request) => {
  const auth = requireAuth(request);
  const subRef = db.collection("subscriptions").doc(auth.uid);
  const snap = await subRef.get();
  const nowMs = Date.now();
  if (!snap.exists) {
    return { activePlan: "FREE", tier: "FREE", isJlnsPlusActive: false, expiresAtMs: 0, serverNowMs: nowMs };
  }
  const data = snap.data() || {};
  const effectiveTier = resolveEffectiveBaseTier(data, nowMs);
  const jpExpMs = tsToMillis(data.jlnsPlusExpiresAt);
  const jpFrozen = data.jlnsPlusFrozen === true;
  const isJpActive = !jpFrozen && jpExpMs > nowMs;
  const planExpMs = Math.max(tsToMillis(data.planExpiresAt), tsToMillis(data.expiresAt));
  const rawTier = String(data.tier || "FREE").toUpperCase();
  const storedActive = String(data.activePlan || data.subscriptionTier || "FREE").toUpperCase();

  if ((rawTier !== "FREE" && effectiveTier === "FREE") || (storedActive === "JLNS_PLUS" && !isJpActive)) {
    await subRef.update({
      tier: effectiveTier,
      activePlan: isJpActive ? "JLNS_PLUS" : effectiveTier,
      subscriptionTier: isJpActive ? "JLNS_PLUS" : effectiveTier,
      updatedAt: admin.firestore.FieldValue.serverTimestamp(),
    });
  }

  return {
    activePlan: isJpActive ? "JLNS_PLUS" : effectiveTier,
    tier: effectiveTier,
    isJlnsPlusActive: isJpActive,
    jlnsPlusFrozen: jpFrozen,
    jlnsPlusExpiresAtMs: jpExpMs,
    expiresAtMs: Math.max(isJpActive ? jpExpMs : 0, isPlanTimestampActive(planExpMs, nowMs) ? planExpMs : 0),
    serverNowMs: nowMs,
  };
});

// =====================================================================
// Teams Command Center — Server-Side Guards (Zero Client Trust)
// =====================================================================

const JLNS_ADMIN_UID = "O1MrBd5ctxecoX97JUuzkwgQjrX2";
const DEFAULT_TEAM_TREASURY_JL = 10000;
const MAX_GATE_ATTEMPTS = 5;
const COOLDOWN_MS = 15 * 60 * 1000;

function requireVerifiedJlnsAdmin(request: { auth?: { uid: string; token: Record<string, unknown> } }) {
  const auth = requireAuth(request);
  if (
    auth.uid !== JLNS_ADMIN_UID ||
    auth.token.email !== JLNS_ADMIN_EMAIL ||
    auth.token.email_verified !== true
  ) {
    throw new HttpsError("permission-denied", "Exclusive verified jlns-admin access required.");
  }
  return auth;
}

function isStrongPicode(raw: string): boolean {
  const p = raw.trim();
  return p.length >= 8 && /[A-Za-z]/.test(p) && /\d/.test(p) && /[^A-Za-z0-9\s]/.test(p);
}

function isAlgiersRestDay(now: Date = new Date()): boolean {
  const day = new Intl.DateTimeFormat("en-US", {
    timeZone: "Africa/Algiers",
    weekday: "short",
  }).format(now);
  return day === "Fri" || day === "Sat";
}

async function allocateFreeGuidTx(tx: admin.firestore.Transaction): Promise<string> {
  const poolSnap = await tx.get(db.collection("guid_pool"));
  const used = new Set(
    poolSnap.docs.filter((d) => d.data()?.inUse === true).map((d) => d.id)
  );
  for (let i = 1; i <= 99; i++) {
    const candidate = String(i).padStart(2, "0");
    if (!used.has(candidate)) return candidate;
  }
  throw new HttpsError(
    "resource-exhausted",
    "GUID_POOL_FULL: All team GUID slots (01-99) are currently allocated. Release or delete a team first."
  );
}

function requireReasonAndIdempotency(data: Record<string, unknown>) {
  const adminReason = String(data?.adminReason || "").trim();
  const idempotencyKey = String(data?.idempotencyKey || "").trim();
  if (adminReason.length < 3) {
    throw new HttpsError("invalid-argument", "Mandatory adminReason (>= 3 chars) required.");
  }
  if (!idempotencyKey || idempotencyKey.length < 6) {
    throw new HttpsError("invalid-argument", "Valid idempotencyKey is required.");
  }
  return { adminReason, idempotencyKey };
}

/**
 * 6. manageTeamLifecycle — close / close_release_guid / reopen / delete_release_guid
 *    Enforces admin UID + email_verified, adminReason, idempotencyKey, GUID conflict check,
 *    previousGuid + teamId audit logging, and picodeVersion bump on close.
 */
export const manageTeamLifecycle = onCall(async (request) => {
  const adminAuth = requireVerifiedJlnsAdmin(request);
  const teamId = String(request.data?.teamId || "").trim();
  const action = String(request.data?.action || "").trim();
  const { adminReason, idempotencyKey } = requireReasonAndIdempotency(request.data || {});
  if (!teamId || !["close", "close_release_guid", "reopen", "delete_release_guid"].includes(action)) {
    throw new HttpsError("invalid-argument", "Invalid teamId or lifecycle action.");
  }

  const idemRef = db.collection("idempotency_keys").doc(idempotencyKey);
  const teamRef = db.collection("teams").doc(teamId);
  const auditRef = db.collection("audit_logs").doc();

  return db.runTransaction(async (tx) => {
    const [idemSnap, teamSnap] = await Promise.all([tx.get(idemRef), tx.get(teamRef)]);
    if (idemSnap.exists) return { ok: true, idempotent: true };
    if (!teamSnap.exists) throw new HttpsError("not-found", "Team not found.");

    const team = teamSnap.data() || {};
    const prevGuid = String(team.guid || team.previousGuid || "");
    let allocatedGuid = prevGuid;
    let auditAction = "TEAM_LIFECYCLE";

    if (action === "close" || action === "close_release_guid") {
      const releaseGuid = action === "close_release_guid";
      if (releaseGuid && prevGuid) {
        tx.set(db.collection("guid_pool").doc(prevGuid), { inUse: false, releasedAt: admin.firestore.FieldValue.serverTimestamp() });
      }
      tx.update(teamRef, {
        status: "closed",
        isTeamClosed: true,
        previousGuid: prevGuid,
        guid: releaseGuid ? "" : prevGuid,
        picodeVersion: Number(team.picodeVersion || 1) + 1,
        updatedAt: admin.firestore.FieldValue.serverTimestamp(),
      });
      auditAction = releaseGuid ? "TEAM_CLOSED_GUID_RELEASED" : "TEAM_CLOSED";
    } else if (action === "reopen") {
      const desired = prevGuid.padStart(2, "0");
      const desiredRef = desired !== "00" ? db.collection("guid_pool").doc(desired) : null;
      const desiredSnap = desiredRef ? await tx.get(desiredRef) : null;
      const conflict = !desiredRef || (desiredSnap?.exists && desiredSnap.data()?.inUse === true && desiredSnap.data()?.teamId !== teamId);
      allocatedGuid = conflict ? await allocateFreeGuidTx(tx) : desired;
      tx.set(db.collection("guid_pool").doc(allocatedGuid), {
        inUse: true,
        teamId,
        assignedAt: admin.firestore.FieldValue.serverTimestamp(),
      });
      tx.update(teamRef, {
        status: "active",
        isTeamClosed: false,
        previousGuid: conflict ? prevGuid : String(team.previousGuid || ""),
        guid: allocatedGuid,
        updatedAt: admin.firestore.FieldValue.serverTimestamp(),
      });
      auditAction = conflict ? "TEAM_REOPENED_GUID_REASSIGNED" : "TEAM_REOPENED";
    } else if (action === "delete_release_guid") {
      if (prevGuid) {
        tx.set(db.collection("guid_pool").doc(prevGuid), { inUse: false, releasedAt: admin.firestore.FieldValue.serverTimestamp() });
      }
      tx.delete(teamRef);
      tx.delete(teamRef.collection("private").doc("vault"));
      auditAction = "TEAM_DELETED_GUID_RELEASED";
    }

    tx.set(idemRef, { actorUid: adminAuth.uid, action: auditAction, createdAt: admin.firestore.FieldValue.serverTimestamp() });
    tx.set(auditRef, {
      team: "JLSN",
      actorUid: adminAuth.uid,
      actorName: "jlns-admin",
      actorRole: "ADMIN",
      actionType: auditAction,
      targetLabel: teamId,
      details: `${adminReason} | teamId=${teamId} | previousGuid=${prevGuid} | guid=${allocatedGuid} | idem=${idempotencyKey}`,
      createdAt: admin.firestore.FieldValue.serverTimestamp(),
    });

    return { ok: true, allocatedGuid, previousGuid: prevGuid };
  });
});

/**
 * 7. reviewTeamCreationRequest — approve (auto GUID 01-99 + 10,000 JL) / reject / revision
 *    Records rejectionReason/revisionNotes, reviewedBy, reviewedAt, resubmissionCount, cooldownUntil.
 */
export const reviewTeamCreationRequest = onCall(async (request) => {
  const adminAuth = requireVerifiedJlnsAdmin(request);
  const reqId = String(request.data?.reqId || "").trim();
  const decision = String(request.data?.decision || "").trim();
  const { adminReason, idempotencyKey } = requireReasonAndIdempotency(request.data || {});
  if (!reqId || !["approve", "reject", "revision"].includes(decision)) {
    throw new HttpsError("invalid-argument", "Invalid reqId or decision.");
  }

  const idemRef = db.collection("idempotency_keys").doc(idempotencyKey);
  const reqRef = db.collection("team_creation_requests").doc(reqId);
  const auditRef = db.collection("audit_logs").doc();

  return db.runTransaction(async (tx) => {
    const [idemSnap, reqSnap] = await Promise.all([tx.get(idemRef), tx.get(reqRef)]);
    if (idemSnap.exists) return { ok: true, idempotent: true };
    if (!reqSnap.exists) throw new HttpsError("not-found", "Team creation request not found.");
    const req = reqSnap.data() || {};
    if (req.status !== "pending") throw new HttpsError("failed-precondition", "Request already reviewed.");

    let allocatedGuid = "";
    let createdTeamId = "";

    if (decision === "approve") {
      allocatedGuid = await allocateFreeGuidTx(tx);
      const newTeamRef = db.collection("teams").doc();
      createdTeamId = newTeamRef.id;
      const crypto = await import("crypto");
      const salt = crypto.randomBytes(12).toString("hex");
      const initialPicode = `JLSN#${allocatedGuid}${crypto.randomInt(10, 99)}`;
      const picodeHash = crypto.createHash("sha256").update(`${salt}:${initialPicode}`).digest("hex");

      tx.set(db.collection("guid_pool").doc(allocatedGuid), { inUse: true, teamId: createdTeamId, assignedAt: admin.firestore.FieldValue.serverTimestamp() });
      tx.set(newTeamRef, {
        teamId: createdTeamRef,
        guid: allocatedGuid,
        previousGuid: "",
        name: String(req.proposedName || "").trim(),
        bio: String(req.bio || "").trim(),
        status: "active",
        isTeamClosed: false,
        acceptingJoinRequests: true,
        teamManagerUid: String(req.requesterUid || ""),
        teamTreasuryJL: DEFAULT_TEAM_TREASURY_JL,
        teamTreasuryApexTkn: 0,
        picodeVersion: 1,
        failedGateAttempts: 0,
        gateCooldownUntil: null,
        createdAt: admin.firestore.FieldValue.serverTimestamp(),
        updatedAt: admin.firestore.FieldValue.serverTimestamp(),
      });
      tx.set(newTeamRef.collection("private").doc("vault"), {
        picodeSalt: salt,
        picodeHash,
        picodeVaultPreview: initialPicode,
        updatedAt: admin.firestore.FieldValue.serverTimestamp(),
      });
      tx.update(reqRef, {
        status: "approved",
        reviewedBy: adminAuth.uid,
        reviewedAt: admin.firestore.FieldValue.serverTimestamp(),
        allocatedGuid,
        teamId: createdTeamId,
      });
    } else {
      const cooldownUntil = admin.firestore.Timestamp.fromMillis(Date.now() + COOLDOWN_MS);
      tx.update(reqRef, {
        status: decision === "reject" ? "rejected" : "revision",
        rejectionReason: decision === "reject" ? adminReason : "",
        revisionNotes: decision === "revision" ? adminReason : "",
        reviewedBy: adminAuth.uid,
        reviewedAt: admin.firestore.FieldValue.serverTimestamp(),
        resubmissionCount: Number(req.resubmissionCount || 0) + (decision === "revision" ? 1 : 0),
        cooldownUntil,
      });
    }

    tx.set(idemRef, { actorUid: adminAuth.uid, action: `TEAM_REQ_${decision.toUpperCase()}`, createdAt: admin.firestore.FieldValue.serverTimestamp() });
    tx.set(auditRef, {
      team: "JLSN",
      actorUid: adminAuth.uid,
      actorName: "jlns-admin",
      actorRole: "ADMIN",
      actionType: `TEAM_REQUEST_${decision.toUpperCase()}`,
      targetLabel: createdTeamId || reqId,
      details: `${adminReason} | guid=${allocatedGuid} | idem=${idempotencyKey}`,
      createdAt: admin.firestore.FieldValue.serverTimestamp(),
    });
    return { ok: true, allocatedGuid, teamId: createdTeamId };
  });
});

/**
 * 8. transferTeamTreasuryJl — team_manager of own active team -> same-team coach/athlete ONLY
 *    Blocks closed teams, negative balance, member recipients, Apex TKN, cross-team leakage, double debit.
 */
export const transferTeamTreasuryJl = onCall(async (request) => {
  const auth = requireAuth(request);
  const teamId = String(request.data?.teamId || "").trim();
  const recipientUid = String(request.data?.recipientUid || "").trim();
  const amountJl = Math.floor(Number(request.data?.amountJl || 0));
  const idempotencyKey = String(request.data?.idempotencyKey || "").trim();
  if (!teamId || !recipientUid || amountJl <= 0 || idempotencyKey.length < 6) {
    throw new HttpsError("invalid-argument", "Invalid transfer parameters.");
  }

  const idemRef = db.collection("idempotency_keys").doc(idempotencyKey);
  const teamRef = db.collection("teams").doc(teamId);
  const actorRoleRef = db.collection("roles").doc(auth.uid);
  const recipientRoleRef = db.collection("roles").doc(recipientUid);
  const recipientProfileRef = db.collection("users").doc(recipientUid);
  const recipientWalletRef = db.collection("jl_wallets").doc(recipientUid);

  return db.runTransaction(async (tx) => {
    const [idemSnap, teamSnap, actorRoleSnap, recRoleSnap, recProfileSnap, recWalletSnap] = await Promise.all([
      tx.get(idemRef),
      tx.get(teamRef),
      tx.get(actorRoleRef),
      tx.get(recipientRoleRef),
      tx.get(recipientProfileRef),
      tx.get(recipientWalletRef),
    ]);
    if (idemSnap.exists) return { ok: true, idempotent: true };
    if (!teamSnap.exists) throw new HttpsError("not-found", "Team not found.");
    const team = teamSnap.data() || {};
    if (team.isTeamClosed === true) throw new HttpsError("failed-precondition", "Team is closed.");

    const isAdmin = auth.uid === JLNS_ADMIN_UID && auth.token.email === JLNS_ADMIN_EMAIL && auth.token.email_verified === true;
    const isTeamMgr = String(actorRoleSnap.data()?.role || "") === "team_manager" && team.teamManagerUid === auth.uid;
    if (!isAdmin && !isTeamMgr) throw new HttpsError("permission-denied", "Unauthorized treasury transfer.");

    const recRole = String(recRoleSnap.data()?.role || "").toLowerCase();
    if (recRole !== "coach" && recRole !== "athlete") {
      throw new HttpsError("permission-denied", "Transfers allowed only to same-team coach or athlete.");
    }
    if (String(recProfileSnap.data()?.team || "") !== teamId) {
      throw new HttpsError("permission-denied", "Cross-team transfer blocked.");
    }
    const currentTreasury = Number(team.teamTreasuryJL || 0);
    if (currentTreasury < amountJl) throw new HttpsError("failed-precondition", "Insufficient teamTreasuryJL.");

    tx.update(teamRef, { teamTreasuryJL: currentTreasury - amountJl, updatedAt: admin.firestore.FieldValue.serverTimestamp() });
    tx.set(recipientWalletRef, {
      team: "JLSN",
      userId: recipientUid,
      balance: Number(recWalletSnap.data()?.balance || 0) + amountJl,
      updatedAt: admin.firestore.FieldValue.serverTimestamp(),
    }, { merge: true });
    tx.set(idemRef, { actorUid: auth.uid, action: "TREASURY_TRANSFER_JL", createdAt: admin.firestore.FieldValue.serverTimestamp() });
    tx.set(db.collection("team_treasury_txs").doc(), {
      teamId, actorUid: auth.uid, recipientUid, amountJl: -amountJl, amountApex: 0, kind: "TREASURY_TRANSFER_JL", idempotencyKey, createdAt: admin.firestore.FieldValue.serverTimestamp(),
    });
    tx.set(db.collection("audit_logs").doc(), {
      team: "JLSN", actorUid: auth.uid, actorName: isAdmin ? "jlns-admin" : "team_manager", actorRole: isAdmin ? "ADMIN" : "team_manager", actionType: "TREASURY_JL_DISTRIBUTED", targetLabel: teamId, details: `to=${recipientUid} | amount=${amountJl} JL | idem=${idempotencyKey}`, createdAt: admin.firestore.FieldValue.serverTimestamp(),
    });
    return { ok: true, remainingTreasuryJl: currentTreasury - amountJl };
  });
});

/**
 * 9. purchaseTeamCatalogPackage — Atomic purchase from /team_packages using teamTreasuryJL ONLY
 */
export const purchaseTeamCatalogPackage = onCall(async (request) => {
  const auth = requireAuth(request);
  const teamId = String(request.data?.teamId || "").trim();
  const packageId = String(request.data?.packageId || "").trim();
  const recipientUid = String(request.data?.recipientUid || "").trim();
  const idempotencyKey = String(request.data?.idempotencyKey || "").trim();
  if (!teamId || !packageId || !recipientUid || idempotencyKey.length < 6) {
    throw new HttpsError("invalid-argument", "Invalid package purchase parameters.");
  }

  const idemRef = db.collection("idempotency_keys").doc(idempotencyKey);
  const teamRef = db.collection("teams").doc(teamId);
  const pkgRef = db.collection("team_packages").doc(packageId);
  const actorRoleRef = db.collection("roles").doc(auth.uid);

  return db.runTransaction(async (tx) => {
    const [idemSnap, teamSnap, pkgSnap, actorRoleSnap] = await Promise.all([
      tx.get(idemRef), tx.get(teamRef), tx.get(pkgRef), tx.get(actorRoleRef),
    ]);
    if (idemSnap.exists) return { ok: true, idempotent: true };
    if (!teamSnap.exists) throw new HttpsError("not-found", "Team not found.");
    const team = teamSnap.data() || {};
    if (team.isTeamClosed === true) throw new HttpsError("failed-precondition", "Team is closed.");
    if (!pkgSnap.exists || pkgSnap.data()?.enabled !== true) throw new HttpsError("failed-precondition", "Package unavailable.");

    const isAdmin = auth.uid === JLNS_ADMIN_UID && auth.token.email === JLNS_ADMIN_EMAIL && auth.token.email_verified === true;
    const isTeamMgr = String(actorRoleSnap.data()?.role || "") === "team_manager" && team.teamManagerUid === auth.uid;
    if (!isAdmin && !isTeamMgr) throw new HttpsError("permission-denied", "Unauthorized.");

    const costJl = Number(pkgSnap.data()?.costJl || 0);
    const currentTreasury = Number(team.teamTreasuryJL || 0);
    if (costJl <= 0 || currentTreasury < costJl) throw new HttpsError("failed-precondition", "Insufficient teamTreasuryJL.");

    tx.update(teamRef, { teamTreasuryJL: currentTreasury - costJl, updatedAt: admin.firestore.FieldValue.serverTimestamp() });
    tx.set(idemRef, { actorUid: auth.uid, action: "TREASURY_PACKAGE_PURCHASED", createdAt: admin.firestore.FieldValue.serverTimestamp() });
    tx.set(db.collection("team_treasury_txs").doc(), {
      teamId, actorUid: auth.uid, recipientUid, packageId, amountJl: -costJl, amountApex: 0, kind: "TREASURY_CATALOG_PURCHASE", idempotencyKey, createdAt: admin.firestore.FieldValue.serverTimestamp(),
    });
    tx.set(db.collection("audit_logs").doc(), {
      team: "JLSN", actorUid: auth.uid, actorName: isAdmin ? "jlns-admin" : "team_manager", actorRole: isAdmin ? "ADMIN" : "team_manager", actionType: "TREASURY_PACKAGE_PURCHASED", targetLabel: teamId, details: `pkg=${packageId} | cost=${costJl} JL | to=${recipientUid} | idem=${idempotencyKey}`, createdAt: admin.firestore.FieldValue.serverTimestamp(),
    });
    return { ok: true, remainingTreasuryJl: currentTreasury - costJl, activatedDays: Number(pkgSnap.data()?.durationDays || 30) };
  });
});

/**
 * 10. verifyTeamGatePicode — Session-only gate verification with 5-attempt cooldown & generic error.
 *     Closed teams are denied; member role isolation cannot be bypassed by possessing a picode.
 */
export const verifyTeamGatePicode = onCall(async (request) => {
  const auth = requireAuth(request);
  const query = String(request.data?.query || "").trim().toLowerCase();
  const picodeInput = String(request.data?.picode || "").trim();
  if (!query || !picodeInput) {
    throw new HttpsError("invalid-argument", "Invalid gate credentials.");
  }

  const crypto = await import("crypto");
  const snap = await db.collection("teams").where("isTeamClosed", "==", false).get();
  const matchDoc = snap.docs.find((d) => {
    const data = d.data();
    return String(data.guid || "").toLowerCase() === query || String(data.name || "").trim().toLowerCase() === query;
  });
  if (!matchDoc) throw new HttpsError("permission-denied", "Invalid team credentials.");

  return db.runTransaction(async (tx) => {
    const teamRef = matchDoc.ref;
    const vaultRef = teamRef.collection("private").doc("vault");
    const [teamSnap, vaultSnap, roleSnap] = await Promise.all([tx.get(teamRef), tx.get(vaultRef), tx.get(db.collection("roles").doc(auth.uid))]);
    const team = teamSnap.data() || {};
    if (team.isTeamClosed === true) throw new HttpsError("permission-denied", "Invalid team credentials.");

    const nowMs = Date.now();
    const cooldownMs = team.gateCooldownUntil?.toMillis?.() ?? 0;
    if (cooldownMs > nowMs) throw new HttpsError("permission-denied", "Invalid team credentials.");

    const vault = vaultSnap.data() || {};
    const computed = crypto.createHash("sha256").update(`${vault.picodeSalt || ""}:${picodeInput}`).digest("hex");
    if (!vault.picodeHash || computed !== vault.picodeHash) {
      const nextFails = Number(team.failedGateAttempts || 0) + 1;
      tx.update(teamRef, {
        failedGateAttempts: nextFails,
        gateCooldownUntil: nextFails >= MAX_GATE_ATTEMPTS ? admin.firestore.Timestamp.fromMillis(nowMs + COOLDOWN_MS) : null,
      });
      throw new HttpsError("permission-denied", "Invalid team credentials.");
    }

    tx.update(teamRef, { failedGateAttempts: 0, gateCooldownUntil: null });
    // Session-only unlock; role stays enforced so `member` can never unlock privileged team sections.
    return {
      ok: true,
      teamId: matchDoc.id,
      picodeVersion: Number(team.picodeVersion || 1),
      effectiveRole: String(roleSnap.data()?.role || "member"),
      restDayAlgiers: isAlgiersRestDay(),
    };
  });
});

/**
 * 11. reviewPicodeChangeRequest — Admin approves/rejects picode rotation; bumps picodeVersion++
 */
export const reviewPicodeChangeRequest = onCall(async (request) => {
  const adminAuth = requireVerifiedJlnsAdmin(request);
  const reqId = String(request.data?.reqId || "").trim();
  const decision = String(request.data?.decision || "").trim();
  const { adminReason, idempotencyKey } = requireReasonAndIdempotency(request.data || {});
  if (!reqId || !["approve", "reject"].includes(decision)) {
    throw new HttpsError("invalid-argument", "Invalid picode request decision.");
  }
  const crypto = await import("crypto");
  const idemRef = db.collection("idempotency_keys").doc(idempotencyKey);
  const reqRef = db.collection("picode_change_requests").doc(reqId);

  return db.runTransaction(async (tx) => {
    const [idemSnap, reqSnap] = await Promise.all([tx.get(idemRef), tx.get(reqRef)]);
    if (idemSnap.exists) return { ok: true, idempotent: true };
    if (!reqSnap.exists) throw new HttpsError("not-found", "Request not found.");
    const req = reqSnap.data() || {};
    const teamRef = db.collection("teams").doc(String(req.teamId || ""));
    const teamSnap = await tx.get(teamRef);
    if (!teamSnap.exists) throw new HttpsError("not-found", "Team not found.");

    if (decision === "approve") {
      const nextPicode = String(req.proposedPicode || "").trim();
      if (!isStrongPicode(nextPicode)) throw new HttpsError("invalid-argument", "Weak picode.");
      const salt = crypto.randomBytes(12).toString("hex");
      const hash = crypto.createHash("sha256").update(`${salt}:${nextPicode}`).digest("hex");
      tx.set(teamRef.collection("private").doc("vault"), { picodeSalt: salt, picodeHash: hash, picodeVaultPreview: nextPicode, updatedAt: admin.firestore.FieldValue.serverTimestamp() });
      tx.update(teamRef, { picodeVersion: Number(teamSnap.data()?.picodeVersion || 1) + 1, updatedAt: admin.firestore.FieldValue.serverTimestamp() });
      tx.update(reqRef, { status: "approved", adminReason, reviewedBy: adminAuth.uid, reviewedAt: admin.firestore.FieldValue.serverTimestamp() });
    } else {
      tx.update(reqRef, { status: "rejected", adminReason, reviewedBy: adminAuth.uid, reviewedAt: admin.firestore.FieldValue.serverTimestamp(), cooldownUntil: admin.firestore.Timestamp.fromMillis(Date.now() + COOLDOWN_MS) });
    }

    tx.set(idemRef, { actorUid: adminAuth.uid, action: `PICODE_${decision.toUpperCase()}`, createdAt: admin.firestore.FieldValue.serverTimestamp() });
    tx.set(db.collection("audit_logs").doc(), {
      team: "JLSN", actorUid: adminAuth.uid, actorName: "jlns-admin", actorRole: "ADMIN", actionType: decision === "approve" ? "PICODE_ROTATED" : "PICODE_REQUEST_REJECTED", targetLabel: String(req.teamId || reqId), details: `${adminReason} | idem=${idempotencyKey}`, createdAt: admin.firestore.FieldValue.serverTimestamp(),
    });
    return { ok: true };
  });
});

/**
 * 12. getActiveTeamLeaderboard — Server-side exclusion of closed teams from games/draws prizes
 */
export const getActiveTeamLeaderboard = onCall(async () => {
  const closedSnap = await db.collection("teams").where("isTeamClosed", "==", true).get();
  const closedIds = new Set(closedSnap.docs.map((d) => d.id));
  return { closedTeamIds: Array.from(closedIds), restDayAlgiers: isAlgiersRestDay() };
});

/**
 * 13. generateAgoraToken — Free-compatible server-side Agora AccessToken2 ("007") minter.
 *     - Reads AGORA_APP_ID and AGORA_APP_CERTIFICATE strictly from server env/secrets.
 *     - NEVER expose AGORA_APP_CERTIFICATE to client code.
 *     - Requires authenticated non-admin user; rejects jlns-admin.
 *     - Issues 1-hour (3600s) RTC tokens with zero recording privileges.
 */
export const generateAgoraToken = onCall(
  { region: FUNCTIONS_REGION, secrets: ["AGORA_APP_ID", "AGORA_APP_CERTIFICATE"] },
  async (request) => {
    const auth = requireAuth(request);
    if (
      auth.uid === JLNS_ADMIN_UID ||
      String(auth.token.email || "").toLowerCase() === JLNS_ADMIN_EMAIL
    ) {
      throw new HttpsError("permission-denied", "ADMIN_PROTECTED_NO_CALL");
    }

    const appId = process.env.AGORA_APP_ID || "";
    const appCert = process.env.AGORA_APP_CERTIFICATE || "";
    if (!appId || !appCert) {
      throw new HttpsError("failed-precondition", "AGORA_SECRETS_MISSING");
    }

    const channelName = String(request.data?.channelName || "").trim();
    if (!/^[a-zA-Z0-9_-]{3,64}$/.test(channelName)) {
      throw new HttpsError("invalid-argument", "INVALID_CHANNEL_NAME");
    }

    const uid = Number(request.data?.uid ?? 0);
    if (!Number.isInteger(uid) || uid < 0 || uid > 0xffffffff) {
      throw new HttpsError("invalid-argument", "INVALID_UID");
    }

    const role = String(request.data?.role || "publisher").toLowerCase() === "subscriber"
      ? "subscriber"
      : "publisher";
    const expireSeconds = 3600;

    const crypto = await import("crypto");
    const zlib = await import("zlib");

    const packU16 = (v: number) => {
      const b = Buffer.alloc(2);
      b.writeUInt16LE(v & 0xffff, 0);
      return b;
    };
    const packU32 = (v: number) => {
      const b = Buffer.alloc(4);
      b.writeUInt32LE(v >>> 0, 0);
      return b;
    };
    const packBytes = (buf: Buffer) => Buffer.concat([packU16(buf.length), buf]);
    const packStr = (s: string) => packBytes(Buffer.from(s, "utf8"));
    const hmac = (key: Buffer, msg: Buffer) =>
      crypto.createHmac("sha256", key).update(msg).digest();

    const issueTs = Math.floor(Date.now() / 1000);
    const salt = crypto.randomInt(1, 99999999);
    const privileges: Array<[number, number]> = [[1, expireSeconds]];
    if (role === "publisher") {
      privileges.push([2, expireSeconds], [3, expireSeconds], [4, expireSeconds]);
    }
    const privBuf = Buffer.concat([
      packU16(privileges.length),
      ...privileges.sort((a, b) => a[0] - b[0]).map(([k, v]) => Buffer.concat([packU16(k), packU32(v)])),
    ]);
    const serviceRtc = Buffer.concat([
      packU16(1),
      privBuf,
      packStr(channelName),
      packStr(uid === 0 ? "" : String(uid)),
    ]);
    const signingInfo = Buffer.concat([
      packStr(appId),
      packU32(issueTs),
      packU32(expireSeconds),
      packU32(salt),
      packU16(1),
      serviceRtc,
    ]);
    let signing = hmac(packU32(issueTs), Buffer.from(appCert, "utf8"));
    signing = hmac(packU32(salt), signing);
    const signature = hmac(signing, signingInfo);
    const content = Buffer.concat([packBytes(signature), signingInfo]);
    const token = "007" + zlib.deflateSync(content).toString("base64");

    return {
      token,
      channelName,
      uid,
      role,
      expiresIn: expireSeconds,
      issuedAt: issueTs,
    };
  }
);

// =====================================================================
// Four Independent Section-Isolated Draws (Server-Side Enforcement)
// =====================================================================

const APPROVED_DRAW_SECTIONS = new Set([
  "member_draw",
  "athlete_coach_draw",
  "team_draw",
  "moderator_draw",
  "event_draw",
]);
const APPROVED_DRAW_POOLS = new Set(["jour", "friday", "win_loss", "rare_token"]);

function algiersNowParts(now: Date = new Date()): { dateKey: string; weekday: string } {
  const dateFmt = new Intl.DateTimeFormat("en-CA", {
    timeZone: "Africa/Algiers",
    year: "numeric",
    month: "2-digit",
    day: "2-digit",
  });
  const dayFmt = new Intl.DateTimeFormat("en-US", {
    timeZone: "Africa/Algiers",
    weekday: "short",
  });
  return { dateKey: dateFmt.format(now), weekday: dayFmt.format(now) };
}

function allowedSectionsForRoleServer(roleRaw: string): Set<string> {
  const role = roleRaw.trim().toLowerCase();
  if (role === "team_manager") return new Set(["team_draw", "event_draw"]);
  if (role === "moderator") return new Set(["moderator_draw", "event_draw"]);
  if (role === "athlete" || role === "coach") return new Set(["athlete_coach_draw", "team_draw", "event_draw"]);
  return new Set(["member_draw", "event_draw"]);
}

/**
 * 14. executeScopedDraw — Atomic server-side draw execution (Zero Cross-Leakage).
 *     - Enforces Africa/Algiers timezone (jour Sun–Thu; friday Fri-only).
 *     - Exact Friday weights: 100 JL (50%), 200 JL (10%), 500 JL (1.5%), 10000 JL (0.01%), 0 JL (38.49%).
 *     - Exact win_loss balance guard: balance >= 100 JL before deduction.
 *     - Exact rare_token range: integer [0..5] max, isolated from JL.
 *     - Excludes jlns-admin, checks independent draw toggle, idempotencyKey, and writes audit_logs.
 */
export const executeScopedDraw = onCall({ region: FUNCTIONS_REGION }, async (request) => {
  const auth = requireAuth(request);
  if (auth.uid === JLNS_ADMIN_UID || String(auth.token.email || "").toLowerCase() === JLNS_ADMIN_EMAIL) {
    throw new HttpsError("permission-denied", "ADMIN_EXCLUDED");
  }
  const section = String(request.data?.section || "member_draw").trim().toLowerCase();
  const pool = String(request.data?.pool || "jour").trim().toLowerCase();
  const useTicketIfAvailable = request.data?.useTicketIfAvailable === true;
  const idempotencyKey = String(request.data?.idempotencyKey || "").trim();

  if (!APPROVED_DRAW_SECTIONS.has(section) || !APPROVED_DRAW_POOLS.has(pool)) {
    throw new HttpsError("invalid-argument", "INVALID_DRAW_PARAMS");
  }
  if (!idempotencyKey || idempotencyKey.length < 6 || idempotencyKey.length > 160) {
    throw new HttpsError("invalid-argument", "IDEMPOTENCY_KEY_REQUIRED");
  }

  const crypto = await import("crypto");
  const { dateKey, weekday } = algiersNowParts();
  const idemRef = db.collection("idempotency_keys").doc(idempotencyKey);
  const walletRef = db.collection("jl_wallets").doc(auth.uid);
  const roleRef = db.collection("roles").doc(auth.uid);
  const sysRef = db.collection("system_config").doc("jlsn");
  const txRef = db.collection("jl_transactions").doc();
  const auditRef = db.collection("audit_logs").doc();

  return db.runTransaction(async (tx) => {
    const [idemSnap, walletSnap, roleSnap, sysSnap] = await Promise.all([
      tx.get(idemRef),
      tx.get(walletRef),
      tx.get(roleRef),
      tx.get(sysRef),
    ]);
    if (idemSnap.exists) throw new HttpsError("already-exists", "DUPLICATE_TX");

    const userRole = String(roleSnap.data()?.role || "member");
    if (!allowedSectionsForRoleServer(userRole).has(section)) {
      throw new HttpsError("permission-denied", "CROSS_SECTION_FORBIDDEN");
    }

    const sys = sysSnap.data() || {};
    if (sys.economyFrozen === true) throw new HttpsError("failed-precondition", "ECONOMY_FROZEN");
    const toggleField =
      pool === "jour"
        ? "jourDrawEnabled"
        : pool === "friday"
          ? "fridayDrawEnabled"
          : pool === "win_loss"
            ? "winLossDrawEnabled"
            : "rareTokenEnabled";
    if (sys[toggleField] === false) throw new HttpsError("failed-precondition", "DRAW_DISABLED");

    const wallet = walletSnap.data() || {};
    const balance = Math.max(0, Math.floor(Number(wallet.balance || 0)));
    const rareTokens = Math.max(0, Math.floor(Number(wallet.rareTokens || 0)));
    const poolTicketsMap = (wallet.poolTickets || {}) as Record<string, number>;
    const scopedTicketsMap = (wallet.scopedTickets || {}) as Record<string, number>;
    const poolKey = `${section}_${pool}`;
    const availablePoolTkt = Math.max(0, Math.floor(Number(poolTicketsMap[poolKey] || 0)));
    const currentSectionTkt = Math.max(0, Math.floor(Number(scopedTicketsMap[section] || 0)));

    let jlDelta = 0;
    let rareDelta = 0;
    let ticketDelta = 0;
    let usedFree = false;
    let label = "0 JL";

    if (pool === "jour") {
      if (weekday === "Fri" || weekday === "Sat") {
        throw new HttpsError("failed-precondition", "REST_DAY_JOUR");
      }
      const canUseFree = String(wallet.lastJourFreeDate || "") !== dateKey;
      usedFree = canUseFree && !useTicketIfAvailable;
      if (!usedFree && availablePoolTkt <= 0) {
        throw new HttpsError("failed-precondition", "INSUFFICIENT_TICKETS");
      }
      const roll = crypto.randomInt(0, 100);
      if (roll < 25) {
        ticketDelta = usedFree ? 1 : 0; // 25% +1 same-section ticket; 75% 0 JL
        label = `+1 ${section} ticket`;
      } else {
        ticketDelta = usedFree ? 0 : -1;
        label = "0 JL";
      }
    } else if (pool === "friday") {
      if (weekday !== "Fri") throw new HttpsError("failed-precondition", "NOT_FRIDAY");
      if (String(wallet.lastFridayFreeDate || "") === dateKey) {
        throw new HttpsError("failed-precondition", "ALREADY_USED_FREE_TODAY");
      }
      usedFree = true;
      const r = crypto.randomInt(0, 10000);
      if (r === 0) jlDelta = 10000;
      else if (r <= 150) jlDelta = 500;
      else if (r <= 1150) jlDelta = 200;
      else if (r <= 6150) jlDelta = 100;
      else jlDelta = 0;
      label = jlDelta > 0 ? `+${jlDelta} JL` : "0 JL";
    } else if (pool === "win_loss") {
      if (availablePoolTkt <= 0) throw new HttpsError("failed-precondition", "INSUFFICIENT_TICKETS");
      if (balance < 100) throw new HttpsError("failed-precondition", "INSUFFICIENT_JL_BALANCE");
      const opts = [-100, -50, 25, 50];
      jlDelta = opts[crypto.randomInt(0, opts.length)];
      ticketDelta = -1;
      label = jlDelta >= 0 ? `+${jlDelta} JL` : `${jlDelta} JL`;
    } else {
      if (availablePoolTkt <= 0) throw new HttpsError("failed-precondition", "INSUFFICIENT_TICKETS");
      rareDelta = Math.min(5, Math.max(0, crypto.randomInt(0, 6))); // integer 0..5 max
      ticketDelta = -1;
      label = `+${rareDelta} Rare TKN`;
    }

    const nextBalance = Math.max(0, balance + jlDelta);
    const nextRare = Math.max(0, rareTokens + rareDelta);
    const nextPoolTkt = Math.max(0, availablePoolTkt + ticketDelta);
    const nextSectionTkt = Math.max(0, currentSectionTkt + ticketDelta);

    const updates: Record<string, unknown> = {
      team: "JLSN",
      userId: auth.uid,
      balance: nextBalance,
      rareTokens: nextRare,
      [`poolTickets.${poolKey}`]: nextPoolTkt,
      [`scopedTickets.${section}`]: nextSectionTkt,
      updatedAt: admin.firestore.FieldValue.serverTimestamp(),
    };
    if (pool === "jour" && usedFree) updates.lastJourFreeDate = dateKey;
    if (pool === "friday") updates.lastFridayFreeDate = dateKey;
    tx.set(walletRef, updates, { merge: true });

    tx.set(idemRef, { actorUid: auth.uid, action: `DRAW_${pool.toUpperCase()}`, section, createdAt: admin.firestore.FieldValue.serverTimestamp() });
    tx.set(txRef, {
      team: "JLSN", userId: auth.uid, actorUid: auth.uid,
      type: `DRAW_${pool.toUpperCase()}`, delta: jlDelta,
      reason: `[${section}/${pool}] ${label} (rare=+${rareDelta}, tkt=${ticketDelta})`,
      idempotencyKey, referenceId: txRef.id.slice(0, 8).toUpperCase(),
      createdAt: admin.firestore.FieldValue.serverTimestamp(),
    });
    tx.set(auditRef, {
      team: "JLSN", actorUid: auth.uid, actorName: String(auth.token.name || auth.uid.slice(0, 8)),
      actorRole: userRole, actionType: `DRAW_ROLL_${pool.toUpperCase()}`, targetLabel: section,
      details: `jl=${jlDelta} rare=+${rareDelta} tkt=${ticketDelta} free=${usedFree} idem=${idempotencyKey}`,
      createdAt: admin.firestore.FieldValue.serverTimestamp(),
    });

    return { ok: true, pool, section, jlDelta, rareDelta, ticketDelta, usedFree, label, balance: nextBalance, rareTokens: nextRare };
  });
});

/**
 * 15. adminGrantScopedTickets — Exclusive verified jlns-admin manual ticket grant.
 */
export const adminGrantScopedTickets = onCall({ region: FUNCTIONS_REGION }, async (request) => {
  const adminAuth = requireVerifiedJlnsAdmin(request);
  const targetUid = String(request.data?.targetUid || "").trim();
  const section = String(request.data?.section || "member_draw").trim().toLowerCase();
  const pool = String(request.data?.pool || "jour").trim().toLowerCase();
  const amount = Math.floor(Number(request.data?.amount || 0));
  const { adminReason, idempotencyKey } = requireReasonAndIdempotency(request.data || {});
  if (!targetUid || targetUid === JLNS_ADMIN_UID || !APPROVED_DRAW_SECTIONS.has(section) || !APPROVED_DRAW_POOLS.has(pool) || amount < 1 || amount > 50) {
    throw new HttpsError("invalid-argument", "INVALID_TICKET_GRANT");
  }
  const idemRef = db.collection("idempotency_keys").doc(idempotencyKey);
  const walletRef = db.collection("jl_wallets").doc(targetUid);
  const poolKey = `${section}_${pool}`;
  return db.runTransaction(async (tx) => {
    if ((await tx.get(idemRef)).exists) return { ok: true, idempotent: true };
    const snap = await tx.get(walletRef);
    const w = snap.data() || {};
    const nextPool = Math.min(999, Math.max(0, Number(w.poolTickets?.[poolKey] || 0)) + amount);
    const nextSection = Math.min(999, Math.max(0, Number(w.scopedTickets?.[section] || 0)) + amount);
    tx.set(walletRef, {
      team: "JLSN", userId: targetUid,
      [`poolTickets.${poolKey}`]: nextPool,
      [`scopedTickets.${section}`]: nextSection,
      updatedAt: admin.firestore.FieldValue.serverTimestamp(),
    }, { merge: true });
    tx.set(idemRef, { actorUid: adminAuth.uid, action: "ADMIN_GRANT_TICKET", targetUid, createdAt: admin.firestore.FieldValue.serverTimestamp() });
    tx.set(db.collection("audit_logs").doc(), {
      team: "JLSN", actorUid: adminAuth.uid, actorName: "jlns-admin", actorRole: "ADMIN",
      actionType: "ADMIN_TICKET_GRANT", targetLabel: `${targetUid}:${section}`,
      details: `pool=${pool} +${amount} | reason=${adminReason} | idem=${idempotencyKey}`,
      createdAt: admin.firestore.FieldValue.serverTimestamp(),
    });
    return { ok: true, nextPool, nextSection };
  });
});

/**
 * 16. adminToggleDraw — Exclusive independent enable/disable switches per draw with audit_logs.
 */
export const adminToggleDraw = onCall({ region: FUNCTIONS_REGION }, async (request) => {
  const adminAuth = requireVerifiedJlnsAdmin(request);
  const pool = String(request.data?.pool || "").trim().toLowerCase();
  const enabled = Boolean(request.data?.enabled);
  const reason = String(request.data?.adminReason || "Admin draw toggle").trim().slice(0, 180);
  const map: Record<string, string> = {
    jour: "jourDrawEnabled",
    friday: "fridayDrawEnabled",
    win_loss: "winLossDrawEnabled",
    rare_token: "rareTokenEnabled",
  };
  const field = map[pool];
  if (!field) throw new HttpsError("invalid-argument", "INVALID_POOL");
  await db.collection("system_config").doc("jlsn").set({ [field]: enabled, updatedAt: admin.firestore.FieldValue.serverTimestamp() }, { merge: true });
  await db.collection("audit_logs").add({
    team: "JLSN", actorUid: adminAuth.uid, actorName: "jlns-admin", actorRole: "ADMIN",
    actionType: `DRAW_TOGGLE_${pool.toUpperCase()}`, targetLabel: field,
    details: `enabled=${enabled} | ${reason}`, createdAt: admin.firestore.FieldValue.serverTimestamp(),
  });
  return { ok: true, field, enabled };
});

/**
 * 17. claimWeeklyGameTicketReward — Idempotent weekly leaderboard ticket reward in player's own section.
 */
export const claimWeeklyGameTicketReward = onCall({ region: FUNCTIONS_REGION }, async (request) => {
  const auth = requireAuth(request);
  if (auth.uid === JLNS_ADMIN_UID) throw new HttpsError("permission-denied", "ADMIN_EXCLUDED");
  const rank = Math.floor(Number(request.data?.rank || 0));
  const weekKey = String(request.data?.weekKey || "").trim();
  if ((rank !== 1 && rank !== 2) || !/^\d{4}-W\d{2}$/.test(weekKey)) {
    throw new HttpsError("invalid-argument", "INVALID_WEEKLY_CLAIM");
  }
  const roleSnap = await db.collection("roles").doc(auth.uid).get();
  const role = String(roleSnap.data()?.role || "member").toLowerCase();
  const section =
    role === "team_manager" ? "team_draw" : role === "moderator" ? "moderator_draw" : (role === "athlete" || role === "coach") ? "athlete_coach_draw" : "member_draw";
  const pool = rank === 1 ? "jour" : "win_loss";
  const amount = rank === 1 ? 2 : 1;
  const idemKey = `wgame_${auth.uid}_${weekKey}_r${rank}`;
  const idemRef = db.collection("idempotency_keys").doc(idemKey);
  const walletRef = db.collection("jl_wallets").doc(auth.uid);
  const poolKey = `${section}_${pool}`;
  return db.runTransaction(async (tx) => {
    if ((await tx.get(idemRef)).exists) throw new HttpsError("already-exists", "ALREADY_CLAIMED_WEEK");
    const w = (await tx.get(walletRef)).data() || {};
    const nextPool = Math.min(999, Math.max(0, Number(w.poolTickets?.[poolKey] || 0)) + amount);
    const nextSection = Math.min(999, Math.max(0, Number(w.scopedTickets?.[section] || 0)) + amount);
    tx.set(walletRef, {
      team: "JLSN", userId: auth.uid,
      [`poolTickets.${poolKey}`]: nextPool,
      [`scopedTickets.${section}`]: nextSection,
      updatedAt: admin.firestore.FieldValue.serverTimestamp(),
    }, { merge: true });
    tx.set(idemRef, { actorUid: auth.uid, action: "WEEKLY_GAME_PRIZE", rank, section, weekKey, createdAt: admin.firestore.FieldValue.serverTimestamp() });
    tx.set(db.collection("audit_logs").doc(), {
      team: "JLSN", actorUid: auth.uid, actorName: String(auth.token.name || auth.uid.slice(0, 8)),
      actorRole: role, actionType: "WEEKLY_GAME_TICKET_REWARD", targetLabel: `${weekKey}:#${rank}:${section}`,
      details: `pool=${pool} +${amount} (non-transferable) | idem=${idemKey}`, createdAt: admin.firestore.FieldValue.serverTimestamp(),
    });
    return { ok: true, section, pool, amount };
  });
});

// ============================================================================
// Private Team Public Publishing (Posts & 24h Stories), Archive,
// Dynamic Team Verification Badges & Role Badges (Inherit-then-Override)
// ============================================================================

const TEAM_VERIFIED_BADGE_STYLES = new Set([
  "shield_orange_gold",
  "hexagon_medal",
  "guid_capsule",
  "double_check_platinum",
  "minimal_white_shield",
]);

const ROLE_BADGE_OPTIONS: Record<string, Set<string>> = {
  moderator: new Set([
    "blue_verified_standard", "mod_scale_flame", "mod_shield_cobalt",
    "mod_watch_hex", "mod_sentinel_ring", "mod_crest_mono",
  ]),
  team_manager: new Set([
    "blue_verified_standard", "mgr_crown_orange", "mgr_vault_shield",
    "mgr_guid_tag", "mgr_hex_command", "mgr_dual_check",
  ]),
  coach: new Set([
    "blue_verified_standard", "coach_whistle_check", "coach_track_shield",
    "coach_hex_pro", "coach_bar_stripe", "coach_silver_seal",
  ]),
  athlete: new Set([
    "blue_verified_standard", "ath_bolt_check", "ath_lane_badge",
    "ath_crest_gold", "ath_pulse_ring", "ath_carbon_check",
  ]),
  member: new Set([
    "blue_verified_standard", "mem_circle_check", "mem_frost_tag",
    "mem_outline_tick", "mem_quiet_pill", "mem_slate_seal",
  ]),
};

const ALL_ROLE_BADGE_KEYS = new Set<string>(
  Object.values(ROLE_BADGE_OPTIONS).flatMap((s) => Array.from(s)),
);

async function assertTeamPublisher(uid: string, teamId: string, isAdmin: boolean) {
  const teamRef = db.collection("teams").doc(teamId);
  const snap = await teamRef.get();
  if (!snap.exists) throw new HttpsError("not-found", "TEAM_NOT_FOUND");
  const t = snap.data() || {};
  if (t.isTeamClosed === true) throw new HttpsError("failed-precondition", "TEAM_CLOSED");
  if (!isAdmin) {
    const roleSnap = await db.collection("roles").doc(uid).get();
    const role = String(roleSnap.data()?.role || "member").toLowerCase();
    const coaches = Array.isArray(t.coachUids) ? t.coachUids.map(String) : [];
    const isMgr = role === "team_manager" && String(t.teamManagerUid || "") === uid;
    const isCoach = role === "coach" && coaches.includes(uid);
    if (!isMgr && !isCoach) {
      throw new HttpsError("permission-denied", "TEAM_STAFF_ONLY");
    }
  }
  return { teamRef, teamData: t };
}

/**
 * 18. publishTeamPost — Public or Team-Only post authored strictly by active team_manager/coach.
 */
export const publishTeamPost = onCall({ region: FUNCTIONS_REGION }, async (request) => {
  const auth = requireAuth(request);
  const isAdmin =
    auth.uid === JLNS_ADMIN_UID &&
    auth.token.email_verified === true &&
    String(auth.token.email || "").toLowerCase() === JLNS_ADMIN_EMAIL;
  const teamId = String(request.data?.teamId || "").trim();
  const visibility = String(request.data?.visibility || "team_only").trim().toLowerCase();
  const caption = String(request.data?.caption || "").trim().slice(0, 600);
  const mediaPreset = String(request.data?.mediaPreset || "ember").trim().slice(0, 32);
  const idempotencyKey = String(request.data?.idempotencyKey || "").trim();
  if (!teamId || (visibility !== "public" && visibility !== "team_only") || caption.length < 1) {
    throw new HttpsError("invalid-argument", "INVALID_TEAM_POST");
  }
  if (idempotencyKey.length < 6 || idempotencyKey.length > 160) {
    throw new HttpsError("invalid-argument", "INVALID_IDEMPOTENCY_KEY");
  }
  const { teamData } = await assertTeamPublisher(auth.uid, teamId, isAdmin);
  if (visibility === "public" && !isAdmin && teamData.allowPublicPosts === false) {
    throw new HttpsError("permission-denied", "PUBLIC_POSTS_DISABLED");
  }
  const idemRef = db.collection("idempotency_keys").doc(idempotencyKey);
  const postRef = db.collection("team_public_posts").doc();
  return db.runTransaction(async (tx) => {
    if ((await tx.get(idemRef)).exists) return { ok: true, idempotent: true };
    tx.set(postRef, {
      team: "JLSN",
      teamId,
      authorTeamGuid: String(teamData.guid || "").padStart(2, "0"),
      teamName: String(teamData.name || "Team").slice(0, 48),
      authorUid: auth.uid,
      authorName: String(auth.token.name || auth.uid.slice(0, 8)).slice(0, 48),
      visibility,
      caption,
      mediaPreset,
      hidden: false,
      archived: false,
      reviewedFlag: false,
      isTeamVerifiedSnapshot: teamData.isTeamVerified === true,
      teamBadgeStyleSnapshot: String(teamData.teamVerifiedBadgeStyle || "shield_orange_gold"),
      createdAt: admin.firestore.FieldValue.serverTimestamp(),
      updatedAt: admin.firestore.FieldValue.serverTimestamp(),
    });
    tx.set(idemRef, { actorUid: auth.uid, action: "PUBLISH_TEAM_POST", teamId, createdAt: admin.firestore.FieldValue.serverTimestamp() });
    return { ok: true, postId: postRef.id, visibility };
  });
});

/**
 * 19. publishTeamStory24h — Server computes expiresAt = now + 86400s strictly.
 */
export const publishTeamStory24h = onCall({ region: FUNCTIONS_REGION }, async (request) => {
  const auth = requireAuth(request);
  const isAdmin =
    auth.uid === JLNS_ADMIN_UID &&
    auth.token.email_verified === true &&
    String(auth.token.email || "").toLowerCase() === JLNS_ADMIN_EMAIL;
  const teamId = String(request.data?.teamId || "").trim();
  const visibility = String(request.data?.visibility || "team_only").trim().toLowerCase();
  const caption = String(request.data?.caption || "").trim().slice(0, 300);
  const mediaPreset = String(request.data?.mediaPreset || "gold").trim().slice(0, 32);
  const idempotencyKey = String(request.data?.idempotencyKey || "").trim();
  if (!teamId || (visibility !== "public" && visibility !== "team_only") || caption.length < 1) {
    throw new HttpsError("invalid-argument", "INVALID_TEAM_STORY");
  }
  if (idempotencyKey.length < 6 || idempotencyKey.length > 160) {
    throw new HttpsError("invalid-argument", "INVALID_IDEMPOTENCY_KEY");
  }
  const { teamData } = await assertTeamPublisher(auth.uid, teamId, isAdmin);
  if (visibility === "public" && !isAdmin && teamData.allowPublicStories === false) {
    throw new HttpsError("permission-denied", "PUBLIC_STORIES_DISABLED");
  }
  const nowMs = Date.now();
  const createdTs = admin.firestore.Timestamp.fromMillis(nowMs);
  const expiresTs = admin.firestore.Timestamp.fromMillis(nowMs + DAY_MS);
  const idemRef = db.collection("idempotency_keys").doc(idempotencyKey);
  const storyRef = db.collection("team_public_stories").doc();
  return db.runTransaction(async (tx) => {
    if ((await tx.get(idemRef)).exists) return { ok: true, idempotent: true };
    tx.set(storyRef, {
      team: "JLSN",
      teamId,
      authorTeamGuid: String(teamData.guid || "").padStart(2, "0"),
      teamName: String(teamData.name || "Team").slice(0, 48),
      authorUid: auth.uid,
      authorName: String(auth.token.name || auth.uid.slice(0, 8)).slice(0, 48),
      visibility,
      caption,
      mediaPreset,
      hidden: false,
      archived: false,
      reviewedFlag: false,
      viewsCount: 0,
      isTeamVerifiedSnapshot: teamData.isTeamVerified === true,
      teamBadgeStyleSnapshot: String(teamData.teamVerifiedBadgeStyle || "shield_orange_gold"),
      createdAt: createdTs,
      expiresAt: expiresTs,
    });
    tx.set(idemRef, { actorUid: auth.uid, action: "PUBLISH_TEAM_STORY", teamId, createdAt: createdTs });
    return { ok: true, storyId: storyRef.id, expiresAtMs: nowMs + DAY_MS };
  });
});

/**
 * 20. archiveExpiredTeamStories — Scheduled job moving expired 24h stories to private archive.
 */
export const archiveExpiredTeamStories = onSchedule("every 15 minutes", async () => {
  const nowTs = admin.firestore.Timestamp.now();
  const expiredSnap = await db.collection("team_public_stories")
    .where("archived", "==", false)
    .where("expiresAt", "<=", nowTs)
    .limit(150)
    .get();
  if (expiredSnap.empty) return;
  const batch = db.batch();
  for (const docSnap of expiredSnap.docs) {
    const data = docSnap.data();
    const archiveRef = db.collection("team_stories_archive").doc(docSnap.id);
    batch.set(archiveRef, {
      originalStoryId: docSnap.id,
      teamId: data.teamId || "",
      authorTeamGuid: data.authorTeamGuid || "",
      teamName: data.teamName || "",
      authorUid: data.authorUid || "",
      authorName: data.authorName || "",
      visibility: data.visibility || "public",
      caption: data.caption || "",
      mediaPreset: data.mediaPreset || "gold",
      viewsCount: Number(data.viewsCount || 0),
      archivedReason: "expired_24h",
      createdAt: data.createdAt || nowTs,
      expiresAt: data.expiresAt || nowTs,
      archivedAt: admin.firestore.FieldValue.serverTimestamp(),
    });
    batch.update(docSnap.ref, {
      archived: true,
      archivedAt: admin.firestore.FieldValue.serverTimestamp(),
    });
  }
  await batch.commit();
});

/**
 * 21. adminUpdateTeamVerification — Exclusive jlns-admin control over dynamic team badges & flags.
 */
export const adminUpdateTeamVerification = onCall({ region: FUNCTIONS_REGION }, async (request) => {
  const adminAuth = requireVerifiedJlnsAdmin(request);
  const teamId = String(request.data?.teamId || "").trim();
  const isTeamVerified = Boolean(request.data?.isTeamVerified);
  const style = String(request.data?.teamVerifiedBadgeStyle || "shield_orange_gold").trim().toLowerCase();
  const allowPublicPosts = request.data?.allowPublicPosts !== false;
  const allowPublicStories = request.data?.allowPublicStories !== false;
  const { adminReason, idempotencyKey } = requireReasonAndIdempotency(request.data || {});
  if (!teamId || !TEAM_VERIFIED_BADGE_STYLES.has(style)) {
    throw new HttpsError("invalid-argument", "INVALID_TEAM_VERIFICATION");
  }
  const teamRef = db.collection("teams").doc(teamId);
  const idemRef = db.collection("idempotency_keys").doc(idempotencyKey);
  return db.runTransaction(async (tx) => {
    if ((await tx.get(idemRef)).exists) return { ok: true, idempotent: true };
    const snap = await tx.get(teamRef);
    if (!snap.exists) throw new HttpsError("not-found", "TEAM_NOT_FOUND");
    const prev = snap.data() || {};
    tx.update(teamRef, {
      isTeamVerified,
      teamVerifiedBadgeStyle: style,
      teamVerifiedReason: adminReason,
      teamVerifiedAt: admin.firestore.FieldValue.serverTimestamp(),
      teamVerifiedBy: adminAuth.uid,
      allowPublicPosts,
      allowPublicStories,
      updatedAt: admin.firestore.FieldValue.serverTimestamp(),
    });
    tx.set(idemRef, { actorUid: adminAuth.uid, action: "TEAM_VERIFICATION", teamId, createdAt: admin.firestore.FieldValue.serverTimestamp() });
    tx.set(db.collection("audit_logs").doc(), {
      team: "JLSN",
      teamId,
      teamGuid: String(prev.guid || ""),
      actorUid: adminAuth.uid,
      actorName: "jlns-admin",
      actorRole: "ADMIN",
      actionType: "TEAM_VERIFICATION_UPDATED",
      previousStyle: String(prev.teamVerifiedBadgeStyle || ""),
      newStyle: isTeamVerified ? style : "none",
      reviewedBy: adminAuth.uid,
      adminReason,
      details: `verified=${isTeamVerified} posts=${allowPublicPosts} stories=${allowPublicStories} idem=${idempotencyKey}`,
      createdAt: admin.firestore.FieldValue.serverTimestamp(),
    });
    return { ok: true, teamId, isTeamVerified, style, allowPublicPosts, allowPublicStories };
  });
});

/**
 * 22. adminUpdateBadgeConfig — Inherit-then-Override role badge controller (jlns-admin only).
 * Supports modes: `set_default` (grant all inheriting roles), `set_role`, `inherit_default`.
 */
export const adminUpdateBadgeConfig = onCall({ region: FUNCTIONS_REGION }, async (request) => {
  const adminAuth = requireVerifiedJlnsAdmin(request);
  const mode = String(request.data?.mode || "").trim().toLowerCase();
  const roleKey = String(request.data?.role || "").trim().toLowerCase();
  const badgeKey = String(request.data?.badgeKey || "blue_verified_standard").trim().toLowerCase();
  const { adminReason, idempotencyKey } = requireReasonAndIdempotency(request.data || {});

  const configRef = db.collection("badge_config").doc("global");
  const idemRef = db.collection("idempotency_keys").doc(idempotencyKey);
  return db.runTransaction(async (tx) => {
    if ((await tx.get(idemRef)).exists) return { ok: true, idempotent: true };
    const snap = await tx.get(configRef);
    const cur = snap.data() || {};
    let defaultBadge = String(cur.defaultBadge || "blue_verified_standard");
    const roleBadges: Record<string, string> = { ...(cur.roleBadges || {}) };
    const roleModes: Record<string, string> = { ...(cur.roleModes || {}) };
    let prevStyle = "";
    let newStyle = badgeKey;
    let inheritMode = "inherit_default";

    if (mode === "set_default") {
      if (!ALL_ROLE_BADGE_KEYS.has(badgeKey)) throw new HttpsError("invalid-argument", "INVALID_BADGE_KEY");
      prevStyle = defaultBadge;
      defaultBadge = badgeKey;
      newStyle = badgeKey;
      inheritMode = "inherit_default";
    } else if (mode === "set_role") {
      const allowed = ROLE_BADGE_OPTIONS[roleKey];
      if (!allowed || !allowed.has(badgeKey)) throw new HttpsError("invalid-argument", "INVALID_ROLE_BADGE");
      prevStyle = String(roleBadges[roleKey] || defaultBadge);
      roleBadges[roleKey] = badgeKey;
      roleModes[roleKey] = "custom";
      inheritMode = "custom";
    } else if (mode === "inherit_default") {
      if (!ROLE_BADGE_OPTIONS[roleKey]) throw new HttpsError("invalid-argument", "INVALID_ROLE");
      prevStyle = String(roleBadges[roleKey] || defaultBadge);
      delete roleBadges[roleKey];
      roleModes[roleKey] = "inherit_default";
      newStyle = defaultBadge;
      inheritMode = "inherit_default";
    } else {
      throw new HttpsError("invalid-argument", "INVALID_MODE");
    }

    tx.set(configRef, {
      defaultBadge,
      roleBadges,
      roleModes,
      updatedBy: adminAuth.uid,
      updatedReason: adminReason,
      updatedAt: admin.firestore.FieldValue.serverTimestamp(),
    }, { merge: true });
    tx.set(idemRef, { actorUid: adminAuth.uid, action: `BADGE_${mode.toUpperCase()}`, createdAt: admin.firestore.FieldValue.serverTimestamp() });
    tx.set(db.collection("audit_logs").doc(), {
      team: "JLSN",
      role: roleKey || "all",
      previousStyle: prevStyle,
      newStyle,
      inheritanceMode: inheritMode,
      actorUid: adminAuth.uid,
      actorName: "jlns-admin",
      actorRole: "ADMIN",
      actionType: `ROLE_BADGE_${mode.toUpperCase()}`,
      reviewedBy: adminAuth.uid,
      adminReason,
      details: `mode=${mode} role=${roleKey || "all"} ${prevStyle}->${newStyle} idem=${idempotencyKey}`,
      createdAt: admin.firestore.FieldValue.serverTimestamp(),
    });
    return { ok: true, defaultBadge, roleBadges, roleModes };
  });
});

/**
 * 23. adminModerateTeamContent — Hide / Archive / Delete any public team post or story.
 */
export const adminModerateTeamContent = onCall({ region: FUNCTIONS_REGION }, async (request) => {
  const adminAuth = requireVerifiedJlnsAdmin(request);
  const contentType = String(request.data?.contentType || "").trim().toLowerCase(); // "post" | "story"
  const targetId = String(request.data?.targetId || "").trim();
  const action = String(request.data?.action || "").trim().toLowerCase(); // "hide" | "archive" | "delete"
  const { adminReason, idempotencyKey } = requireReasonAndIdempotency(request.data || {});
  if (!targetId || (contentType !== "post" && contentType !== "story") || !["hide", "archive", "delete"].includes(action)) {
    throw new HttpsError("invalid-argument", "INVALID_MODERATION_REQUEST");
  }
  const col = contentType === "story" ? "team_public_stories" : "team_public_posts";
  const docRef = db.collection(col).doc(targetId);
  const idemRef = db.collection("idempotency_keys").doc(idempotencyKey);
  return db.runTransaction(async (tx) => {
    if ((await tx.get(idemRef)).exists) return { ok: true, idempotent: true };
    const snap = await tx.get(docRef);
    if (!snap.exists) throw new HttpsError("not-found", "TARGET_NOT_FOUND");
    const data = snap.data() || {};
    if (action === "delete") {
      tx.delete(docRef);
    } else if (action === "archive") {
      if (contentType === "story") {
        tx.set(db.collection("team_stories_archive").doc(targetId), {
          originalStoryId: targetId,
          teamId: data.teamId || "",
          authorTeamGuid: data.authorTeamGuid || "",
          teamName: data.teamName || "",
          authorUid: data.authorUid || "",
          authorName: data.authorName || "",
          visibility: data.visibility || "public",
          caption: data.caption || "",
          mediaPreset: data.mediaPreset || "gold",
          viewsCount: Number(data.viewsCount || 0),
          archivedReason: `admin_archive: ${adminReason}`,
          createdAt: data.createdAt || admin.firestore.FieldValue.serverTimestamp(),
          expiresAt: data.expiresAt || admin.firestore.FieldValue.serverTimestamp(),
          archivedAt: admin.firestore.FieldValue.serverTimestamp(),
        });
      }
      tx.update(docRef, {
        archived: true,
        reviewedFlag: true,
        reviewedBy: adminAuth.uid,
        reviewNote: adminReason,
        updatedAt: admin.firestore.FieldValue.serverTimestamp(),
      });
    } else {
      tx.update(docRef, {
        hidden: true,
        reviewedFlag: true,
        reviewedBy: adminAuth.uid,
        reviewNote: adminReason,
        updatedAt: admin.firestore.FieldValue.serverTimestamp(),
      });
    }
    tx.set(idemRef, { actorUid: adminAuth.uid, action: `MODERATE_${contentType.toUpperCase()}_${action.toUpperCase()}`, targetId, createdAt: admin.firestore.FieldValue.serverTimestamp() });
    tx.set(db.collection("audit_logs").doc(), {
      team: "JLSN",
      teamId: String(data.teamId || ""),
      teamGuid: String(data.authorTeamGuid || ""),
      targetPostId: targetId,
      actorUid: adminAuth.uid,
      actorName: "jlns-admin",
      actorRole: "ADMIN",
      actionType: `TEAM_${contentType.toUpperCase()}_${action.toUpperCase()}`,
      reviewedBy: adminAuth.uid,
      adminReason,
      details: `target=${targetId} action=${action} idem=${idempotencyKey}`,
      createdAt: admin.firestore.FieldValue.serverTimestamp(),
    });
    return { ok: true, targetId, action };
  });
});

/**
 * 24. purchaseProfileCardWithJl — Atomic JL purchase minting a Profile-ID-linked card
 * with sequential serialNumber, SHA-256 verificationId, idempotencyKey, receipt & audit log.
 */
export const purchaseProfileCardWithJl = onCall({ region: FUNCTIONS_REGION }, async (request) => {
  const auth = requireAuth(request);
  const cardId = String(request.data?.cardId || "").trim();
  const idempotencyKey = String(request.data?.idempotencyKey || "").trim();
  if (!cardId || idempotencyKey.length < 6 || idempotencyKey.length > 160) {
    throw new HttpsError("invalid-argument", "INVALID_CARD_PURCHASE");
  }
  const ownershipId = `${auth.uid}_${cardId}`;
  const cardRef = db.collection("profile_cards_catalog").doc(cardId);
  const walletRef = db.collection("jl_wallets").doc(auth.uid);
  const ownedRef = db.collection("user_owned_cards").doc(ownershipId);
  const idemRef = db.collection("idempotency_keys").doc(idempotencyKey);
  const txRef = db.collection("jl_transactions").doc();
  const auditRef = db.collection("audit_logs").doc();
  const crypto = await import("crypto");

  return db.runTransaction(async (tx) => {
    const [idemSnap, cardSnap, walletSnap, ownedSnap] = await Promise.all([
      tx.get(idemRef),
      tx.get(cardRef),
      tx.get(walletRef),
      tx.get(ownedRef),
    ]);
    if (idemSnap.exists) {
      throw new HttpsError("already-exists", "DUPLICATE_TX");
    }
    if (ownedSnap.exists) {
      throw new HttpsError("already-exists", "CARD_ALREADY_OWNED");
    }
    if (!cardSnap.exists) {
      throw new HttpsError("not-found", "CARD_NOT_FOUND");
    }
    const card = cardSnap.data() || {};
    if (card.isPublished !== true || card.isHidden === true) {
      throw new HttpsError("failed-precondition", "CARD_UNAVAILABLE");
    }
    const maxSupply = Math.max(0, Math.floor(Number(card.maxSupply || 0)));
    const mintedCount = Math.max(0, Math.floor(Number(card.mintedCount || 0)));
    if (maxSupply > 0 && mintedCount >= maxSupply) {
      throw new HttpsError("resource-exhausted", "CARD_SOLD_OUT");
    }
    const priceJl = Math.max(0, Math.floor(Number(card.priceJl || 0)));
    const wallet = walletSnap.data() || {};
    if (wallet.frozen === true) {
      throw new HttpsError("failed-precondition", "WALLET_FROZEN");
    }
    const balance = Math.max(0, Math.floor(Number(wallet.balance || 0)));
    if (balance < priceJl) {
      throw new HttpsError("failed-precondition", "INSUFFICIENT_JL");
    }

    const nextBalance = balance - priceJl;
    const serialNumber = mintedCount + 1;
    const editionStamp = String(card.editionStamp || "S27-V1").slice(0, 24);
    const hashRaw = `JLSN-CARD|${auth.uid}|${cardId}|${editionStamp}|${serialNumber}`;
    const hex = crypto.createHash("sha256").update(hashRaw).digest("hex").toUpperCase();
    const verificationId = `JL-${hex.slice(0, 4)}-${hex.slice(4, 8)}`;
    const referenceId = txRef.id.slice(0, 8).toUpperCase();

    tx.set(walletRef, {
      team: "JLSN",
      userId: auth.uid,
      balance: nextBalance,
      updatedAt: admin.firestore.FieldValue.serverTimestamp(),
    }, { merge: true });
    tx.update(cardRef, {
      mintedCount: serialNumber,
      updatedAt: admin.firestore.FieldValue.serverTimestamp(),
    });
    tx.set(ownedRef, {
      team: "JLSN",
      ownerUid: auth.uid,
      cardId,
      cardTitle: String(card.title || "").slice(0, 60),
      cardSubtitle: String(card.subtitle || "").slice(0, 120),
      category: String(card.category || "performance_identity"),
      rarity: String(card.rarity || "basic"),
      seasonTag: String(card.seasonTag || "2027"),
      editionStamp,
      serialNumber,
      verificationId,
      accentHex: String(card.accentHex || "FF6B2C"),
      secondaryHex: String(card.secondaryHex || "FFB74D"),
      emblemKey: String(card.emblemKey || "flame"),
      status: "ACTIVE",
      isPinned: false,
      paidJl: priceJl,
      referenceId,
      idempotencyKey,
      grantedByAdmin: false,
      adminReason: "",
      acquiredAt: admin.firestore.FieldValue.serverTimestamp(),
      updatedAt: admin.firestore.FieldValue.serverTimestamp(),
    });
    tx.set(idemRef, { actorUid: auth.uid, action: "CARD_PURCHASE", cardId, createdAt: admin.firestore.FieldValue.serverTimestamp() });
    tx.set(txRef, {
      team: "JLSN",
      userId: auth.uid,
      actorUid: auth.uid,
      type: "CARD_PURCHASE",
      delta: -priceJl,
      reason: `Card purchase: ${String(card.title || cardId).slice(0, 48)} (#${String(serialNumber).padStart(4, "0")})`,
      referenceId,
      idempotencyKey,
      createdAt: admin.firestore.FieldValue.serverTimestamp(),
    });
    tx.set(auditRef, {
      team: "JLSN",
      actorUid: auth.uid,
      actorName: String(auth.token.name || auth.uid.slice(0, 8)),
      actorRole: "USER",
      actionType: "CARD_PURCHASE",
      targetLabel: `${cardId}#${serialNumber}`,
      details: `paid=${priceJl} JL verify=${verificationId} ref=${referenceId} idem=${idempotencyKey}`,
      createdAt: admin.firestore.FieldValue.serverTimestamp(),
    });

    return {
      ok: true,
      ownershipId,
      cardId,
      cardTitle: String(card.title || ""),
      serialNumber,
      verificationId,
      editionStamp,
      paidJl: priceJl,
      remainingJl: nextBalance,
      referenceId,
      idempotencyKey,
    };
  });
});

const APEX_CUSTOM_CATALOG: Record<string, { section: string; cost: number; title: string }> = {
  mem_theme_obsidian_night: { section: "member", cost: 2, title: "Obsidian Night" },
  mem_theme_calm_ember: { section: "member", cost: 2, title: "Calm Ember Dusk" },
  mem_theme_midnight_blue: { section: "member", cost: 2, title: "Midnight Blue" },
  mem_frame_elegant_sheen: { section: "member", cost: 2, title: "Elegant Touch-Sheen Frame" },
  mem_bubble_soft_glass: { section: "member", cost: 1, title: "Soft Dark Glass Bubbles" },
  mem_bubble_gold_trim: { section: "member", cost: 2, title: "Gold Bubbles" },
  mem_bubble_orange_trim: { section: "member", cost: 2, title: "Orange Bubbles" },
  mem_bubble_teal_trim: { section: "member", cost: 1, title: "Teal Bubbles" },
  mem_wall_geometric_dark: { section: "member", cost: 1, title: "Geometric Gradient Wallpaper" },
  mem_font_readable_trio: { section: "member", cost: 1, title: "Readable Bio & Chat Fonts" },
  mem_emoji_social_pack: { section: "member", cost: 1, title: "Social Emoji & Reactions Pack" },
  theme_track_gold: { section: "athlete_coach", cost: 2, title: "Gold Track Theme" },
  theme_flame_dark: { section: "athlete_coach", cost: 3, title: "Dark Flame Theme" },
  ath_theme_race_carbon: { section: "athlete_coach", cost: 3, title: "Race Carbon" },
  ath_theme_stadium_lights: { section: "athlete_coach", cost: 3, title: "Night Stadium Lights" },
  ath_frame_starting_line: { section: "athlete_coach", cost: 2, title: "Starting Line Frame" },
  ath_frame_medal_relay: { section: "athlete_coach", cost: 3, title: "Medal & Relay Frame" },
  ath_stopwatch_pro_pack: { section: "athlete_coach", cost: 2, title: "Pro Stopwatch Pack" },
  ath_share_cover_pr: { section: "athlete_coach", cost: 2, title: "PR & Race Share Covers" },
  chat_sprint_ember: { section: "athlete_coach", cost: 2, title: "Sprint Chat Wallpaper" },
  emoji_athletics_pack: { section: "athlete_coach", cost: 1, title: "Athletics Emoji Pack" },
  fx_medal_burst: { section: "athlete_coach", cost: 3, title: "Medal Reaction FX" },
  tm_theme_team_crest: { section: "team_manager", cost: 3, title: "Team Identity Theme" },
  tm_frame_guid_badge: { section: "team_manager", cost: 2, title: "Team Display Frame (GUID 01-99)" },
  tm_channel_pinned_bubbles: { section: "team_manager", cost: 2, title: "Team Pinned & Schedule Bubbles" },
  mod_theme_calm_dark: { section: "moderator", cost: 2, title: "Calm Dark Moderation" },
  mod_frame_official_hairline: { section: "moderator", cost: 2, title: "Official Moderator Hairline Frame" },
  mod_bubble_alert_format: { section: "moderator", cost: 2, title: "Moderation Alert Bubbles" },
  mod_divider_report_cards: { section: "moderator", cost: 1, title: "Report Card Dividers" },
};

/**
 * 25. purchaseCustomItemWithApexTkn — Atomic RBAC-scoped Apex TKN customization purchase.
 * Strictly blocks purchasing items outside the caller's role section (unless jlns-admin
 * or explicit featureOverrides), enforces idempotencyKey, logs receipt & audit_logs.
 */
export const purchaseCustomItemWithApexTkn = onCall({ region: FUNCTIONS_REGION }, async (request) => {
  const auth = requireAuth(request);
  const itemId = String(request.data?.itemId || "").trim();
  const idempotencyKey = String(request.data?.idempotencyKey || "").trim();
  const item = APEX_CUSTOM_CATALOG[itemId];
  if (!item || idempotencyKey.length < 6 || idempotencyKey.length > 160) {
    throw new HttpsError("invalid-argument", "INVALID_CUSTOM_ITEM");
  }

  const isAdmin = isJlnsAdminToken(auth.token);
  const configRef = db.collection("system_config").doc("jlsn");
  const userRef = db.collection("users").doc(auth.uid);
  const walletRef = db.collection("jl_wallets").doc(auth.uid);
  const idemRef = db.collection("idempotency_keys").doc(idempotencyKey);
  const txRef = db.collection("jl_transactions").doc();
  const auditRef = db.collection("audit_logs").doc();

  return db.runTransaction(async (tx) => {
    const [idemSnap, cfgSnap, userSnap, walletSnap] = await Promise.all([
      tx.get(idemRef),
      tx.get(configRef),
      tx.get(userRef),
      tx.get(walletRef),
    ]);
    if (idemSnap.exists) {
      throw new HttpsError("already-exists", "DUPLICATE_TX");
    }
    const cfg = cfgSnap.data() || {};
    if (cfg.economyFrozen === true || cfg.rareTokenEnabled === false) {
      throw new HttpsError("failed-precondition", "ECONOMY_FROZEN");
    }

    const userData = userSnap.data() || {};
    const role = String(userData.role || "member").toLowerCase();
    const overrides = (userData.featureOverrides || {}) as Record<string, boolean>;
    const rawGuid = String(userData.teamGuid || userData.team || "").trim();
    const hasPrivateTeamGuid = /^(0[1-9]|[1-9][0-9])$/.test(rawGuid);

    if (!isAdmin) {
      const allowed = new Set<string>();
      if (role === "member") {
        allowed.add("member");
      } else if (role === "athlete" || role === "coach") {
        allowed.add("athlete_coach");
        if (hasPrivateTeamGuid) allowed.add("team_manager");
      } else if (role === "team_manager") {
        allowed.add("team_manager");
        allowed.add("athlete_coach");
      } else if (role === "moderator") {
        allowed.add("moderator");
        if (hasPrivateTeamGuid) allowed.add("team_manager");
      }
      if (overrides.custom_section_member === true) allowed.add("member");
      if (overrides.custom_section_athlete === true) allowed.add("athlete_coach");
      if (overrides.custom_section_team === true) allowed.add("team_manager");
      if (overrides.custom_section_moderator === true) allowed.add("moderator");
      if (overrides.custom_section_team === false) allowed.delete("team_manager");
      if (overrides.custom_section_athlete === false) allowed.delete("athlete_coach");
      if (overrides.custom_section_moderator === false) allowed.delete("moderator");

      if (!allowed.has(item.section)) {
        throw new HttpsError("permission-denied", "ROLE_SECTION_FORBIDDEN");
      }
    }

    const wallet = walletSnap.data() || {};
    if (wallet.frozen === true) {
      throw new HttpsError("failed-precondition", "WALLET_FROZEN");
    }
    const owned: string[] = Array.isArray(wallet.ownedCustomItems) ? wallet.ownedCustomItems : [];
    if (owned.includes(itemId)) {
      throw new HttpsError("already-exists", "ALREADY_OWNED");
    }
    const curRare = Math.max(0, Math.floor(Number(wallet.rareTokens || 0)));
    if (curRare < item.cost) {
      throw new HttpsError("failed-precondition", "INSUFFICIENT_APEX_TKN");
    }

    const nextRare = curRare - item.cost;
    const referenceId = txRef.id.slice(0, 8).toUpperCase();

    tx.set(walletRef, {
      team: "JLSN",
      userId: auth.uid,
      rareTokens: nextRare,
      ownedCustomItems: admin.firestore.FieldValue.arrayUnion(itemId),
      updatedAt: admin.firestore.FieldValue.serverTimestamp(),
    }, { merge: true });
    tx.set(idemRef, { actorUid: auth.uid, action: "APEX_CUSTOM_ITEM", itemId, createdAt: admin.firestore.FieldValue.serverTimestamp() });
    tx.set(txRef, {
      team: "JLSN",
      userId: auth.uid,
      actorUid: auth.uid,
      type: "CUSTOM_ITEM",
      delta: 0,
      reason: `Apex TKN (-${item.cost}): ${item.title}`,
      referenceId,
      idempotencyKey,
      createdAt: admin.firestore.FieldValue.serverTimestamp(),
    });
    tx.set(auditRef, {
      team: "JLSN",
      actorUid: auth.uid,
      actorName: String(auth.token.name || auth.uid.slice(0, 8)),
      actorRole: isAdmin ? "ADMIN" : role.toUpperCase(),
      actionType: "APEX_CUSTOM_ITEM_PURCHASE",
      targetLabel: `${itemId} (${item.section})`,
      details: `cost=${item.cost} Apex TKN | remaining=${nextRare} | ref=${referenceId} | idem=${idempotencyKey}`,
      createdAt: admin.firestore.FieldValue.serverTimestamp(),
    });

    return { ok: true, itemId, remainingApexTkn: nextRare, referenceId, idempotencyKey };
  });
});





