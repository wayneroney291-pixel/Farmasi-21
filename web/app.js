import { isFirebaseWebConfigured } from "./firebase-config.js";
import {
  initFirebase,
  watchAuth,
  handleRedirectSignIn,
  signInWithGoogle,
  logoutUser,
  ensureUserProfileAndBootstrap,
  ensureDefaultAccountsAndSettings,
  subscribeProfile,
  subscribeSharedData,
  saveTransaction,
  updateTransactionStatus,
  deleteTransactionPermanently,
  adjustAccountBalance,
  transferBetweenAccounts,
  updateUserAccess,
  updateSettings
} from "./db.js";
import {
  ACCOUNTS_CATALOG,
  TX_TYPE_LABEL,
  STATUS_LABEL,
  approvalStatusOf,
  formatRp,
  formatDateTimeWib,
  generateTxNumber,
  randomId,
  normalizePhoneWa,
  buildReceiptText,
  el
} from "./models.js";
import {
  renderDashboard,
  renderNewTransaction,
  renderHistory,
  renderBalanceManagement,
  renderReports,
  renderUsersAndAudit,
  renderSettings
} from "./views.js";

const NAV_ITEMS = [
  { id: "dashboard", label: "Beranda", icon: "⌂" },
  { id: "history", label: "Riwayat", icon: "▤" },
  { id: "newtx", label: "Transaksi", icon: "+" },
  { id: "balance", label: "Saldo", icon: "◈" },
  { id: "reports", label: "Laporan", icon: "◔" }
];
const EXTRA_NAV = [
  { id: "users", label: "Pengguna & Audit", icon: "◎" },
  { id: "settings", label: "Pengaturan", icon: "⚙" }
];

const state = {
  ready: false,
  configured: isFirebaseWebConfigured(),
  user: null,
  profile: null,
  isOwner: false,
  accounts: [],
  transactions: [],
  movements: [],
  users: [],
  auditLogs: [],
  settings: null,
  route: "dashboard",
  balanceFilter: "",
  reportPeriod: "DAILY",
  historyFilter: { search: "", date: "", type: "", status: "", operator: "" },
  busy: false,
  installEvent: null,
  form: createEmptyForm()
};

let unsubProfile = null;
let unsubShared = null;
let sharedActiveKey = null;

function createEmptyForm(defaultFee = 5000) {
  return {
    idempotencyKey: randomId("f21"),
    txNumber: generateTxNumber(state?.transactions?.length || 0),
    customerName: "",
    customerPhone: "",
    type: "TRANSFER_BANK",
    sourceAccountId: "kas_tunai",
    destAccountId: "bsi",
    nominal: "",
    adminFee: String(defaultFee),
    notes: "",
    status: "BERHASIL"
  };
}

function toast(msg, kind = "ok") {
  const root = document.getElementById("toast-root");
  root.replaceChildren(el("div", { class: `toast ${kind}` }, msg));
  clearTimeout(toast._t);
  toast._t = setTimeout(() => root.replaceChildren(), 3400);
}

function closeModal() {
  document.getElementById("modal-root").replaceChildren();
}

function openModal(title, bodyNode) {
  const root = document.getElementById("modal-root");
  const backdrop = el("div", {
    class: "modal-backdrop",
    onclick: (e) => { if (e.target === backdrop) closeModal(); }
  },
    el("div", { class: "modal" },
      el("div", { class: "section-head" },
        el("h3", {}, title),
        el("button", { class: "btn btn-outline btn-sm", onclick: closeModal }, "Tutup")
      ),
      bodyNode
    )
  );
  root.replaceChildren(backdrop);
}

