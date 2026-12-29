/**
 * Konfigurasi Firebase FARMASI 21
 */
export const FIREBASE_CONFIG = {
  apiKey: "AIzaSyBPod4fr2D9CecjYNcuC1GCJRansdZMQBg",
  authDomain: "gen-lang-client-0711471267.firebaseapp.com",
  projectId: "gen-lang-client-0711471267",
  storageBucket: "gen-lang-client-0711471267.firebasestorage.app",
  messagingSenderId: "14636410513",
  appId: "1:14636410513:web:b65dec8770ee6032e74130"
};

export const FIRESTORE_DATABASE_ID =
  "ai-studio-android-farmasi2-b41c3e9d-f49f-4ecd-a567-60ff7b26ad51";

export const BOOTSTRAPPED_OWNER_EMAIL = "bang.tayim01@gmail.com";

export function isFirebaseWebConfigured() {
  return (
    Boolean(FIREBASE_CONFIG.apiKey && FIREBASE_CONFIG.apiKey.trim()) &&
    Boolean(FIREBASE_CONFIG.appId && FIREBASE_CONFIG.appId.trim()) &&
    Boolean(FIREBASE_CONFIG.projectId && FIREBASE_CONFIG.projectId.trim())
  );
}
