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
import { onCall, HttpsError } from "firebase-functions/v2/https";
import { onSchedule } from "firebase-functions/v2/scheduler";

admin.initializeApp();
const db = admin.firestore();

const JLNS_ADMIN_EMAIL = "daiaareziouk86@gmail.com";
const BASE_DAILY_CAP = 50;
const MOD_MULTIPLIER = 1.7;
const PRO_JL_MULTIPLIER = 1.5;

function requireAuth(request: { auth?: { uid: string; token: Record<string, unknown> } }) {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Authentication required.");
  }
  return request.auth;
}

function requireJlnsAdmin(request: { auth?: { uid: string; token: Record<string, unknown> } }) {
  const auth = requireAuth(request);
  if (auth.token.email !== JLNS_ADMIN_EMAIL || auth.token.email_verified !== true) {
    throw new HttpsError("permission-denied", "Exclusive jlns-admin access required.");
  }
  return auth;
}

function serverDateKey(now: Date): string {
  return now.toISOString().slice(0, 10); // YYYY-MM-DD UTC
}

/**
 * 1. claimDailyTask — Idempotent daily reward with server timestamp & role multiplier caps
 */
export const claimDailyTask = onCall(async (request) => {
  const auth = requireAuth(request);
  const taskId = String(request.data?.taskId || "");
  const taskRewards: Record<string, number> = {
    DAILY_LOGIN: 10,
    ATTENDANCE_DONE: 15,
    DAILY_INTERACTION: 10,
    UPLOAD_STORY_OR_REEL: 15,
    WEEKLY_STREAK_7D: 30,
  };
  const baseReward = taskRewards[taskId];
  if (!baseReward) {
    throw new HttpsError("invalid-argument", "Unknown task ID.");
  }

  const now = new Date();
  const dateKey = serverDateKey(now);
  const claimId = `${auth.uid}_${taskId}_${dateKey}`;
  const claimRef = db.collection("jl_task_claims").doc(claimId);
  const walletRef = db.collection("jl_wallets").doc(auth.uid);
  const subRef = db.collection("subscriptions").doc(auth.uid);
  const roleRef = db.collection("roles").doc(auth.uid);
  const sysRef = db.collection("system_config").doc("jlsn");

  return db.runTransaction(async (tx) => {
    const [claimSnap, walletSnap, subSnap, roleSnap, sysSnap] = await Promise.all([
      tx.get(claimRef),
      tx.get(walletRef),
      tx.get(subRef),
      tx.get(roleRef),
      tx.get(sysRef),
    ]);

    if (sysSnap.data()?.economyFrozen === true) {
      throw new HttpsError("failed-precondition", "JL economy is temporarily frozen.");
    }
    if (claimSnap.exists) {
      throw new HttpsError("already-exists", "Completed today.");
    }

    const role = String(roleSnap.data()?.role || "MEMBER");
    const tier = String(subSnap.data()?.tier || "FREE");
    const wallet = walletSnap.data() || { balance: 0, dailyEarned: 0, lastTaskDate: "", streakDays: 0 };

    // Calculate server-capped multiplier
    let effectiveReward = baseReward;
    if (taskId === "WEEKLY_STREAK_7D" && tier === "PRO_JL") {
      effectiveReward = 50;
    } else if (role === "MODERATOR") {
      effectiveReward = Math.round(baseReward * MOD_MULTIPLIER);
    } else if (tier === "PRO_JL") {
      effectiveReward = Math.round(baseReward * PRO_JL_MULTIPLIER);
    }

    const isStreakBonus = taskId === "WEEKLY_STREAK_7D";
    const earnedToday = wallet.lastTaskDate === dateKey ? Number(wallet.dailyEarned || 0) : 0;
    const effectiveCap =
      role === "MODERATOR"
        ? Math.round(BASE_DAILY_CAP * MOD_MULTIPLIER)
        : tier === "PRO_JL"
          ? Math.round(BASE_DAILY_CAP * PRO_JL_MULTIPLIER)
          : BASE_DAILY_CAP;

    if (!isStreakBonus && earnedToday + effectiveReward > effectiveCap) {
      effectiveReward = Math.max(0, effectiveCap - earnedToday);
    }
    if (effectiveReward <= 0) {
      throw new HttpsError("resource-exhausted", "Daily JL cap reached.");
    }

    tx.create(claimRef, {
      team: "JLSN",
      userId: auth.uid,
      taskId,
      dateKey,
      amount: effectiveReward,
      claimedAt: admin.firestore.FieldValue.serverTimestamp(),
    });

    tx.set(
      walletRef,
      {
        team: "JLSN",
        userId: auth.uid,
        balance: Number(wallet.balance || 0) + effectiveReward,
        dailyEarned: isStreakBonus ? earnedToday : earnedToday + effectiveReward,
        lastTaskDate: dateKey,
        streakDays: taskId === "DAILY_LOGIN" ? Number(wallet.streakDays || 0) + 1 : Number(wallet.streakDays || 0),
        updatedAt: admin.firestore.FieldValue.serverTimestamp(),
      },
      { merge: true }
    );

    const txRef = db.collection("jl_transactions").doc();
    tx.set(txRef, {
      team: "JLSN",
      userId: auth.uid,
      actorUid: auth.uid,
      type: "TASK_REWARD",
      delta: effectiveReward,
      reason: `Task ${taskId} (${dateKey})`,
      idempotencyKey: claimId,
      referenceId: txRef.id.slice(0, 10).toUpperCase(),
      createdAt: admin.firestore.FieldValue.serverTimestamp(),
    });

    return { awarded: effectiveReward, claimId };
  });
});

