import {
  ACCOUNTS_CATALOG,
  TRANSACTION_TYPES,
  TX_TYPE_LABEL,
  STATUS_LABEL,
  MOVEMENT_LABEL,
  categoryLabel,
  approvalStatusOf,
  formatRp,
  formatDateTimeWib,
  todayDateKeyWib,
  monthKeyWib,
  lastNDaysKeys,
  el
} from "./models.js";

function statusBadge(status) {
  const cls = status === "BERHASIL" ? "badge-ok" : status === "PENDING" ? "badge-pending" : "badge-cancel";
  return el("span", { class: `badge ${cls}` }, STATUS_LABEL[status] || status);
}

function accountColor(codeOrId) {
  const match = ACCOUNTS_CATALOG.find((a) => a.id === codeOrId || a.code === codeOrId);
  return match ? match.color : "#0B1F44";
}

function displayAccounts(accounts) {
  const byId = Object.fromEntries(accounts.map((a) => [a.id, a]));
  return ACCOUNTS_CATALOG.map((cat) => byId[cat.id] || { ...cat, balance: 0, initialBalance: 0, missing: true });
}

export function renderDashboard(state, actions) {
  const today = todayDateKeyWib();
  const todayAll = state.transactions.filter((t) => t.dateKey === today);
  const todayOk = todayAll.filter((t) => t.status === "BERHASIL");
  const accList = displayAccounts(state.accounts);
  const totalBalance = accList.reduce((s, a) => s + Number(a.balance || 0), 0);
  const moneyIn = todayOk.reduce((s, t) => s + Number(t.totalPayment || 0), 0);
  const moneyOut = todayOk.reduce((s, t) => s + Number(t.nominal || 0), 0);
  const adminIncome = todayOk.reduce((s, t) => s + Number(t.adminFee || 0), 0);
  const pendingUsers = state.users.filter((u) => approvalStatusOf(u) === "PENDING");
  const missingAccounts = state.accounts.length < ACCOUNTS_CATALOG.length;

  const days = lastNDaysKeys(7);
  const dayTotals = days.map((k) => {
    const vol = state.transactions
      .filter((t) => t.dateKey === k && t.status === "BERHASIL")
      .reduce((s, t) => s + Number(t.nominal || 0), 0);
    return { key: k, label: k.slice(8) + "/" + k.slice(5, 7), vol };
  });
  const maxVol = Math.max(1, ...dayTotals.map((d) => d.vol));

  const frag = document.createDocumentFragment();

  if (state.installEvent) {
    frag.appendChild(el("div", { class: "banner banner-info" },
      el("span", {}, "Pasang FARMASI 21 di layar utama HP Android untuk akses cepat tanpa address bar."),
      el("button", { class: "btn btn-primary btn-sm", onclick: actions.onInstallPwa }, "Instal PWA")
    ));
  }

  if (state.isOwner && pendingUsers.length > 0) {
    frag.appendChild(el("div", { class: "banner banner-warn" },
      el("span", {}, `${pendingUsers.length} operator baru menunggu persetujuan OWNER.`),
      el("button", { class: "btn btn-primary btn-sm", onclick: () => actions.onNavigate("users") }, "Tinjau")
    ));
  }

  if (state.isOwner && missingAccounts) {
    frag.appendChild(el("div", { class: "banner banner-info" },
      el("span", {}, `Lengkapi seluruh 12 rekening bersama (${state.accounts.length}/12 aktif).`),
      el("button", { class: "btn btn-primary btn-sm", onclick: actions.onInitAccounts }, "Aktifkan")
    ));
  }

  frag.appendChild(el("div", { class: "card hero-card" },
    el("div", { class: "hero-label" }, "Total Saldo 12 Rekening & Kas Bersama"),
    el("div", { class: "hero-value mono" }, formatRp(totalBalance)),
    el("div", { class: "row-between" },
      el("span", { style: "font-size:12px;opacity:.85" }, `Hari ini: ${todayAll.length} transaksi (${todayOk.length} berhasil)`),
      el("button", { class: "btn btn-ghost-light btn-sm", onclick: () => actions.onNavigate("newtx") }, "+ Transaksi Baru")
    )
  ));

  frag.appendChild(el("div", { class: "grid-2" },
    el("div", { class: "stat-card" }, el("div", { class: "label" }, "Uang Masuk Hari Ini"), el("div", { class: "value in mono" }, formatRp(moneyIn))),
    el("div", { class: "stat-card" }, el("div", { class: "label" }, "Uang Keluar Hari Ini"), el("div", { class: "value out mono" }, formatRp(moneyOut))),
    el("div", { class: "stat-card" }, el("div", { class: "label" }, "Pendapatan Admin"), el("div", { class: "value mono" }, formatRp(adminIncome))),
    el("div", { class: "stat-card" }, el("div", { class: "label" }, "Total Transaksi Hari Ini"), el("div", { class: "value" }, `${todayAll.length} Tx`))
  ));

  frag.appendChild(el("div", { class: "card" },
    el("div", { class: "section-head" }, el("h3", {}, "Grafik Volume 7 Hari Terakhir (WIB)")),
    el("div", { class: "chart-bars" },
      dayTotals.map((d) =>
        el("div", { class: "bar-col" },
          el("div", {
            class: "bar",
            title: `${d.label}: ${formatRp(d.vol)}`,
            style: `height:${Math.max(4, Math.round((d.vol / maxVol) * 100))}%`
          }),
          el("span", { class: "bar-lbl" }, d.label)
        )
      )
    )
  ));

  frag.appendChild(el("div", { class: "card" },
    el("div", { class: "section-head" },
      el("h3", {}, "Saldo 12 Rekening & Kas Bersama"),
      el("button", { class: "btn btn-outline btn-sm", onclick: () => actions.onNavigate("balance") }, "Kelola")
    ),
    el("div", { class: "grid-accounts" },
      accList.map((a) =>
        el("button", { class: "acc-card", onclick: () => actions.onOpenAccountMovements(a.id) },
          el("div", {},
            el("span", { class: "acc-dot", style: `background:${accountColor(a.id)}` }),
            el("span", { class: "acc-cat" }, categoryLabel(a.category))
          ),
          el("div", { class: "acc-name" }, a.name),
          el("div", { class: "acc-bal mono" }, formatRp(a.balance))
        )
      )
    )
  ));

  const recent = state.transactions.slice(0, 6);
  frag.appendChild(el("div", { class: "card" },
    el("div", { class: "section-head" },
      el("h3", {}, "Transaksi Terbaru"),
      el("button", { class: "btn btn-outline btn-sm", onclick: () => actions.onNavigate("history") }, "Lihat Semua")
    ),
    recent.length === 0
      ? el("p", { style: "color:var(--slate-500);font-size:13px;margin:6px 0" }, "Belum ada transaksi tercatat.")
      : el("div", { class: "list" }, recent.map((tx) => txCard(tx, actions.onSelectTx)))
  ));

  return frag;
}

