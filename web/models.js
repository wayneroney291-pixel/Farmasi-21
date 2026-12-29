export const ACCOUNTS_CATALOG = [
  { id: "kas_tunai", code: "KAS_TUNAI", name: "Kas Tunai", category: "CASH", color: "#0B1F44", sortOrder: 0 },
  { id: "bsi", code: "BSI", name: "BSI", category: "BANK", color: "#00A39D", sortOrder: 1 },
  { id: "dana", code: "DANA", name: "DANA", category: "EWALLET", color: "#118EEA", sortOrder: 2 },
  { id: "gopay", code: "GOPAY", name: "GoPay", category: "EWALLET", color: "#00AED6", sortOrder: 3 },
  { id: "ovo", code: "OVO", name: "OVO", category: "EWALLET", color: "#4C3494", sortOrder: 4 },
  { id: "shopeepay", code: "SHOPEEPAY", name: "ShopeePay", category: "EWALLET", color: "#EE4D2D", sortOrder: 5 },
  { id: "krom", code: "KROM", name: "Krom", category: "BANK", color: "#2563EB", sortOrder: 6 },
  { id: "mps", code: "MPS", name: "MPS", category: "AGEN", color: "#7C3AED", sortOrder: 7 },
  { id: "cps", code: "CPS", name: "CPS", category: "AGEN", color: "#0F766E", sortOrder: 8 },
  { id: "buku_agen", code: "BUKU_AGEN", name: "Buku Agen", category: "AGEN", color: "#1D4ED8", sortOrder: 9 },
  { id: "digipos", code: "DIGIPOS", name: "DigiPos", category: "AGEN", color: "#DC2626", sortOrder: 10 },
  { id: "seabank", code: "SEABANK", name: "SeaBank", category: "BANK", color: "#F97316", sortOrder: 11 }
];

export const ACCOUNT_MAP = Object.fromEntries(ACCOUNTS_CATALOG.map((a) => [a.id, a]));

export const TRANSACTION_TYPES = [
  { value: "TRANSFER_BANK", label: "Transfer Bank" },
  { value: "TRANSFER_EWALLET", label: "Transfer E-Wallet" },
  { value: "TARIK_TUNAI", label: "Tarik Tunai" },
  { value: "SETOR_TUNAI", label: "Setor Tunai" },
  { value: "PEMBAYARAN_LAINNYA", label: "Pembayaran Lainnya" }
];

export const TX_TYPE_LABEL = Object.fromEntries(TRANSACTION_TYPES.map((t) => [t.value, t.label]));

export const STATUS_LABEL = {
  BERHASIL: "Berhasil",
  PENDING: "Pending",
  DIBATALKAN: "Dibatalkan"
};

export const MOVEMENT_LABEL = {
  TX_IN: "Masuk Transaksi",
  TX_OUT: "Keluar Transaksi",
  TX_REVERSAL_IN: "Balik Masuk",
  TX_REVERSAL_OUT: "Balik Keluar",
  TOPUP: "Tambah Saldo",
  WITHDRAWAL: "Kurang Saldo",
  TRANSFER_IN: "Pindah Masuk",
  TRANSFER_OUT: "Pindah Keluar",
  CORRECTION: "Koreksi Saldo"
};

export function categoryLabel(cat) {
  if (cat === "BANK") return "Bank";
  if (cat === "EWALLET") return "E-Wallet";
  if (cat === "AGEN") return "Layanan Agen";
  return "Kas Tunai";
}

export function approvalStatusOf(profile) {
  if (!profile) return "PENDING";
  if (profile.approvalStatus === "PENDING" || profile.approvalStatus === "APPROVED" || profile.approvalStatus === "DISABLED") {
    return profile.approvalStatus;
  }
  return profile.active ? "APPROVED" : "DISABLED";
}

export function formatRp(num) {
  const n = Math.round(Number(num) || 0);
  const abs = Math.abs(n).toString().replace(/\B(?=(\d{3})+(?!\d))/g, ".");
  return (n < 0 ? "-Rp " : "Rp ") + abs;
}

export function wibParts(ms = Date.now()) {
  const d = new Date(ms);
  const fmt = new Intl.DateTimeFormat("en-CA", {
    timeZone: "Asia/Jakarta",
    year: "numeric",
    month: "2-digit",
    day: "2-digit",
    hour: "2-digit",
    minute: "2-digit",
    second: "2-digit",
    hour12: false
  });
  const map = Object.fromEntries(fmt.formatToParts(d).map((p) => [p.type, p.value]));
  return map;
}