function openReceiptModal(tx) {
  const paperMm = state.settings?.printerPaperSize === "80" ? "80mm" : "58mm";
  const receiptNode = el("div", { class: "receipt-box" },
    el("div", { class: "rc-center" }, el("strong", {}, state.settings?.businessName || "FARMASI 21")),
    el("div", { class: "rc-center" }, state.settings?.businessSubtitle || "Jasa Transfer Uang & Tarik Tunai"),
    state.settings?.address ? el("div", { class: "rc-center" }, state.settings.address) : null,
    el("hr"),
    el("div", { class: "rc-row" }, el("span", {}, "No. Tx"), el("span", {}, tx.txNumber)),
    el("div", { class: "rc-row" }, el("span", {}, "Tanggal"), el("span", {}, formatDateTimeWib(tx.txEpochMillis))),
    el("div", { class: "rc-row" }, el("span", {}, "Pelanggan"), el("span", {}, tx.customerName)),
    el("div", { class: "rc-row" }, el("span", {}, "Jenis"), el("span", {}, TX_TYPE_LABEL[tx.type] || tx.type)),
    el("div", { class: "rc-row" }, el("span", {}, "Sumber"), el("span", {}, tx.sourceAccountName)),
    el("div", { class: "rc-row" }, el("span", {}, "Tujuan"), el("span", {}, tx.destAccountName)),
    el("div", { class: "rc-row" }, el("span", {}, "Nominal"), el("span", {}, formatRp(tx.nominal))),
    el("div", { class: "rc-row" }, el("span", {}, "Admin"), el("span", {}, formatRp(tx.adminFee))),
    el("hr"),
    el("div", { class: "rc-row" }, el("strong", {}, "TOTAL"), el("strong", {}, formatRp(tx.totalPayment))),
    el("div", { class: "rc-row" }, el("span", {}, "Status"), el("span", {}, STATUS_LABEL[tx.status] || tx.status)),
    el("div", { class: "rc-row" }, el("span", {}, "Operator"), el("span", {}, tx.operatorName)),
    tx.notes ? el("div", { style: "margin-top:6px" }, `Catatan: ${tx.notes}`) : null,
    el("hr"),
    el("div", { class: "rc-center" }, state.settings?.receiptFooter || "Terima kasih telah bertransaksi di FARMASI 21.")
  );

  const waUrl = () => {
    const phone = normalizePhoneWa(tx.customerPhone);
    const text = encodeURIComponent(buildReceiptText(tx, state.settings));
    return phone ? `https://wa.me/${phone}?text=${text}` : `https://wa.me/?text=${text}`;
  };

  const canMarkSuccess = tx.status === "PENDING" && (state.isOwner || tx.operatorUid === state.user?.uid);
  const canCancel = tx.status !== "DIBATALKAN" && (state.isOwner || (tx.status === "PENDING" && tx.operatorUid === state.user?.uid));

  const body = el("div", { style: "display:flex;flex-direction:column;gap:10px" },
    receiptNode,
    el("div", { style: "display:grid;grid-template-columns:1fr 1fr;gap:8px" },
      el("button", {
        class: "btn btn-primary btn-sm",
        onclick: () => {
          const printArea = document.getElementById("print-area");
          printArea.style.setProperty("--print-width", paperMm);
          printArea.replaceChildren(receiptNode.cloneNode(true));
          window.print();
        }
      }, `Cetak Struk (${paperMm})`),
      el("a", {
        class: "btn btn-wa btn-sm",
        href: waUrl(),
        target: "_blank",
        rel: "noopener noreferrer",
        style: "text-decoration:none"
      }, "Kirim WhatsApp")
    ),
    canMarkSuccess ? el("button", {
      class: "btn btn-success btn-sm",
      onclick: async () => {
        try {
          await updateTransactionStatus(tx, "BERHASIL", "Diselesaikan oleh kasir", state.profile);
          toast("Transaksi berhasil diselesaikan.");
          closeModal();
        } catch (e) { toast(e.message, "err"); }
      }
    }, "Tandai Berhasil") : null,
    canCancel ? el("button", {
      class: "btn btn-outline-danger btn-sm",
      onclick: async () => {
        const reason = prompt("Masukkan alasan pembatalan:");
        if (!reason) return;
        try {
          await updateTransactionStatus(tx, "DIBATALKAN", reason, state.profile);
          toast("Transaksi dibatalkan.");
          closeModal();
        } catch (e) { toast(e.message, "err"); }
      }
    }, "Batalkan Transaksi") : null,
    state.isOwner ? el("button", {
      class: "btn btn-danger btn-sm",
      onclick: async () => {
        const reason = prompt("Hapus PERMANEN transaksi ini? Masukkan alasan audit:");
        if (!reason) return;
        try {
          await deleteTransactionPermanently(tx, reason, state.profile);
          toast("Transaksi dihapus permanen.");
          closeModal();
        } catch (e) { toast(e.message, "err"); }
      }
    }, "Hapus Permanen (OWNER)") : null
  );

  openModal("Bukti & Detail Transaksi", body);
}