function txCard(tx, onSelect) {
  return el("button", { class: "tx-item", onclick: () => onSelect(tx) },
    el("div", { style: "min-width:0" },
      el("div", { class: "tx-title" }, tx.customerName),
      el("div", { class: "tx-sub" }, `${tx.txNumber} • ${TX_TYPE_LABEL[tx.type] || tx.type}`),
      el("div", { class: "tx-sub" }, `${tx.sourceAccountName} → ${tx.destAccountName} • ${tx.operatorName}`)
    ),
    el("div", { style: "flex-shrink:0" },
      el("div", { class: "tx-amt mono" }, formatRp(tx.totalPayment)),
      el("div", { style: "text-align:right;margin-top:4px" }, statusBadge(tx.status))
    )
  );
}

export function renderNewTransaction(state, formState, actions) {
  const accList = displayAccounts(state.accounts);
  const total = Math.max(0, Number(formState.nominal || 0)) + Math.max(0, Number(formState.adminFee || 0));

  const card = el("div", { class: "card" },
    el("div", { class: "section-head" },
      el("h3", {}, "Formulir Transaksi Baru"),
      el("span", { class: "badge badge-operator mono" }, formState.txNumber)
    ),
    el("form", {
      class: "form-grid two",
      onsubmit: (e) => { e.preventDefault(); actions.onSaveTransaction(); }
    },
      el("div", { class: "field" },
        el("label", {}, "Nama Pelanggan *"),
        el("input", {
          type: "text", required: true, placeholder: "Contoh: Budi Santoso",
          value: formState.customerName,
          oninput: (e) => actions.onFormChange("customerName", e.target.value)
        })
      ),
      el("div", { class: "field" },
        el("label", {}, "Nomor HP Pelanggan (WhatsApp)"),
        el("input", {
          type: "tel", placeholder: "08xxxxxxxxxx",
          value: formState.customerPhone,
          oninput: (e) => actions.onFormChange("customerPhone", e.target.value)
        })
      ),
      el("div", { class: "field" },
        el("label", {}, "Jenis Transaksi *"),
        el("select", {
          onchange: (e) => actions.onFormChange("type", e.target.value)
        }, TRANSACTION_TYPES.map((t) => el("option", { value: t.value, selected: formState.type === t.value }, t.label)))
      ),
      el("div", { class: "field" },
        el("label", {}, "Status Transaksi"),
        el("select", {
          onchange: (e) => actions.onFormChange("status", e.target.value)
        },
          ["BERHASIL", "PENDING", "DIBATALKAN"].map((s) =>
            el("option", { value: s, selected: formState.status === s }, STATUS_LABEL[s])
          )
        )
      ),
      el("div", { class: "field" },
        el("label", {}, "Rekening Sumber *"),
        el("select", {
          onchange: (e) => actions.onFormChange("sourceAccountId", e.target.value)
        }, accList.map((a) =>
          el("option", { value: a.id, selected: formState.sourceAccountId === a.id }, `${a.name} (${formatRp(a.balance)})`)
        ))
      ),
      el("div", { class: "field" },
        el("label", {}, "Rekening Tujuan *"),
        el("select", {
          onchange: (e) => actions.onFormChange("destAccountId", e.target.value)
        }, accList.map((a) =>
          el("option", { value: a.id, selected: formState.destAccountId === a.id }, `${a.name} (${formatRp(a.balance)})`)
        ))
      ),
      el("div", { class: "field" },
        el("label", {}, "Nominal Transaksi (Rp) *"),
        el("input", {
          type: "number", min: "1", required: true, inputmode: "numeric",
          placeholder: "Contoh: 500000",
          value: formState.nominal,
          oninput: (e) => actions.onFormChange("nominal", e.target.value)
        })
      ),
      el("div", { class: "field" },
        el("label", {}, "Biaya Administrasi (Rp)"),
        el("input", {
          type: "number", min: "0", inputmode: "numeric",
          value: formState.adminFee,
          oninput: (e) => actions.onFormChange("adminFee", e.target.value)
        })
      ),
      el("div", { class: "field", style: "grid-column:1 / -1" },
        el("label", {}, "Keterangan Tambahan"),
        el("textarea", {
          placeholder: "No. rekening tujuan, bank penerima, atau catatan...",
          value: formState.notes,
          oninput: (e) => actions.onFormChange("notes", e.target.value)
        })
      ),
      el("div", { class: "banner banner-info", style: "grid-column:1 / -1" },
        el("div", {},
          el("div", { style: "font-size:12px;opacity:.8" }, `Operator: ${state.profile?.displayName || "-"}`),
          el("div", { style: "font-weight:800;font-size:18px", class: "mono", id: "live-total-display" }, `Total Pembayaran: ${formatRp(total)}`)
        ),
        el("button", {
          type: "submit", class: "btn btn-primary", disabled: state.busy
        }, state.busy ? "Menyimpan..." : "SIMPAN TRANSAKSI")
      )
    )
  );
  return card;
}

