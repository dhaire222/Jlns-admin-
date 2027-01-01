/**
 * JLNS Track — Authoritative Cloudflare Worker for Agora RTC AccessToken2 ("007")
 *
 * Deployed URL: https://jlns-admin.daiaareziouk86.workers.dev/token
 * Firebase Project ID: gen-lang-client-0530581886
 *
 * Security Rules:
 * - AGORA_APP_ID, AGORA_APP_CERTIFICATE, and FIREBASE_PROJECT_ID are read from Worker Secrets (env).
 * - NEVER hardcode or commit AGORA_APP_CERTIFICATE in source code or Android client.
 * - Requires a valid Firebase Auth ID Token in Authorization: Bearer <idToken>.
 * - Verifies RS256 signature against Google's official Firebase Secure Token JWKS (with rotation retry).
 * - Validates channelName, numeric uid, and role before minting a fresh 1-hour (3600s) token.
 * - Never persists tokens (Cache-Control: no-store) and never enables recording privileges.
 */

export interface Env {
  AGORA_APP_ID: string;
  AGORA_APP_CERTIFICATE: string;
  FIREBASE_PROJECT_ID: string;
  ALLOWED_ORIGINS?: string; // Optional comma-separated list for web clients; native Android omits Origin
}

const TOKEN_TTL_SECONDS = 3600; // 1 hour
const CHANNEL_REGEX = /^[a-zA-Z0-9_-]{3,64}$/;
const JWKS_URL =
  "https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com";

const SERVICE_RTC = 1;
const PRIV_JOIN_CHANNEL = 1;
const PRIV_PUBLISH_AUDIO = 2;
const PRIV_PUBLISH_VIDEO = 3;
const PRIV_PUBLISH_DATA = 4;

interface JwkKey extends JsonWebKey {
  kid: string;
}

let cachedJwks: { keys: JwkKey[]; expiresAt: number } | null = null;

function textBytes(value: string): Uint8Array {
  return new TextEncoder().encode(value);
}

function concatBytes(chunks: Uint8Array[]): Uint8Array {
  const total = chunks.reduce((sum, c) => sum + c.length, 0);
  const out = new Uint8Array(total);
  let offset = 0;
  for (const chunk of chunks) {
    out.set(chunk, offset);
    offset += chunk.length;
  }
  return out;
}

function packUint16LE(value: number): Uint8Array {
  const buf = new ArrayBuffer(2);
  new DataView(buf).setUint16(0, value & 0xffff, true);
  return new Uint8Array(buf);
}

function packUint32LE(value: number): Uint8Array {
  const buf = new ArrayBuffer(4);
  new DataView(buf).setUint32(0, value >>> 0, true);
  return new Uint8Array(buf);
}

function packBytes(bytes: Uint8Array): Uint8Array {
  return concatBytes([packUint16LE(bytes.length), bytes]);
}

function packString(value: string): Uint8Array {
  return packBytes(textBytes(value));
}

function packTreeMapUInt32(entries: Array<[number, number]>): Uint8Array {
  const sorted = [...entries].sort((a, b) => a[0] - b[0]);
  const parts: Uint8Array[] = [packUint16LE(sorted.length)];
  for (const [k, v] of sorted) {
    parts.push(packUint16LE(k), packUint32LE(v));
  }
  return concatBytes(parts);
}

async function hmacSha256(keyBytes: Uint8Array, dataBytes: Uint8Array): Promise<Uint8Array> {
  const cryptoKey = await crypto.subtle.importKey(
    "raw",
    keyBytes,
    { name: "HMAC", hash: "SHA-256" },
    false,
    ["sign"]
  );
  const sig = await crypto.subtle.sign("HMAC", cryptoKey, dataBytes);
  return new Uint8Array(sig);
}

async function zlibDeflate(input: Uint8Array): Promise<Uint8Array> {
  const stream = new CompressionStream("deflate");
  const writer = stream.writable.getWriter();
  await writer.write(input);
  await writer.close();
  const compressed = await new Response(stream.readable).arrayBuffer();
  return new Uint8Array(compressed);
}

function toBase64(bytes: Uint8Array): string {
  let binary = "";
  for (let i = 0; i < bytes.length; i++) {
    binary += String.fromCharCode(bytes[i]);
  }
  return btoa(binary);
}

function base64UrlDecode(input: string): Uint8Array {
  const normalized = input.replace(/-/g, "+").replace(/_/g, "/");
  const pad = normalized.length % 4 === 0 ? "" : "=".repeat(4 - (normalized.length % 4));
  const raw = atob(normalized + pad);
  const out = new Uint8Array(raw.length);
  for (let i = 0; i < raw.length; i++) {
    out[i] = raw.charCodeAt(i);
  }
  return out;
}