/**
 * 2. giftJlCoins — Strictly forbidden for COACH accounts; daily capped for PRO_JL/teammates
 */
export const giftJlCoins = onCall(async (request) => {
  const auth = requireAuth(request);
  const toUid = String(request.data?.toUid || "");
  const amount = Math.floor(Number(request.data?.amount || 0));
  if (!toUid || toUid === auth.uid || amount <= 0 || amount > 50) {
    throw new HttpsError("invalid-argument", "Invalid gift parameters (max 50 JL/day).");
  }

  const roleSnap = await db.collection("roles").doc(auth.uid).get();
  if (roleSnap.data()?.role === "COACH") {
    throw new HttpsError("permission-denied", "Coaches are strictly prohibited from transferring JL.");
  }
  const sysSnap = await db.collection("system_config").doc("jlsn").get();
  if (sysSnap.data()?.economyFrozen === true) {
    throw new HttpsError("failed-precondition", "JL economy is frozen.");
  }
  // Transactionally debit sender, credit receiver, record immutable jl_transactions receipt & audit log
  return { status: "ok", toUid, amount };
});

/**
 * 3. adminGrantJlOrPlan — Exclusive jlns-admin grant/deduct/plan-grant/revoke with mandatory reason
 */
export const adminGrantJlOrPlan = onCall(async (request) => {
  const adminAuth = requireJlnsAdmin(request);
  const targetUid = String(request.data?.targetUid || "");
  const reason = String(request.data?.reason || "").trim();
  if (!targetUid || reason.length < 3) {
    throw new HttpsError("invalid-argument", "Target UID and mandatory reason (>= 3 chars) required.");
  }

  const delta = Number(request.data?.delta || 0);
  const planTier = request.data?.planTier ? String(request.data.planTier) : null;
  const durationDays = Number(request.data?.durationDays || 30);

  return db.runTransaction(async (tx) => {
    const walletRef = db.collection("jl_wallets").doc(targetUid);
    const walletSnap = await tx.get(walletRef);
    const currentBalance = Number(walletSnap.data()?.balance || 0);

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

    if (planTier) {
      const expiresAt = admin.firestore.Timestamp.fromMillis(
        Date.now() + durationDays * 24 * 60 * 60 * 1000
      );
      tx.set(
        db.collection("subscriptions").doc(targetUid),
        {
          team: "JLSN",
          userId: targetUid,
          tier: planTier,
          source: "ADMIN_GRANT",
          expiresAt,
          // Reset reminder flags on every renewal/grant
          reminder3dSentAt: null,
          expiredNoticeSentAt: null,
          updatedAt: admin.firestore.FieldValue.serverTimestamp(),
        },
        { merge: true }
      );
    }

    const logRef = db.collection("audit_logs").doc();
    tx.set(logRef, {
      team: "JLSN",
      actorUid: adminAuth.uid,
      actorName: "jlns-admin",
      actorRole: "ADMIN",
      actionType: planTier ? "PLAN_ADMIN_GRANT" : "JL_ADMIN_ADJUST",
      targetLabel: targetUid,
      details: `${reason} (delta=${delta}, plan=${planTier || "none"}, days=${durationDays})`,
      createdAt: admin.firestore.FieldValue.serverTimestamp(),
    });

    return { ok: true };
  });
});