export function renderHistory(state, filter, actions) {
  const operators = [...new Set(state.transactions.map((t) => t.operatorName).filter(Boolean))];
  const filtered = state.transactions.filter((t) => {
    const q = (filter.search || "").trim().toLowerCase();
    if (q && !t.customerName.toLowerCase().includes(q) && !t.txNumber.toLowerCase().includes(q)) return false;
    if (filter.date && t.dateKey !== filter.date) return false;
    if (filter.type && t.type !== filter.type) return false;
    if (filter.status && t.status !== filter.status) return false;
    if (filter.operator && t.operatorName !== filter.operator) return false;
    return true;
  });

  const frag = document.createDocumentFragment();
  frag.appendChild(el("div", { class: "card" },
    el("div", { class: "form-grid two" },
      el("div", { class: "field" },
        el("label", {}, "Cari Nama / Nomor Transaksi"),
        el("input", {
          type: "search", placeholder: "Cari...",
          value: filter.search,
          oninput: (e) => actions.onHistoryFilter("search", e.target.value)
        })
      ),
      el("div", { class: "field" },
        el("label", {}, "Filter Tanggal"),
        el("input", {
          type: "date", value: filter.date,
          onchange: (e) => actions.onHistoryFilter("date", e.target.value)
        })
      ),
      el("div", { class: "field" },
        el("label", {}, "Jenis Transaksi"),
        el("select", { onchange: (e) => actions.onHistoryFilter("type", e.target.value) },
          el("option", { value: "" }, "Semua Jenis"),
          TRANSACTION_TYPES.map((t) => el("option", { value: t.value, selected: filter.type === t.value }, t.label))
        )
      ),
      el("div", { class: "field" },
        el("label", {}, "Status / Operator"),
        el("div", { style: "display:grid;grid-template-columns:1fr 1fr;gap:8px" },
          el("select", { onchange: (e) => actions.onHistoryFilter("status", e.target.value) },
            el("option", { value: "" }, "Semua Status"),
            ["BERHASIL", "PENDING", "DIBATALKAN"].map((s) => el("option", { value: s, selected: filter.status === s }, STATUS_LABEL[s]))
          ),
          el("select", { onchange: (e) => actions.onHistoryFilter("operator", e.target.value) },
            el("option", { value: "" }, "Semua Operator"),
            operators.map((op) => el("option", { value: op, selected: filter.operator === op }, op))
          )
        )
      )
    )
  ));

  frag.appendChild(el("div", { class: "card" },
    el("div", { class: "section-head" }, el("h3", {}, `Riwayat (${filtered.length} transaksi)`)),
    filtered.length === 0
      ? el("p", { style: "color:var(--slate-500);font-size:13px" }, "Tidak ada transaksi yang sesuai filter.")
      : el("div", { class: "list" }, filtered.map((tx) => txCard(tx, actions.onSelectTx)))
  ));

  return frag;
}

