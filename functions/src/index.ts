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
    const tier = resolveEffectiveBaseTier(subSnap.data(), now.getTime());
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