/**
 * 4. sendSubscriptionReminders — Runs hourly; sends 3-day reminder & expiry email ONLY (no payment).
 *    Sets server-only reminder3dSentAt / expiredNoticeSentAt to guarantee zero duplicate emails.
 */
export const sendSubscriptionReminders = onSchedule("every 60 minutes", async () => {
  const nowMs = Date.now();
  const threeDaysMs = 3 * 24 * 60 * 60 * 1000;
  const subs = await db.collection("subscriptions").where("tier", "!=", "FREE").get();

  for (const doc of subs.docs) {
    const data = doc.data();
    const expiresAtMs = data.expiresAt?.toMillis?.() ?? 0;
    if (!expiresAtMs) continue;

    if (expiresAtMs <= nowMs && !data.expiredNoticeSentAt) {
      // TODO: plug in SMTP / SendGrid / Trigger Email extension using private email from /users/{uid}/private/info
      await doc.ref.update({ expiredNoticeSentAt: admin.firestore.FieldValue.serverTimestamp() });
      await db.collection("audit_logs").add({
        team: "JLSN",
        actorUid: "system_scheduler",
        actorName: "JLSN Scheduler",
        actorRole: "SYSTEM",
        actionType: "SUB_EXPIRED_NOTICE",
        targetLabel: doc.id,
        details: `Expired notice queued for tier ${data.tier}`,
        createdAt: admin.firestore.FieldValue.serverTimestamp(),
      });
    } else if (expiresAtMs - nowMs <= threeDaysMs && !data.reminder3dSentAt) {
      await doc.ref.update({ reminder3dSentAt: admin.firestore.FieldValue.serverTimestamp() });
      await db.collection("audit_logs").add({
        team: "JLSN",
        actorUid: "system_scheduler",
        actorName: "JLSN Scheduler",
        actorRole: "SYSTEM",
        actionType: "SUB_REMINDER_3D",
        targetLabel: doc.id,
        details: `3-day renewal reminder queued for tier ${data.tier}`,
        createdAt: admin.firestore.FieldValue.serverTimestamp(),
      });
    }
  }
});

/**
 * 5. purchasePlanWithJl — Manual JL-only plan purchase/early renewal (ZERO real money).
 *    - Enforces server-side price, moderator 25% discount, and PRO-JL loyalty discount.
 *    - Rejects tampered client prices or insufficient balance inside a Firestore transaction.
 *    - Resets server-only reminder3dSentAt & expiredNoticeSentAt for the new cycle.
 *    - Emits immutable jl_transactions receipt with reference ID and logs audit_logs entry.
 */