export function renderBalanceManagement(state, selectedAccountId, actions) {
  const accList = displayAccounts(state.accounts);
  const movs = state.movements.filter((m) => !selectedAccountId || m.accountId === selectedAccountId);

  const summaryRows = accList.map((a) => {
    const aMov = state.movements.filter((m) => m.accountId === a.id);
    const totalIn = aMov.filter((m) => m.direction === "IN").reduce((s, m) => s + Number(m.amount || 0), 0);
    const totalOut = aMov.filter((m) => m.direction === "OUT").reduce((s, m) => s + Number(m.amount || 0), 0);
    const awal = Number(a.initialBalance || 0);
    const akhir = Number(a.balance || 0);
    return { acc: a, awal, totalIn, totalOut, akhir };
  });

  const frag = document.createDocumentFragment();
  if (state.isOwner) {
    frag.appendChild(el("div", { class: "card row-between" },
      el("span", { style: "font-size:13px;font-weight:600" }, "Manajemen Saldo OWNER"),
      el("div", { style: "display:flex;gap:8px;flex-wrap:wrap" },
        el("button", { class: "btn btn-primary btn-sm", onclick: () => actions.onOpenAdjust("TOPUP") }, "+ Tambah Saldo"),
        el("button", { class: "btn btn-outline-danger btn-sm", onclick: () => actions.onOpenAdjust("WITHDRAWAL") }, "- Kurang Saldo"),
        el("button", { class: "btn btn-outline btn-sm", onclick: actions.onOpenTransfer }, "Pindah Saldo")
      )
    ));
  }

  frag.appendChild(el("div", { class: "card" },
    el("div", { class: "section-head" }, el("h3", {}, "Ringkasan Saldo Awal, Masuk, Keluar & Akhir (12 Rekening)")),
    el("div", { class: "table-wrap" },
      el("table", {},
        el("thead", {}, el("tr", {},
          el("th", {}, "Rekening"), el("th", {}, "Saldo Awal"), el("th", {}, "Uang Masuk"), el("th", {}, "Uang Keluar"), el("th", {}, "Saldo Akhir")
        )),
        el("tbody", {}, summaryRows.map((r) =>
          el("tr", { style: "cursor:pointer", onclick: () => actions.onFilterBalanceAccount(r.acc.id) },
            el("td", { style: "font-weight:700" }, r.acc.name),
            el("td", { class: "mono" }, formatRp(r.awal)),
            el("td", { class: "mono", style: "color:var(--emerald-700)" }, `+${formatRp(r.totalIn)}`),
            el("td", { class: "mono", style: "color:var(--crimson-700)" }, `-${formatRp(r.totalOut)}`),
            el("td", { class: "mono", style: "font-weight:700" }, formatRp(r.akhir))
          )
        ))
      )
    )
  ));

  frag.appendChild(el("div", { class: "card" },
    el("div", { class: "section-head" },
      el("h3", {}, `Riwayat Mutasi (${movs.length})`),
      selectedAccountId ? el("button", { class: "btn btn-outline btn-sm", onclick: () => actions.onFilterBalanceAccount("") }, "Semua Rekening") : null
    ),
    el("div", { class: "chips", style: "margin-bottom:10px" },
      el("button", { class: `chip ${!selectedAccountId ? "active" : ""}`, onclick: () => actions.onFilterBalanceAccount("") }, "Semua"),
      accList.map((a) =>
        el("button", { class: `chip ${selectedAccountId === a.id ? "active" : ""}`, onclick: () => actions.onFilterBalanceAccount(a.id) }, a.name)
      )
    ),
    movs.length === 0
      ? el("p", { style: "color:var(--slate-500);font-size:13px" }, "Belum ada riwayat mutasi untuk filter ini.")
      : el("div", { class: "list" }, movs.slice(0, 80).map((m) =>
        el("div", { class: "tx-item", style: "cursor:default" },
          el("div", {},
            el("div", { class: "tx-title" }, `${m.accountName} • ${MOVEMENT_LABEL[m.movementType] || m.movementType}`),
            el("div", { class: "tx-sub" }, m.reason),
            el("div", { class: "tx-sub" }, `${m.dateKey} • ${m.operatorName}${m.notes ? ` • ${m.notes}` : ""}`)
          ),
          el("div", { style: "text-align:right" },
            el("div", { class: "tx-amt mono", style: `color:${m.direction === "IN" ? "var(--emerald-700)" : "var(--crimson-700)"}` },
              `${m.direction === "IN" ? "+" : "-"}${formatRp(m.amount)}`
            ),
            el("div", { class: "tx-sub mono" }, `Akhir: ${formatRp(m.balanceAfter)}`)
          )
        )
      ))
  ));
  return frag;
}