function openAdjustModal(movementType) {
  const isAdd = movementType === "TOPUP";
  const form = el("form", {
    class: "form-grid",
    onsubmit: async (e) => {
      e.preventDefault();
      const fd = new FormData(e.target);
      try {
        await adjustAccountBalance(fd.get("accountId"), movementType, fd.get("amount"), fd.get("reason"), fd.get("notes"), state.profile);
        toast(`Saldo berhasil ${isAdd ? "ditambahkan" : "dikurangi"}.`);
        closeModal();
      } catch (err) { toast(err.message, "err"); }
    }
  },
    el("div", { class: "field" }, el("label", {}, "Pilih Rekening"),
      el("select", { name: "accountId", required: true }, ACCOUNTS_CATALOG.map((a) => el("option", { value: a.id }, a.name)))
    ),
    el("div", { class: "field" }, el("label", {}, "Nominal (Rp)"), el("input", { name: "amount", type: "number", min: "1", required: true })),
    el("div", { class: "field" }, el("label", {}, "Alasan *"), el("input", { name: "reason", type: "text", required: true, placeholder: isAdd ? "Tambah modal" : "Penarikan modal" })),
    el("div", { class: "field" }, el("label", {}, "Catatan"), el("textarea", { name: "notes" })),
    el("button", { type: "submit", class: `btn ${isAdd ? "btn-primary" : "btn-danger"} btn-full` }, isAdd ? "Simpan Penambahan" : "Simpan Pengurangan")
  );
  openModal(isAdd ? "Tambah Saldo Rekening" : "Kurangi Saldo Rekening", form);
}

function openTransferModal() {
  const form = el("form", {
    class: "form-grid",
    onsubmit: async (e) => {
      e.preventDefault();
      const fd = new FormData(e.target);
      try {
        await transferBetweenAccounts(fd.get("fromId"), fd.get("toId"), fd.get("amount"), fd.get("reason"), state.profile);
        toast("Pemindahan saldo berhasil.");
        closeModal();
      } catch (err) { toast(err.message, "err"); }
    }
  },
    el("div", { class: "field" }, el("label", {}, "Dari Rekening"),
      el("select", { name: "fromId" }, ACCOUNTS_CATALOG.map((a) => el("option", { value: a.id }, a.name)))
    ),
    el("div", { class: "field" }, el("label", {}, "Ke Rekening"),
      el("select", { name: "toId" }, ACCOUNTS_CATALOG.map((a, i) => el("option", { value: a.id, selected: i === 1 }, a.name)))
    ),
    el("div", { class: "field" }, el("label", {}, "Nominal (Rp)"), el("input", { name: "amount", type: "number", min: "1", required: true })),
    el("div", { class: "field" }, el("label", {}, "Catatan / Alasan"), el("input", { name: "reason", value: "Pemindahan saldo antar rekening" })),
    el("button", { type: "submit", class: "btn btn-primary btn-full" }, "Pindahkan Saldo")
  );
  openModal("Pindah Saldo Antar Rekening", form);
}

function exportCsv(rows, period) {
  const header = ["No Transaksi", "Tanggal", "Pelanggan", "No HP", "Jenis", "Sumber", "Tujuan", "Nominal", "Admin", "Total", "Status", "Operator", "Catatan"];
  const lines = [header.join(",")].concat(
    rows.map((t) => [
      t.txNumber, t.dateKey, t.customerName, t.customerPhone || "",
      TX_TYPE_LABEL[t.type] || t.type, t.sourceAccountName, t.destAccountName,
      t.nominal, t.adminFee, t.totalPayment, t.status, t.operatorName, t.notes || ""
    ].map((v) => `"${String(v).replace(/"/g, '""')}"`).join(","))
  );
  const blob = new Blob(["\uFEFF" + lines.join("\n")], { type: "text/csv;charset=utf-8;" });
  const a = document.createElement("a");
  a.href = URL.createObjectURL(blob);
  a.download = `FARMASI21_Laporan_${period}_${new Date().toISOString().slice(0, 10)}.csv`;
  a.click();
  toast("File laporan CSV (Excel) berhasil diunduh.");
}

function downloadBackupJson() {
  const payload = {
    exportedAt: new Date().toISOString(),
    app: "FARMASI 21",
    accounts: state.accounts,
    transactions: state.transactions,
    balance_movements: state.movements,
    settings: state.settings
  };
  const blob = new Blob([JSON.stringify(payload, null, 2)], { type: "application/json" });
  const a = document.createElement("a");
  a.href = URL.createObjectURL(blob);
  a.download = `FARMASI21_Backup_${new Date().toISOString().slice(0, 10)}.json`;
  a.click();
  toast("Cadangan JSON berhasil diunduh.");
}