/**
 * Pure Web Crypto Agora AccessToken2 ("007") builder for ServiceRtc.
 */
async function buildAgoraRtcToken007(params: {
  appId: string;
  appCertificate: string;
  channelName: string;
  uid: number;
  role: "publisher" | "subscriber";
  expireSeconds: number;
}): Promise<{ token: string; issueTs: number; expireSeconds: number }> {
  const issueTs = Math.floor(Date.now() / 1000);
  const saltBytes = new Uint8Array(4);
  crypto.getRandomValues(saltBytes);
  const salt = (new DataView(saltBytes.buffer).getUint32(0, true) % 99999999) + 1;

  const privileges: Array<[number, number]> = [[PRIV_JOIN_CHANNEL, params.expireSeconds]];
  if (params.role === "publisher") {
    privileges.push(
      [PRIV_PUBLISH_AUDIO, params.expireSeconds],
      [PRIV_PUBLISH_VIDEO, params.expireSeconds],
      [PRIV_PUBLISH_DATA, params.expireSeconds]
    );
  }

  const uidStr = params.uid === 0 ? "" : String(params.uid);
  const serviceRtc = concatBytes([
    packUint16LE(SERVICE_RTC),
    packTreeMapUInt32(privileges),
    packString(params.channelName),
    packString(uidStr),
  ]);

  const signingInfo = concatBytes([
    packString(params.appId),
    packUint32LE(issueTs),
    packUint32LE(params.expireSeconds),
    packUint32LE(salt),
    packUint16LE(1), // service count = 1 (ServiceRtc)
    serviceRtc,
  ]);

  // Official AccessToken2 key derivation:
  // signing = HMAC(key=packUint32(issueTs), msg=appCert)
  // signing = HMAC(key=packUint32(salt), msg=signing)
  // signature = HMAC(key=signing, msg=signingInfo)
  let signing = await hmacSha256(packUint32LE(issueTs), textBytes(params.appCertificate));
  signing = await hmacSha256(packUint32LE(salt), signing);
  const signature = await hmacSha256(signing, signingInfo);

  const content = concatBytes([packBytes(signature), signingInfo]);
  const compressed = await zlibDeflate(content);
  return {
    token: "007" + toBase64(compressed),
    issueTs,
    expireSeconds: params.expireSeconds,
  };
}

async function fetchFirebaseJwks(forceRefresh = false): Promise<JwkKey[]> {
  const now = Date.now();
  if (!forceRefresh && cachedJwks && cachedJwks.expiresAt > now) {
    return cachedJwks.keys;
  }
  const resp = await fetch(JWKS_URL);
  if (!resp.ok) {
    throw new Error("Failed to load Firebase signing keys.");
  }
  const data = (await resp.json()) as { keys: JwkKey[] };
  cachedJwks = { keys: data.keys || [], expiresAt: now + 60 * 60 * 1000 };
  return cachedJwks.keys;
}

