/**
 * Konfigurasi Firebase Web App untuk FARMASI 21 PWA.
 *
 * Proyek & Database Firestore di bawah ini sudah mengarah ke backend
 * FARMASI 21 yang SAMA dengan aplikasi Android sehingga seluruh data
 * transaksi, 12 rekening, pengguna, dan saldo tetap sinkron real-time.
 *
 * Sebelum mempublikasikan folder /web ke hosting HTTPS:
 * 1. Buka Firebase Console -> Project Settings -> Your apps -> Add app (Web).
 * 2. Salin nilai apiKey dan appId dari konfigurasi Web App ke bawah ini.
 * 3. Tambahkan domain HTTPS hosting Anda ke Firebase Authentication ->
 *    Settings -> Authorized domains.
 */
export const FIREBASE_CONFIG = {
  apiKey: "", // Isi dari Firebase Console (Web App Config -> apiKey)
  authDomain: "gen-lang-client-0711471267.firebaseapp.com",
  projectId: "gen-lang-client-0711471267",
  storageBucket: "gen-lang-client-0711471267.firebasestorage.app",
  messagingSenderId: "14636410513",
  appId: "" // Isi dari Firebase Console (Web App Config -> appId)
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