const actions = {
  onNavigate(r) {
    state.route = r;
    if (r === "newtx" && !state.form.customerName && !state.form.nominal) {
      state.form = createEmptyForm(state.settings?.defaultAdminFee ?? 5000);
    }
    render();
    window.scrollTo(0, 0);
  },
  onOpenAccountMovements(id) {
    state.balanceFilter = id;
    state.route = "balance";
    render();
  },
  onFilterBalanceAccount(id) {
    state.balanceFilter = id;
    render();
  },
  onFormChange(key, value) {
    state.form[key] = value;
    if (key === "nominal" || key === "adminFee") {
      const total = Math.max(0, Number(state.form.nominal || 0)) + Math.max(0, Number(state.form.adminFee || 0));
      const elTot = document.getElementById("live-total-display");
      if (elTot) elTot.textContent = `Total Pembayaran: ${formatRp(total)}`;
    }
  },
  async onSaveTransaction() {
    if (state.busy) return;
    state.busy = true;
    render();
    try {
      const saved = await saveTransaction(state.form, state.profile);
      toast(saved.duplicate ? "Transaksi sudah tersimpan sebelumnya." : "Transaksi berhasil disimpan.");
      state.form = createEmptyForm(state.settings?.defaultAdminFee ?? 5000);
      state.route = "dashboard";
      openReceiptModal(saved);
    } catch (e) {
      toast(e.message || "Gagal menyimpan transaksi.", "err");
    } finally {
      state.busy = false;
      render();
    }
  },
  onHistoryFilter(k, v) {
    state.historyFilter[k] = v;
    render();
  },
  onSelectTx: openReceiptModal,
  onOpenAdjust: openAdjustModal,
  onOpenTransfer: openTransferModal,
  onReportPeriod(p) { state.reportPeriod = p; render(); },
  onExportCsv: exportCsv,
  onDownloadBackup: downloadBackupJson,
  async onInitAccounts() {
    try {
      await ensureDefaultAccountsAndSettings(state.user.uid);
      toast("Seluruh 12 rekening bersama berhasil diaktifkan.");
    } catch (e) { toast(e.message, "err"); }
  },
  async onUpdateUser(user, role, active) {
    try {
      await updateUserAccess(user, role, active, state.profile);
      toast(`Status ${user.displayName} berhasil diperbarui.`);
    } catch (e) { toast(e.message, "err"); }
  },
  async onSaveSettings(patch) {
    try {
      await updateSettings(patch, state.profile);
      toast("Pengaturan usaha berhasil disimpan.");
    } catch (e) { toast(e.message, "err"); }
  },
  async onSignOut() {
    stopListeners();
    await logoutUser();
    state.profile = null;
    state.isOwner = false;
    state.accounts = [];
    state.transactions = [];
    state.movements = [];
    state.users = [];
    state.auditLogs = [];
    render();
  },
  async onInstallPwa() {
    if (!state.installEvent) return;
    state.installEvent.prompt();
    await state.installEvent.userChoice;
    state.installEvent = null;
    render();
  }
};

function renderSetupScreen() {
  return el("div", { class: "center-screen" },
    el("div", { class: "auth-card" },
      el("img", { class: "brand-icon", src: "./icons/icon-192.png", alt: "FARMASI 21" }),
      el("h1", {}, "FARMASI 21 PWA"),
      el("p", {}, "Konfigurasi Web App Firebase belum diisi. Buka file firebase-config.js lalu masukkan apiKey dan appId dari Firebase Console (Project Settings → Your apps → Web App) untuk terhubung ke database bersama FARMASI 21."),
      el("div", { class: "banner banner-info", style: "text-align:left;font-size:12px" },
        el("span", {}, "Proyek Firebase dan ID database Firestore sudah diarahkan ke database yang sama dengan aplikasi Android — tidak ada data dummy atau reset database.")
      )
    )
  );
}

function renderLoginScreen() {
  return el("div", { class: "center-screen" },
    el("div", { class: "auth-card" },
      el("img", { class: "brand-icon", src: "./icons/icon-192.png", alt: "FARMASI 21" }),
      el("h1", {}, "FARMASI 21"),
      el("p", {}, "Aplikasi Kasir Jasa Transfer Antarbank, E-Wallet, dan Tarik Tunai — 12 Rekening Bersama Real-Time."),
      el("button", {
        class: "btn btn-primary btn-full",
        onclick: async () => {
          try { await signInWithGoogle(); }
          catch (e) { toast(e.message || "Login Google gagal.", "err"); }
        }
      }, "Masuk dengan Google"),
      state.installEvent ? el("button", {
        class: "btn btn-outline btn-full", style: "margin-top:10px",
        onclick: actions.onInstallPwa
      }, "Instal di HP Android") : null,
      el("p", { style: "font-size:12px;margin:14px 0 0" }, "Akun operator baru wajib menunggu persetujuan OWNER sebelum dapat mengakses transaksi dan saldo.")
    )
  );
}