async function verifyFirebaseIdToken(
  idToken: string,
  expectedProjectId: string
): Promise<{ uid: string; email?: string; emailVerified?: boolean } | null> {
  const parts = idToken.split(".");
  if (parts.length !== 3) return null;

  try {
    const header = JSON.parse(new TextDecoder().decode(base64UrlDecode(parts[0]))) as {
      alg?: string;
      kid?: string;
    };
    if (header.alg !== "RS256" || !header.kid) return null;

    const payload = JSON.parse(new TextDecoder().decode(base64UrlDecode(parts[1]))) as {
      iss?: string;
      aud?: string;
      sub?: string;
      exp?: number;
      iat?: number;
      email?: string;
      email_verified?: boolean;
    };

    const nowSec = Math.floor(Date.now() / 1000);
    if (!payload.sub || typeof payload.sub !== "string") return null;
    if (payload.aud !== expectedProjectId) return null;
    if (payload.iss !== `https://securetoken.google.com/${expectedProjectId}`) return null;
    if (!payload.exp || payload.exp <= nowSec) return null;
    if (!payload.iat || payload.iat > nowSec + 300) return null;

    let keys = await fetchFirebaseJwks(false);
    let jwk = keys.find((k) => k.kid === header.kid);
    // Retry once with fresh JWKS in case Google rotated signing keys during cache window.
    if (!jwk) {
      keys = await fetchFirebaseJwks(true);
      jwk = keys.find((k) => k.kid === header.kid);
    }
    if (!jwk) return null;

    const publicKey = await crypto.subtle.importKey(
      "jwk",
      jwk,
      { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" },
      false,
      ["verify"]
    );
    const verified = await crypto.subtle.verify(
      "RSASSA-PKCS1-v1_5",
      publicKey,
      base64UrlDecode(parts[2]),
      textBytes(`${parts[0]}.${parts[1]}`)
    );
    if (!verified) return null;

    return {
      uid: payload.sub,
      email: payload.email,
      emailVerified: payload.email_verified === true,
    };
  } catch {
    return null;
  }
}

function buildCorsHeaders(request: Request, env: Env): Record<string, string> {
  const origin = request.headers.get("Origin");
  if (!origin) return {};
  const allowed = (env.ALLOWED_ORIGINS || "")
    .split(",")
    .map((s) => s.trim())
    .filter(Boolean);
  if (!allowed.includes(origin)) return {};
  return {
    "Access-Control-Allow-Origin": origin,
    "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
    "Access-Control-Allow-Headers": "Content-Type, Authorization",
    "Vary": "Origin",
  };
}

function jsonResponse(body: Record<string, unknown>, status: number, extraHeaders: Record<string, string> = {}) {
  return new Response(JSON.stringify(body), {
    status,
    headers: {
      "Content-Type": "application/json; charset=utf-8",
      "Cache-Control": "no-store",
      ...extraHeaders,
    },
  });
}

export default {
  async fetch(request: Request, env: Env): Promise<Response> {
    const cors = buildCorsHeaders(request, env);
    const url = new URL(request.url);
    const pathname = url.pathname.replace(/\/+$/, "") || "/";

    if (request.method === "OPTIONS") {
      return new Response(null, { status: 204, headers: cors });
    }

    if ((pathname === "/" || pathname === "/health") && request.method === "GET") {
      return jsonResponse(
        {
          ok: true,
          service: "jlns-admin-agora-token",
          endpoint: "POST /token",
        },
        200,
        cors
      );
    }

    if (pathname !== "/token") {
      return jsonResponse({ error: "NOT_FOUND" }, 404, cors);
    }

    if (request.method !== "POST") {
      return jsonResponse(
        { error: "METHOD_NOT_ALLOWED", expected: "POST" },
        405,
        { ...cors, Allow: "POST, OPTIONS" }
      );
    }

    // Fail closed if required secrets are missing.
    if (!env.AGORA_APP_ID || !env.AGORA_APP_CERTIFICATE || !env.FIREBASE_PROJECT_ID) {
      return jsonResponse({ error: "SERVER_MISCONFIGURED" }, 503, cors);
    }

    // Require Firebase Auth ID Token.
    const authHeader = request.headers.get("Authorization") || "";
    const match = authHeader.match(/^Bearer\s+(.+)$/i);
    if (!match) {
      return jsonResponse({ error: "UNAUTHENTICATED" }, 401, cors);
    }
    const verifiedUser = await verifyFirebaseIdToken(match[1].trim(), env.FIREBASE_PROJECT_ID);
    if (!verifiedUser) {
      return jsonResponse({ error: "UNAUTHENTICATED" }, 401, cors);
    }

    // Exclusive admin protection: jlns-admin is prohibited from calls.
    if (
      verifiedUser.uid === "O1MrBd5ctxecoX97JUuzkwgQjrX2" ||
      (verifiedUser.email || "").toLowerCase() === "daiaareziouk86@gmail.com"
    ) {
      return jsonResponse({ error: "ADMIN_PROTECTED_NO_CALL" }, 403, cors);
    }

    let payload: { channelName?: unknown; uid?: unknown; role?: unknown };
    try {
      payload = (await request.json()) as { channelName?: unknown; uid?: unknown; role?: unknown };
    } catch {
      return jsonResponse({ error: "INVALID_JSON" }, 400, cors);
    }

    const channelName = String(payload.channelName || "").trim();
    if (!CHANNEL_REGEX.test(channelName)) {
      return jsonResponse({ error: "INVALID_CHANNEL_NAME" }, 400, cors);
    }

    const parsedUid = Number(payload.uid ?? 0);
    if (!Number.isInteger(parsedUid) || parsedUid < 0 || parsedUid > 0xffffffff) {
      return jsonResponse({ error: "INVALID_UID" }, 400, cors);
    }

    const roleRaw = String(payload.role || "publisher").toLowerCase();
    const role: "publisher" | "subscriber" = roleRaw === "subscriber" ? "subscriber" : "publisher";

    try {
      const result = await buildAgoraRtcToken007({
        appId: env.AGORA_APP_ID,
        appCertificate: env.AGORA_APP_CERTIFICATE,
        channelName,
        uid: parsedUid,
        role,
        expireSeconds: TOKEN_TTL_SECONDS,
      });

      return jsonResponse(
        {
          token: result.token,
          channelName,
          uid: parsedUid,
          role,
          expiresIn: result.expireSeconds,
          issuedAt: result.issueTs,
        },
        200,
        cors
      );
    } catch {
      return jsonResponse({ error: "TOKEN_GENERATION_FAILED" }, 500, cors);
    }
  },
};