export function renderReports(state, period, actions) {
  const today = todayDateKeyWib();
  const month = monthKeyWib();
  const year = today.slice(0, 4);

  const inPeriod = state.transactions.filter((t) => {
    if (period === "DAILY") return t.dateKey === today;
    if (period === "MONTHLY") return t.monthKey === month;
    return (t.dateKey || "").startsWith(year);
  });
  const okTx = inPeriod.filter((t) => t.status === "BERHASIL");
  const totalVol = okTx.reduce((s, t) => s + Number(t.nominal || 0), 0);
  const totalAdmin = okTx.reduce((s, t) => s + Number(t.adminFee || 0), 0);

  const byOp = {};
  const byType = {};
  okTx.forEach((t) => {
    byOp[t.operatorName] = (byOp[t.operatorName] || 0) + Number(t.adminFee || 0);
    const lbl = TX_TYPE_LABEL[t.type] || t.type;
    byType[lbl] = (byType[lbl] || 0) + Number(t.nominal || 0);
  });

  const frag = document.createDocumentFragment();
  frag.appendChild(el("div", { class: "card row-between" },
    el("div", { class: "chips" },
      [["DAILY", "Harian"], ["MONTHLY", "Bulanan"], ["YEARLY", "Tahunan"]].map(([k, l]) =>
        el("button", { class: `chip ${period === k ? "active" : ""}`, onclick: () => actions.onReportPeriod(k) }, l)
      )
    ),
    el("div", { style: "display:flex;gap:8px;flex-wrap:wrap" },
      el("button", { class: "btn btn-primary btn-sm", onclick: () => actions.onExportCsv(inPeriod, period) }, "Ekspor Excel/CSV"),
      el("button", { class: "btn btn-outline btn-sm", onclick: () => window.print() }, "Cetak / PDF")
    )
  ));

  frag.appendChild(el("div", { class: "grid-2" },
    el("div", { class: "stat-card" }, el("div", { class: "label" }, "Jumlah Transaksi Berhasil"), el("div", { class: "value" }, `${okTx.length} Tx`)),
    el("div", { class: "stat-card" }, el("div", { class: "label" }, "Total Volume Nominal"), el("div", { class: "value mono" }, formatRp(totalVol))),
    el("div", { class: "stat-card", style: "grid-column:1 / -1" }, el("div", { class: "label" }, "Total Pendapatan Biaya Administrasi"), el("div", { class: "value in mono" }, formatRp(totalAdmin)))
  ));

  frag.appendChild(el("div", { class: "card" },
    el("div", { class: "section-head" }, el("h3", {}, "Laporan per Jenis Transaksi")),
    Object.keys(byType).length === 0
      ? el("p", { style: "color:var(--slate-500);font-size:13px" }, "Belum ada transaksi berhasil pada periode ini.")
      : el("div", { class: "list" }, Object.entries(byType).map(([k, v]) =>
        el("div", { class: "row-between" }, el("span", {}, k), el("strong", { class: "mono" }, formatRp(v)))
      ))
  ));

  frag.appendChild(el("div", { class: "card" },
    el("div", { class: "section-head" }, el("h3", {}, "Pendapatan Admin per Operator")),
    Object.keys(byOp).length === 0
      ? el("p", { style: "color:var(--slate-500);font-size:13px" }, "Belum ada data operator pada periode ini.")
      : el("div", { class: "list" }, Object.entries(byOp).map(([k, v]) =>
        el("div", { class: "row-between" }, el("span", {}, k), el("strong", { class: "mono" }, formatRp(v)))
      ))
  ));

  return frag;
}