function renderPendingOrDisabledScreen() {
  const st = approvalStatusOf(state.profile);
  const isPending = st === "PENDING";
  return el("div", { class: "center-screen" },
    el("div", { class: "auth-card" },
      el("div", { class: `status-circle ${isPending ? "pending" : "disabled"}` }, isPending ? "⏳" : "⊘"),
      el("h1", { style: "font-size:21px" }, isPending ? "Menunggu Persetujuan OWNER" : "Akses Akun Dinonaktifkan"),
      el("p", {}, isPending
        ? "Akun Google Anda telah terdaftar sebagai calon OPERATOR, tetapi belum dapat mengakses transaksi atau saldo 12 rekening sampai disetujui oleh OWNER."
        : "Akses akun Anda sedang dinonaktifkan oleh OWNER. Hubungi pemilik usaha untuk mengaktifkan kembali akses."),
      el("div", { class: "banner banner-info", style: "margin-bottom:14px;text-align:left" },
        el("div", {},
          el("strong", {}, state.profile?.displayName || "Operator"),
          el("div", { style: "font-size:12px;color:var(--slate-500)" }, state.profile?.email || "")
        ),
        el("span", { class: `badge ${isPending ? "badge-pending" : "badge-cancel"}` }, isPending ? "Menunggu" : "Nonaktif")
      ),
      isPending ? el("p", { style: "color:var(--emerald-700);font-size:12px;margin-top:0" }, "Halaman ini terbuka otomatis begitu OWNER menyetujui akun Anda.") : null,
      el("button", { class: "btn btn-outline-danger btn-full", onclick: actions.onSignOut }, "Keluar Akun")
    )
  );
}

function renderAppShell() {
  const titles = {
    dashboard: ["FARMASI 21", "Dashboard Kasir & 12 Rekening"],
    history: ["Riwayat Transaksi", "Cari & filter seluruh transaksi"],
    newtx: ["Transaksi Baru", "Catat transfer, tarik & setor tunai"],
    balance: ["Manajemen Saldo", "Saldo awal, mutasi & pindah saldo"],
    reports: ["Laporan Keuangan", "Harian, bulanan, tahunan & ekspor"],
    users: ["Pengguna & Audit", "Persetujuan operator & log aktivitas"],
    settings: ["Pengaturan", "Identitas usaha, struk & akun"]
  };
  const [tMain, tSub] = titles[state.route] || titles.dashboard;
  const pendingCount = state.users.filter((u) => approvalStatusOf(u) === "PENDING").length;

  let body;
  if (state.route === "dashboard") body = renderDashboard(state, actions);
  else if (state.route === "newtx") body = renderNewTransaction(state, state.form, actions);
  else if (state.route === "history") body = renderHistory(state, state.historyFilter, actions);
  else if (state.route === "balance") body = renderBalanceManagement(state, state.balanceFilter, actions);
  else if (state.route === "reports") body = renderReports(state, state.reportPeriod, actions);
  else if (state.route === "users") body = renderUsersAndAudit(state, actions);
  else body = renderSettings(state, actions);

  return el("div", { class: "app-shell" },
    el("aside", { class: "sidebar" },
      el("div", { class: "sidebar-brand" },
        el("img", { src: "./icons/icon-192.png", alt: "FARMASI 21" }),
        el("div", {}, el("strong", {}, "FARMASI 21"), el("span", {}, state.isOwner ? "OWNER" : "OPERATOR"))
      ),
      [...NAV_ITEMS, ...EXTRA_NAV].map((n) =>
        el("button", {
          class: `side-btn ${state.route === n.id ? "active" : ""}`,
          onclick: () => actions.onNavigate(n.id)
        }, `${n.icon}  ${n.label}${n.id === "users" && pendingCount > 0 ? ` (${pendingCount})` : ""}`)
      )
    ),
    el("div", { class: "main-area" },
      el("header", { class: "topbar" },
        el("div", { class: "topbar-title" }, el("h2", {}, tMain), el("span", {}, tSub)),
        el("div", { class: "topbar-actions" },
          el("span", { class: `badge ${state.isOwner ? "badge-owner" : "badge-operator"}` }, state.isOwner ? "OWNER" : "OPERATOR"),
          el("button", { class: "btn btn-ghost-light btn-sm", onclick: () => actions.onNavigate("users"), title: "Pengguna & Audit" }, pendingCount > 0 ? `◎ ${pendingCount}` : "◎"),
          el("button", { class: "btn btn-ghost-light btn-sm", onclick: () => actions.onNavigate("settings"), title: "Pengaturan" }, "⚙")
        )
      ),
      el("main", { class: "content" }, body)
    ),
    el("nav", { class: "bottom-nav" },
      NAV_ITEMS.map((n) =>
        el("button", {
          class: `nav-btn ${state.route === n.id ? "active" : ""}`,
          onclick: () => actions.onNavigate(n.id)
        },
          el("span", { class: "ico-wrap" }, el("span", { class: "ico" }, n.icon)),
          el("span", {}, n.label)
        )
      )
    )
  );
}