export function todayDateKeyWib(ms = Date.now()) {
  const p = wibParts(ms);
  return `${p.year}-${p.month}-${p.day}`;
}

export function monthKeyWib(ms = Date.now()) {
  const p = wibParts(ms);
  return `${p.year}-${p.month}`;
}

export function lastNDaysKeys(n = 7) {
  const out = [];
  const now = Date.now();
  for (let i = n - 1; i >= 0; i--) {
    out.push(todayDateKeyWib(now - i * 86400000));
  }
  return out;
}

export function formatDateTimeWib(ms) {
  if (!ms) return "-";
  const p = wibParts(ms);
  return `${p.day}/${p.month}/${p.year} ${p.hour}:${p.minute} WIB`;
}

export function timestampToMillis(ts, fallback = 0) {
  if (!ts) return fallback;
  if (typeof ts.toMillis === "function") return ts.toMillis();
  if (typeof ts.seconds === "number") return ts.seconds * 1000;
  return fallback;
}

export function generateTxNumber(todayCount = 0) {
  const p = wibParts();
  const seq = String(todayCount + 1).padStart(4, "0");
  const rand = String(Math.floor(Math.random() * 90 + 10));
  return `F21-${p.year}${p.month}${p.day}-${seq}${rand}`;
}

export function randomId(prefix = "id") {
  const rnd = crypto.randomUUID ? crypto.randomUUID().replace(/-/g, "").slice(0, 12) : Math.random().toString(36).slice(2, 14);
  return `${prefix}_${rnd}`;
}

export function sanitizeId(raw) {
  return String(raw).replace(/[^a-zA-Z0-9_-]/g, "_").slice(0, 120);
}

export function normalizePhoneWa(raw) {
  const digits = String(raw || "").replace(/\D/g, "");
  if (!digits) return "";
  if (digits.startsWith("0")) return "62" + digits.slice(1);
  if (digits.startsWith("62")) return digits;
  return "62" + digits;
}

export function buildReceiptText(tx, settings) {
  const biz = settings?.businessName || "FARMASI 21";
  const sub = settings?.businessSubtitle || "Jasa Transfer Uang & Tarik Tunai";
  const lines = [
    `*${biz}*`,
    sub,
    settings?.address ? settings.address : null,
    settings?.phone ? `HP: ${settings.phone}` : null,
    "--------------------------------",
    `No. Transaksi : ${tx.txNumber}`,
    `Tanggal       : ${formatDateTimeWib(tx.txEpochMillis)}`,
    `Pelanggan     : ${tx.customerName}`,
    tx.customerPhone ? `No. HP        : ${tx.customerPhone}` : null,
    `Jenis         : ${TX_TYPE_LABEL[tx.type] || tx.type}`,
    `Sumber        : ${tx.sourceAccountName}`,
    `Tujuan        : ${tx.destAccountName}`,
    `Nominal       : ${formatRp(tx.nominal)}`,
    `Biaya Admin   : ${formatRp(tx.adminFee)}`,
    `*Total Bayar  : ${formatRp(tx.totalPayment)}*`,
    `Status        : ${STATUS_LABEL[tx.status] || tx.status}`,
    `Operator      : ${tx.operatorName}`,
    tx.notes ? `Catatan       : ${tx.notes}` : null,
    "--------------------------------",
    settings?.receiptFooter || "Terima kasih telah bertransaksi di FARMASI 21."
  ];
  return lines.filter(Boolean).join("\n");
}

/**
 * Safe DOM element builder — always sets text via textContent to prevent XSS.
 */
export function el(tag, attrs = {}, ...children) {
  const node = document.createElement(tag);
  for (const [k, v] of Object.entries(attrs || {})) {
    if (v === null || v === undefined || v === false) continue;
    if (k === "class") node.className = v;
    else if (k === "style") node.style.cssText = v;
    else if (k.startsWith("on") && typeof v === "function") node.addEventListener(k.slice(2).toLowerCase(), v);
    else if (k === "checked" || k === "disabled" || k === "selected") node[k] = Boolean(v);
    else node.setAttribute(k, String(v));
  }
  for (const ch of children.flat()) {
    if (ch === null || ch === undefined || ch === false) continue;
    node.appendChild(ch instanceof Node ? ch : document.createTextNode(String(ch)));
  }
  return node;
}