export function renderUsersAndAudit(state, actions) {
  const pendingCount = state.users.filter((u) => approvalStatusOf(u) === "PENDING").length;
  const frag = document.createDocumentFragment();

  frag.appendChild(el("div", { class: `banner ${pendingCount > 0 ? "banner-warn" : "banner-info"}` },
    el("span", {}, pendingCount > 0
      ? `${pendingCount} operator baru menunggu persetujuan OWNER sebelum dapat mengakses transaksi.`
      : "Setiap akun Google baru otomatis berstatus Menunggu Persetujuan hingga disetujui OWNER.")
  ));

  frag.appendChild(el("div", { class: "card" },
    el("div", { class: "section-head" }, el("h3", {}, `Manajemen Pengguna (${state.users.length})`)),
    el("div", { class: "list" }, state.users.map((u) => {
      const st = approvalStatusOf(u);
      const isSelf = u.userId === state.user?.uid;
      const statusBadgeEl = st === "PENDING"
        ? el("span", { class: "badge badge-pending" }, "Menunggu Persetujuan")
        : st === "APPROVED"
          ? el("span", { class: "badge badge-ok" }, "Aktif")
          : el("span", { class: "badge badge-cancel" }, "Nonaktif");

      return el("div", { class: "card", style: "padding:12px" },
        el("div", { class: "row-between" },
          el("div", {},
            el("div", { class: "tx-title" }, u.displayName + (isSelf ? " (Anda)" : "")),
            el("div", { class: "tx-sub" }, u.email),
            el("div", { style: "margin-top:6px;display:flex;gap:6px;flex-wrap:wrap" },
              el("span", { class: `badge ${u.role === "OWNER" ? "badge-owner" : "badge-operator"}` }, u.role),
              statusBadgeEl
            )
          ),
          state.isOwner && !isSelf
            ? st === "PENDING"
              ? el("div", { style: "display:flex;gap:6px" },
                el("button", { class: "btn btn-success btn-sm", onclick: () => actions.onUpdateUser(u, "OPERATOR", true) }, "Setujui"),
                el("button", { class: "btn btn-outline-danger btn-sm", onclick: () => actions.onUpdateUser(u, "OPERATOR", false) }, "Tolak")
              )
              : el("div", { style: "display:flex;gap:6px;flex-wrap:wrap" },
                el("button", { class: "btn btn-outline btn-sm", onclick: () => actions.onUpdateUser(u, u.role === "OWNER" ? "OPERATOR" : "OWNER", u.active) },
                  u.role === "OWNER" ? "Jadikan Operator" : "Jadikan Owner"
                ),
                el("button", {
                  class: `btn btn-sm ${u.active ? "btn-outline-danger" : "btn-success"}`,
                  onclick: () => actions.onUpdateUser(u, u.role, !u.active)
                }, u.active ? "Nonaktifkan" : "Aktifkan")
              )
            : null
        )
      );
    }))
  ));

  frag.appendChild(el("div", { class: "card" },
    el("div", { class: "section-head" }, el("h3", {}, `Catatan Audit Log (${state.auditLogs.length})`)),
    state.auditLogs.length === 0
      ? el("p", { style: "color:var(--slate-500);font-size:13px" }, "Belum ada catatan audit.")
      : el("div", { class: "list" }, state.auditLogs.slice(0, 60).map((log) =>
        el("div", { class: "tx-item", style: "cursor:default" },
          el("div", {},
            el("div", { class: "tx-title" }, String(log.action || "").replace(/_/g, " ")),
            el("div", { class: "tx-sub" }, log.summary),
            el("div", { class: "tx-sub" }, `${log.actorName} (${log.actorRole}) • ${log.dateKey}`)
          )
        )
      ))
  ));

  return frag;
}