function render() {
  const root = document.getElementById("root");
  if (!state.configured) {
    root.replaceChildren(renderSetupScreen());
    return;
  }
  if (!state.ready) {
    root.replaceChildren(el("div", { class: "center-screen" },
      el("div", { class: "auth-card" },
        el("img", { class: "brand-icon", src: "./icons/icon-192.png", alt: "FARMASI 21" }),
        el("h1", {}, "FARMASI 21"),
        el("p", {}, "Menyiapkan koneksi aman ke database...")
      )
    ));
    return;
  }
  if (!state.user) {
    root.replaceChildren(renderLoginScreen());
    return;
  }
  if (!state.profile || !state.profile.active) {
    root.replaceChildren(renderPendingOrDisabledScreen());
    return;
  }
  root.replaceChildren(renderAppShell());
}

function stopListeners() {
  if (unsubProfile) { unsubProfile(); unsubProfile = null; }
  if (unsubShared) { unsubShared(); unsubShared = null; sharedActiveKey = null; }
}

function syncSharedListeners() {
  if (!state.user || !state.profile?.active) {
    if (unsubShared) { unsubShared(); unsubShared = null; sharedActiveKey = null; }
    state.accounts = [];
    state.transactions = [];
    state.movements = [];
    state.users = [];
    state.auditLogs = [];
    return;
  }
  const key = `${state.user.uid}_${state.isOwner}`;
  if (sharedActiveKey === key) return;
  if (unsubShared) unsubShared();
  sharedActiveKey = key;

  unsubShared = subscribeSharedData(state.user.uid, state.isOwner, {
    onAccounts: (list) => { state.accounts = list; render(); },
    onTransactions: (list) => { state.transactions = list; render(); },
    onMovements: (list) => { state.movements = list; render(); },
    onSettings: (s) => { state.settings = s; render(); },
    onUsers: (list) => { state.users = list; render(); },
    onAuditLogs: (list) => { state.auditLogs = list; render(); },
    onError: (err) => { console.error("Firestore error:", err); toast(err?.message || "Akses ditolak oleh aturan keamanan.", "err"); }
  });
}

window.addEventListener("beforeinstallprompt", (e) => {
  e.preventDefault();
  state.installEvent = e;
  render();
});

if ("serviceWorker" in navigator) {
  window.addEventListener("load", () => {
    navigator.serviceWorker.register("./sw.js").catch((e) => console.warn("SW register:", e));
  });
}

async function boot() {
  if (!state.configured) {
    state.ready = true;
    render();
    return;
  }
  initFirebase();
  await handleRedirectSignIn();
  watchAuth(async (user) => {
    stopListeners();
    state.user = user;
    state.profile = null;
    state.isOwner = false;
    state.ready = false;
    render();

    if (!user) {
      state.ready = true;
      render();
      return;
    }
    try {
      const profile = await ensureUserProfileAndBootstrap(user);
      state.profile = profile;
      state.isOwner = Boolean(profile.active && profile.role === "OWNER");
      state.ready = true;
      syncSharedListeners();
      render();

      unsubProfile = subscribeProfile(
        user.uid,
        (live) => {
          state.profile = live;
          state.isOwner = Boolean(live?.active && live?.role === "OWNER");
          syncSharedListeners();
          render();
        },
        (err) => console.error("Profile listener:", err)
      );
    } catch (err) {
      state.ready = true;
      toast(err.message || "Gagal menyiapkan akun.", "err");
      render();
    }
  });
}

boot();
