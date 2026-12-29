// JLNS Track — Web Firebase Configuration & Email/Password Auth Module
// Linked to the same Firebase project as Android (gen-lang-client-0530581886).
// SECURITY: Admin privileges (jlns-admin / daiaareziouk86@gmail.com) and all data access
// are enforced strictly on the server via /firestore.rules — never by client UI alone.

import { initializeApp, getApps, getApp } from "https://www.gstatic.com/firebasejs/11.6.1/firebase-app.js";
import { getAnalytics, isSupported as isAnalyticsSupported } from "https://www.gstatic.com/firebasejs/11.6.1/firebase-analytics.js";
import {
  getAuth,
  signInWithEmailAndPassword,
  createUserWithEmailAndPassword,
  sendEmailVerification,
  sendPasswordResetEmail,
  signOut,
  onAuthStateChanged
} from "https://www.gstatic.com/firebasejs/11.6.1/firebase-auth.js";

// Shared Firestore database ID used by JLNS Track Android & Rules
export const FIRESTORE_DATABASE_ID = "ai-studio-android-jlsntrac-f436a0a1-2ff8-4fe0-a50e-d37ee641f70a";

// Exclusive super-admin identity (authoritative check enforced server-side in firestore.rules)
export const JLNS_ADMIN_EMAIL = "daiaareziouk86@gmail.com";

export const firebaseConfig = {
  apiKey: "AIzaSyCJ42vct2hSoalYe-eBXsWaCjaSH4CLb8U",
  authDomain: "gen-lang-client-0530581886.firebaseapp.com",
  projectId: "gen-lang-client-0530581886",
  storageBucket: "gen-lang-client-0530581886.firebasestorage.app",
  messagingSenderId: "336773297146",
  appId: "1:336773297146:web:4d175a27381c980db66a43",
  measurementId: "G-ZGLQBZMK29"
};

// Initialize Firebase App safely (avoids duplicate-app error on hot reload)
export const app = getApps().length ? getApp() : initializeApp(firebaseConfig);

// Initialize Firebase Authentication (Email/Password provider must be enabled in Firebase Console)
export const auth = getAuth(app);

// Initialize Analytics only when supported by the current browser environment
export const analyticsPromise = isAnalyticsSupported()
  .then((supported) => (supported ? getAnalytics(app) : null))
  .catch(() => null);

// Email/Password Authentication helpers
export function signInWithEmail(email, password) {
  return signInWithEmailAndPassword(auth, email.trim(), password);
}

export async function signUpWithEmail(email, password) {
  const credential = await createUserWithEmailAndPassword(auth, email.trim(), password);
  if (credential.user && !credential.user.emailVerified) {
    await sendEmailVerification(credential.user);
  }
  return credential;
}

export function resendVerificationEmail() {
  if (!auth.currentUser) {
    return Promise.reject(new Error("NO_ACTIVE_USER"));
  }
  return sendEmailVerification(auth.currentUser);
}

export function requestPasswordReset(email) {
  return sendPasswordResetEmail(auth, email.trim());
}

export function signOutWeb() {
  return signOut(auth);
}

export function watchAuthState(callback) {
  return onAuthStateChanged(auth, callback);
}

// Client-side UI hint only — server-side rules remain the single source of truth
export function isJlnsAdminHint(user) {
  return Boolean(
    user &&
    user.emailVerified === true &&
    typeof user.email === "string" &&
    user.email.toLowerCase() === JLNS_ADMIN_EMAIL
  );
}
