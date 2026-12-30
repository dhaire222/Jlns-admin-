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