export function renderSettings(state, actions) {
  const s = state.settings || {};
  const frag = document.createDocumentFragment();
  frag.appendChild(el("div", { class: "card" },
    el("div", { class: "section-head" }, el("h3", {}, "Pengaturan Usaha & Struk")),
    el("form", {
      class: "form-grid two",
      onsubmit: (e) => {
        e.preventDefault();
        const fd = new FormData(e.target);
        actions.onSaveSettings(Object.fromEntries(fd.entries()));
      }
    },
      el("div", { class: "field" }, el("label", {}, "Nama Usaha"), el("input", { name: "businessName", value: s.businessName || "FARMASI 21", disabled: !state.isOwner })),
      el("div", { class: "field" }, el("label", {}, "Subjudul"), el("input", { name: "businessSubtitle", value: s.businessSubtitle || "Jasa Transfer Uang & Tarik Tunai", disabled: !state.isOwner })),
      el("div", { class: "field" }, el("label", {}, "Nomor HP"), el("input", { name: "phone", value: s.phone || "", disabled: !state.isOwner })),
      el("div", { class: "field" }, el("label", {}, "Biaya Admin Default (Rp)"), el("input", { name: "defaultAdminFee", type: "number", value: s.defaultAdminFee ?? 5000, disabled: !state.isOwner })),
      el("div", { class: "field" }, el("label", {}, "Ukuran Kertas Struk"),
        el("select", { name: "printerPaperSize", disabled: !state.isOwner },
          el("option", { value: "58", selected: String(s.printerPaperSize) !== "80" }, "58 mm (Thermal Standar)"),
          el("option", { value: "80", selected: String(s.printerPaperSize) === "80" }, "80 mm (Thermal Lebar)")
        )
      ),
      el("div", { class: "field", style: "grid-column:1 / -1" }, el("label", {}, "Alamat"), el("input", { name: "address", value: s.address || "", disabled: !state.isOwner })),
      el("div", { class: "field", style: "grid-column:1 / -1" }, el("label", {}, "Footer Struk"), el("textarea", { name: "receiptFooter", value: s.receiptFooter || "", disabled: !state.isOwner })),
      state.isOwner
        ? el("div", { style: "grid-column:1 / -1;display:flex;gap:8px;flex-wrap:wrap" },
          el("button", { type: "submit", class: "btn btn-primary" }, "Simpan Pengaturan"),
          el("button", { type: "button", class: "btn btn-outline", onclick: actions.onDownloadBackup }, "Unduh Cadangan JSON")
        )
        : el("p", { style: "color:var(--slate-500);font-size:12px" }, "Hanya OWNER yang dapat mengubah pengaturan utama.")
    )
  ));

  frag.appendChild(el("div", { class: "card row-between" },
    el("div", {},
      el("div", { class: "tx-title" }, state.profile?.displayName || "-"),
      el("div", { class: "tx-sub" }, `${state.profile?.email || "-"} • Peran: ${state.profile?.role || "OPERATOR"}`)
    ),
    el("button", { class: "btn btn-outline-danger btn-sm", onclick: actions.onSignOut }, "Keluar Akun")
  ));
  return frag;
}