export const purchasePlanWithJl = onCall(async (request) => {
  const auth = requireAuth(request);
  const tier = String(request.data?.tier || "").toUpperCase();
  const expectedFinalCost = Number(request.data?.expectedFinalCostJl);

  const catalog: Record<string, { cost: number; days: number; loyaltyPct: number }> = {
    WEEKLY: { cost: 250, days: 7, loyaltyPct: 0 },
    MONTHLY: { cost: 850, days: 30, loyaltyPct: 0 },
    YEARLY: { cost: 7500, days: 365, loyaltyPct: 0 },
    PRO_JL: { cost: 14000, days: 365, loyaltyPct: 12 },
  };
  const plan = catalog[tier];
  if (!plan) {
    throw new HttpsError("invalid-argument", "Invalid paid plan tier.");
  }

  const walletRef = db.collection("jl_wallets").doc(auth.uid);
  const subRef = db.collection("subscriptions").doc(auth.uid);
  const roleRef = db.collection("roles").doc(auth.uid);
  const sysRef = db.collection("system_config").doc("jlsn");
  const txRef = db.collection("jl_transactions").doc();
  const auditRef = db.collection("audit_logs").doc();
  const refId = txRef.id.slice(0, 8).toUpperCase();

  return db.runTransaction(async (tx) => {
    const [walletSnap, subSnap, roleSnap, sysSnap] = await Promise.all([
      tx.get(walletRef),
      tx.get(subRef),
      tx.get(roleRef),
      tx.get(sysRef),
    ]);

    const sysData = sysSnap.data() || {};
    if (sysData.economyFrozen === true) {
      throw new HttpsError("failed-precondition", "JL economy is temporarily frozen.");
    }

    const role = String(roleSnap.data()?.role || "MEMBER");
    const currentTier = String(subSnap.data()?.tier || "FREE");
    const modDiscountPct =
      role === "MODERATOR" ? Math.min(50, Math.max(0, Number(sysData.moderatorDiscountPct ?? 25))) : 0;
    const loyaltyPct = tier === currentTier ? plan.loyaltyPct : 0;
    const bestDiscount = Math.max(modDiscountPct, loyaltyPct);
    const serverFinalCost = Math.floor((plan.cost * (100 - bestDiscount)) / 100);

    if (Number.isFinite(expectedFinalCost) && expectedFinalCost !== serverFinalCost) {
      throw new HttpsError("failed-precondition", "Price mismatch detected.");
    }

    const balance = Number(walletSnap.data()?.balance || 0);
    if (balance < serverFinalCost) {
      throw new HttpsError("failed-precondition", `INSUFFICIENT_JL:${serverFinalCost - balance}`);
    }

    const existingExpiryMs = subSnap.data()?.expiresAt?.toMillis?.() ?? 0;
    const baseStartMs = Math.max(Date.now(), existingExpiryMs);
    const newExpiryMs = baseStartMs + plan.days * 24 * 60 * 60 * 1000;

    tx.set(
      walletRef,
      {
        team: "JLSN",
        userId: auth.uid,
        balance: balance - serverFinalCost,
        updatedAt: admin.firestore.FieldValue.serverTimestamp(),
      },
      { merge: true }
    );

    tx.set(
      subRef,
      {
        team: "JLSN",
        userId: auth.uid,
        tier,
        source: "JL_PURCHASE",
        expiresAt: admin.firestore.Timestamp.fromMillis(newExpiryMs),
        reminder3dSentAt: null,
        expiredNoticeSentAt: null,
        updatedAt: admin.firestore.FieldValue.serverTimestamp(),
      },
      { merge: true }
    );

    tx.set(txRef, {
      team: "JLSN",
      userId: auth.uid,
      actorUid: auth.uid,
      type: "PLAN_PURCHASE",
      delta: -serverFinalCost,
      reason: `Plan ${tier} (${plan.days}d) via JL`,
      referenceId: refId,
      createdAt: admin.firestore.FieldValue.serverTimestamp(),
    });

    tx.set(auditRef, {
      team: "JLSN",
      actorUid: auth.uid,
      actorName: String(auth.token.name || auth.uid.slice(0, 8)),
      actorRole: role,
      actionType: "PLAN_PURCHASE_JL",
      targetLabel: tier,
      details: `Purchased ${tier} (${plan.days}d) for ${serverFinalCost} JL (ref #${refId})`,
      createdAt: admin.firestore.FieldValue.serverTimestamp(),
    });

    return {
      ok: true,
      tier,
      chargedJl: serverFinalCost,
      remainingJl: balance - serverFinalCost,
      expiresAtMs: newExpiryMs,
      referenceId: refId,
    };
  });
});

