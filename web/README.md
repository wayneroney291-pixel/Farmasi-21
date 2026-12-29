# FARMASI 21 — Panduan Publikasi PWA (Gratis & HTTPS)

Folder `/web` ini adalah versi **Progressive Web App (PWA)** terpisah dari proyek Android Kotlin. Seluruh proyek Android lama, database Cloud Firestore, transaksi, aturan keamanan, dan 12 rekening tetap aman dan tidak berubah.

## 1. Hubungkan Konfigurasi Web App Firebase (1x saja)
1. Buka **Firebase Console** → pilih proyek **`gen-lang-client-0711471267`**.
2. Masuk ke **Project Settings → Your apps → Add app → Web (`</>`)**.
3. Beri nama `FARMASI 21 Web` lalu klik **Register app**.
4. Salin nilai **`apiKey`** dan **`appId`** ke file `web/firebase-config.js`.
   (`authDomain`, `projectId`, `storageBucket`, `messagingSenderId`, dan `FIRESTORE_DATABASE_ID` sudah terisi otomatis ke database FARMASI 21 yang sama.)

## 2. Publikasikan ke Hosting HTTPS Gratis
Anda dapat menggunakan salah satu layanan gratis berikut (otomatis mendapat URL **HTTPS**):

### Opsi A — Firebase Hosting (Gratis / Spark Plan)
1. Pasang Firebase CLI (`npm install -g firebase-tools`) lalu jalankan `firebase login`.
2. Di folder `web/`, buat `firebase.json` khusus hosting (jangan mengubah `firebase.json` root milik Android):
   ```json
   {
     "hosting": {
       "public": ".",
       "ignore": ["firebase.json", "**/.*", "README.md"]
     }
   }
   ```
3. Jalankan `firebase deploy --only hosting --project gen-lang-client-0711471267`.
4. Firebase akan memberikan URL HTTPS resmi (`https://<project>.web.app`).

### Opsi B — Netlify / Cloudflare Pages / Vercel (Gratis, Tanpa Terminal)
1. Unggah isi folder `web/` ke **Netlify Drop** (`https://app.netlify.com/drop`) atau hubungkan folder `web/` ke **Cloudflare Pages** / **Vercel**.
2. Layanan otomatis memberikan URL **HTTPS** publik.

## 3. Izinkan Login Google pada Domain HTTPS
1. Buka **Firebase Console → Authentication → Settings → Authorized domains**.
2. Klik **Add domain**, lalu masukkan domain HTTPS publik Anda (tanpa `https://`).

## 4. Pasang di HP Android (Google Chrome)
1. Buka URL HTTPS publik tersebut di **Google Chrome** pada HP Android.
2. Tekan tombol **Instal di HP Android / Instal PWA** yang muncul, atau tekan ikon menu **⋮** (kanan atas) → **Instal aplikasi / Tambahkan ke layar utama**.
3. Ikon **FARMASI 21** muncul di layar utama dan terbuka dalam mode **standalone** (tanpa address bar browser).
4. Login dengan Google:
   - Akun **`bang.tayim01@gmail.com`** langsung aktif sebagai **OWNER**.
   - Akun Google operator baru otomatis berstatus **Menunggu Persetujuan** hingga disetujui oleh **OWNER** di menu **Pengguna & Audit**.
