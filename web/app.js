// PB Wallet Web App — Mirrors the Kotlin Android app's UI & People's Bank SMS parser
const STORAGE_KEY = "pb_wallet_web_v1";

const INCOME_CATEGORIES = [
  "Salary",
  "Bank Deposit",
  "Transfer In",
  "Freelance",
  "Business",
  "Interest",
  "Other"
];

const EXPENSE_CATEGORIES = [
  "Food",
  "Transport",
  "Bills",
  "ATM / Cash",
  "Shopping",
  "Transfer Out",
  "Card Payment",
  "Health",
  "Reload / Data",
  "Other"
];

// ===== People's Bank SMS Parser (JS port of PeoplesBankSmsParser.kt) =====
const IGNORE_KEYWORDS = [
  "otp", "one time password", "verification code", "passcode", "pin is",
  "login alert", "logged in", "do not share", "promotion", "offer", "win ", "discount"
];

const INCOME_KEYWORDS = [
  "credited", "credit of", "credit alert", "deposited", "deposit of", "cash deposit",
  "received", "salary", "interest credited", "refund", "reversed", "reversal", "inward", "cr."
];

const EXPENSE_KEYWORDS = [
  "debited", "debit of", "debit alert", "withdrawn", "withdrawal", "atm", "purchase",
  "pos ", "paid", "payment", "spent", "used for", "charged", "fee", "outward",
  "transfer to", "cefts", "qr ", "bill ", "dr."
];

const AMOUNT_REGEX = /(?:LKR|RS\.?|SLR)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)/gi;
const BALANCE_REGEX = /(?:avail(?:able)?\.?\s*bal(?:ance)?|avl\.?\s*bal(?:ance)?|bal(?:ance)?(?:\s+is)?|a\.?bal)\s*[:=\-]?\s*(?:LKR|RS\.?|SLR)?\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)/i;
const ACCOUNT_REGEX = /(?:a\/?c(?:\s*no\.?)?|acct(?:\s*no\.?)?|account(?:\s*no\.?)?|card(?:\s*ending)?)\s*[:\-]?\s*([xX*0-9\-]{4,20})/i;
const MERCHANT_REGEX = /\b(?:at|to|from)\s+([A-Za-z0-9][A-Za-z0-9 &.,'/\-]{2,36}?)(?:\s+on\b|\s+via\b|\s+avail|\s+avl|\s+bal|\.|\n|$)/i;

function parseCleanAmount(str) {
  if (!str) return null;
  const n = Number(String(str).replace(/,/g, "").trim());
  return Number.isFinite(n) ? n : null;
}

function inferCategory(type, lower) {
  if (type === "INCOME") {
    if (lower.includes("salary")) return "Salary";
    if (lower.includes("interest")) return "Interest";
    if (lower.includes("deposit")) return "Bank Deposit";
    if (lower.includes("transfer") || lower.includes("cefts")) return "Transfer In";
    return "Bank Deposit";
  }
  if (lower.includes("atm") || lower.includes("withdraw")) return "ATM / Cash";
  if (lower.includes("pos") || lower.includes("purchase") || lower.includes("card")) return "Card Payment";
  if (lower.includes("bill") || lower.includes("electricity") || lower.includes("water") || lower.includes("ceb")) return "Bills";
  if (lower.includes("reload") || lower.includes("dialog") || lower.includes("mobitel") || lower.includes("hutch") || lower.includes("airtel")) return "Reload / Data";
  if (lower.includes("transfer") || lower.includes("cefts") || lower.includes("qr")) return "Transfer Out";
  if (lower.includes("food") || lower.includes("keells") || lower.includes("cargills") || lower.includes("arpico") || lower.includes("super")) return "Food";
  if (lower.includes("uber") || lower.includes("pickme") || lower.includes("fuel") || lower.includes("shed")) return "Transport";
  return "Other";
}

function parsePeoplesBankSms(body) {
  const text = (body || "").trim();
  const lower = text.toLowerCase();
  if (!text || IGNORE_KEYWORDS.some((k) => lower.includes(k))) return null;

  const isIncome = INCOME_KEYWORDS.some((k) => lower.includes(k)) || /\bCR\b/i.test(text);
  const isExpense = EXPENSE_KEYWORDS.some((k) => lower.includes(k)) || /\bDR\b/i.test(text);
  if (!isIncome && !isExpense) return null;

  let type;
  if (isIncome && !isExpense) type = "INCOME";
  else if (isExpense && !isIncome) type = "EXPENSE";
  else {
    const firstIncome = Math.min(...INCOME_KEYWORDS.map((k) => { const i = lower.indexOf(k); return i >= 0 ? i : 1e9; }));
    const firstExpense = Math.min(...EXPENSE_KEYWORDS.map((k) => { const i = lower.indexOf(k); return i >= 0 ? i : 1e9; }));
    type = firstIncome < firstExpense ? "INCOME" : "EXPENSE";
  }

  const balMatch = text.match(BALANCE_REGEX);
  const balStart = balMatch ? balMatch.index : -1;
  const balEnd = balMatch ? balMatch.index + balMatch[0].length : -1;
  const availableBalance = balMatch ? parseCleanAmount(balMatch[1]) : null;

  const allMatches = [...text.matchAll(AMOUNT_REGEX)];
  const amountMatch = allMatches.find((m) => balStart === -1 || m.index < balStart || m.index > balEnd) || allMatches[0];
  const amount = amountMatch ? parseCleanAmount(amountMatch[1]) : null;
  if (!amount || amount <= 0) return null;

  const accMatch = text.match(ACCOUNT_REGEX);
  let accountHint = null;
  if (accMatch) {
    const digits = accMatch[1].replace(/\D/g, "");
    accountHint = digits.length >= 4 ? `****${digits.slice(-4)}` : accMatch[1].trim();
  }

  const category = inferCategory(type, lower);
  const merchantMatch = text.match(MERCHANT_REGEX);
  const merchant = merchantMatch ? merchantMatch[1].trim() : null;
  const base = merchant && merchant.length <= 32 ? merchant : `People's Bank ${category}`;
  const note = accountHint ? `${base} (${accountHint})` : base;

  return { type, amount, availableBalance, accountHint, category, note };
}

// ===== State =====
function defaultState() {
  return {
    settings: {
      autoSmsEnabled: true,
      preferLatestSmsBalance: true,
      openingBalance: 0,
      customSenders: "PEOPLES,PB,PBL,PBANK,PEOPLESBANK",
      darkMode: false,
      customIncomeCategories: [],
      customExpenseCategories: [],
      appLockEnabled: false,
      appLockPin: ""
    },
    transactions: [],
    loans: []
  };
}

function loadState() {
  try {
    const raw = localStorage.getItem(STORAGE_KEY);
    if (!raw) return defaultState();
    const parsed = JSON.parse(raw);
    const loaded = {
      settings: { ...defaultState().settings, ...(parsed.settings || {}) },
      transactions: Array.isArray(parsed.transactions) ? parsed.transactions : [],
      loans: Array.isArray(parsed.loans) ? parsed.loans : []
    };
    // One-time auto-cleanup of old bug-created "Loan Given" expense entries
    if (!loaded.settings.migratedLoanExpensesV2) {
      const before = loaded.transactions.length;
      loaded.transactions = loaded.transactions.filter(
        (t) => !(t.category === "Loan Given" && t.type === "EXPENSE")
      );
      loaded.settings.migratedLoanExpensesV2 = true;
      if (loaded.transactions.length !== before) {
        localStorage.setItem(STORAGE_KEY, JSON.stringify(loaded));
      }
    }
    return loaded;
  } catch {
    return defaultState();
  }
}

function saveState() {
  localStorage.setItem(STORAGE_KEY, JSON.stringify(state));
}

let state = loadState();
let currentTab = "home";
let historyFilter = "ALL";
let loanFilter = "PENDING";
let editingTxId = null;
let editingLoanId = null;
let loanModalType = "GIVEN";
let repayLoanId = null;
let modalTxType = "EXPENSE";
let modalSelectedCategory = EXPENSE_CATEGORIES[0];

// ===== Formatters =====
function formatLkr(amount) {
  const num = Number(amount) || 0;
  const sign = num < 0 ? "-" : "";
  return `${sign}Rs. ${Math.abs(num).toLocaleString("en-US", { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`;
}

function formatDateTime(ts) {
  const d = new Date(ts);
  return d.toLocaleDateString("en-GB", { day: "2-digit", month: "short", year: "numeric" }) +
    " • " + d.toLocaleTimeString("en-US", { hour: "2-digit", minute: "2-digit" });
}

function formatShortDate(ts) {
  return new Date(ts).toLocaleDateString("en-GB", { day: "2-digit", month: "short" });
}

function formatMonthYear(ts) {
  return new Date(ts).toLocaleDateString("en-US", { month: "long", year: "numeric" });
}

function showSnackbar(msg) {
  const el = document.getElementById("snackbar");
  el.textContent = msg;
  el.classList.add("show");
  clearTimeout(window.__snackTimer);
  window.__snackTimer = setTimeout(() => el.classList.remove("show"), 2600);
}

// ===== Calculations =====
function computeSummary() {
  const now = new Date();
  const sorted = [...state.transactions].sort((a, b) => b.timestamp - a.timestamp);
  const totalIncome = sorted.filter((t) => t.type === "INCOME").reduce((s, t) => s + t.amount, 0);
  const totalExpense = sorted.filter((t) => t.type === "EXPENSE").reduce((s, t) => s + t.amount, 0);
  const calculatedBalance = state.settings.openingBalance + totalIncome - totalExpense;

  const latestSmsWithBal = sorted.find((t) => t.source === "SMS" && t.bankBalanceAfter != null);
  const useSmsBalance = Boolean(state.settings.preferLatestSmsBalance && latestSmsWithBal);
  const displayBalance = useSmsBalance ? latestSmsWithBal.bankBalanceAfter : calculatedBalance;

  const monthTx = sorted.filter((t) => {
    const d = new Date(t.timestamp);
    return d.getMonth() === now.getMonth() && d.getFullYear() === now.getFullYear();
  });
  const monthIncome = monthTx.filter((t) => t.type === "INCOME").reduce((s, t) => s + t.amount, 0);
  const monthExpense = monthTx.filter((t) => t.type === "EXPENSE").reduce((s, t) => s + t.amount, 0);

  const catMap = {};
  monthTx.filter((t) => t.type === "EXPENSE").forEach((t) => {
    catMap[t.category] = (catMap[t.category] || 0) + t.amount;
  });
  const expenseByCategory = Object.entries(catMap)
    .map(([category, total]) => ({
      category,
      total,
      percentage: monthExpense > 0 ? total / monthExpense : 0
    }))
    .sort((a, b) => b.total - a.total);

  return {
    sorted, calculatedBalance, latestSmsWithBal, useSmsBalance,
    displayBalance, monthIncome, monthExpense, expenseByCategory
  };
}

// ===== Rendering =====
function createTxRowHtml(tx) {
  const isIncome = tx.type === "INCOME";
  const sign = isIncome ? "+" : "-";
  const arrow = isIncome ? "↓" : "↑";
  const colorClass = isIncome ? "income-color" : "expense-color";
  const bgClass = isIncome ? "income-bg" : "expense-bg";
  const badgeHtml = tx.source === "SMS"
    ? `<span class="badge-sms">SMS Auto</span>`
    : `<span class="badge-manual">Manual</span>`;
  const balHtml = tx.bankBalanceAfter != null
    ? `<div class="tx-bal">Bal ${formatLkr(tx.bankBalanceAfter)}</div>`
    : "";

  return `
    <div class="tx-row" data-tx-id="${tx.id}">
      <div class="tx-avatar ${bgClass}">${arrow}</div>
      <div class="tx-meta">
        <div class="tx-note">${escapeHtml(tx.note || tx.category)}</div>
        <div class="tx-sub-row">
          <span>${escapeHtml(tx.category)}</span>
          ${badgeHtml}
        </div>
        <div class="tx-date">${formatDateTime(tx.timestamp)}</div>
      </div>
      <div class="tx-right">
        <div class="tx-amount ${colorClass}">${sign}${formatLkr(tx.amount)}</div>
        ${balHtml}
      </div>
    </div>
  `;
}

function escapeHtml(str) {
  return String(str || "")
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;");
}

function renderAll() {
  document.body.classList.toggle("dark", state.settings.darkMode);
  const sum = computeSummary();

  // Header
  document.getElementById("headerMonth").textContent = `People's Bank • ${formatMonthYear(Date.now())}`;
  const modeBadge = document.getElementById("modeBadge");
  modeBadge.classList.toggle("manual", !state.settings.autoSmsEnabled);
  document.getElementById("modeBadgeText").textContent = state.settings.autoSmsEnabled ? "SMS ON" : "Manual";
  document.getElementById("themeIconSvg").innerHTML = state.settings.darkMode
    ? `<circle cx="12" cy="12" r="5"/><line x1="12" y1="1" x2="12" y2="3"/><line x1="12" y1="21" x2="12" y2="23"/><line x1="4.22" y1="4.22" x2="5.64" y2="5.64"/><line x1="18.36" y1="18.36" x2="19.78" y2="19.78"/><line x1="1" y1="12" x2="3" y2="12"/><line x1="21" y1="12" x2="23" y2="12"/><line x1="4.22" y1="19.78" x2="5.64" y2="18.36"/><line x1="18.36" y1="5.64" x2="19.78" y2="4.22"/>`
    : `<path d="M21 12.79A9 9 0 1 1 11.21 3 7 7 0 0 0 21 12.79z"/>`;

  // Balance Card
  document.getElementById("displayBalance").textContent = formatLkr(sum.displayBalance);
  document.getElementById("balanceSourceBadge").textContent = sum.useSmsBalance ? "From Bank SMS" : "Calculated";
  document.getElementById("balanceSubtitle").textContent = sum.useSmsBalance && sum.latestSmsWithBal
    ? `Last SMS: ${formatShortDate(sum.latestSmsWithBal.timestamp)} • Calculated: ${formatLkr(sum.calculatedBalance)}`
    : `Opening (${formatLkr(state.settings.openingBalance)}) + Income − Expense`;

  document.getElementById("monthIncome").textContent = formatLkr(sum.monthIncome);
  document.getElementById("monthExpense").textContent = formatLkr(sum.monthExpense);

  // Loans / Naya summary
  const allLoans = Array.isArray(state.loans) ? state.loans : [];
  const givenPending = allLoans.filter((l) => l.type === "GIVEN" && l.amount - (l.paidAmount || 0) > 0.009);
  const borrowedPending = allLoans.filter((l) => l.type === "BORROWED" && l.amount - (l.paidAmount || 0) > 0.009);
  const totalReceivable = givenPending.reduce((s, l) => s + (l.amount - (l.paidAmount || 0)), 0);
  const totalPayable = borrowedPending.reduce((s, l) => s + (l.amount - (l.paidAmount || 0)), 0);
  // Total Wallet = Current Bank Balance + Enna Thiyana (Pending Loans Given).
  // Loans to pay (Borrowed) are NOT auto-subtracted until actually paid.
  const totalWalletNet = sum.displayBalance + totalReceivable;

  // Inside Balance Card: Upcoming / Pending vs Total Wallet Net
  document.getElementById("stripPendingIn").textContent = `+${formatLkr(totalReceivable)}`;
  document.getElementById("stripTotalWallet").textContent = formatLkr(totalWalletNet);

  // Show 1-click fix button if old auto-deducted "Loan Given" expenses exist
  const autoLoanExpenses = state.transactions.filter((t) => t.category === "Loan Given" && t.type === "EXPENSE");
  const fixBtn = document.getElementById("btnFixLoanExpenses");
  if (autoLoanExpenses.length > 0) {
    const autoSum = autoLoanExpenses.reduce((s, t) => s + t.amount, 0);
    fixBtn.style.display = "block";
    fixBtn.textContent = `Fix Balance: Remove ${autoLoanExpenses.length} auto Naya expense(s) (${formatLkr(autoSum)})`;
  } else {
    fixBtn.style.display = "none";
  }

  document.getElementById("homeLoanPendingAmt").textContent = formatLkr(totalReceivable);
  document.getElementById("homeLoanMeta").textContent = givenPending.length > 0
    ? `${givenPending.length} denekgen enna thiyanawa (thawama awith naha)`
    : `Pending naya naha • + Naya eken add karanna`;

  const miniListEl = document.getElementById("homeLoanMiniList");
  if (givenPending.length === 0) {
    miniListEl.innerHTML = "";
  } else {
    miniListEl.innerHTML = givenPending.slice(0, 3).map((l) => {
      const rem = Math.max(0, l.amount - (l.paidAmount || 0));
      return `
        <div class="home-loan-mini-item">
          <div class="mini-left">
            <span class="mini-dot"></span>
            <span>${escapeHtml(l.person)}</span>
            <span class="mini-status">• Enna thiyana</span>
          </div>
          <strong class="loan-color">${formatLkr(rem)}</strong>
        </div>
      `;
    }).join("");
  }

  document.getElementById("loanTotalReceivable").textContent = formatLkr(totalReceivable);
  document.getElementById("loanTotalPayable").textContent = formatLkr(totalPayable);

  renderLoansList(allLoans);

  // Home Recent List
  const btnSeeAll = document.getElementById("btnSeeAll");
  if (sum.sorted.length > 6) {
    btnSeeAll.style.display = "inline-block";
    btnSeeAll.textContent = `See all (${sum.sorted.length})`;
  } else {
    btnSeeAll.style.display = "none";
  }

  const homeList = document.getElementById("homeTxList");
  if (sum.sorted.length === 0) {
    homeList.innerHTML = `
      <div class="empty-card">
        <div class="empty-emoji">🏦</div>
        <div class="empty-title">Thama transactions naha</div>
        <div class="empty-desc">
          UI eka balanna sample People's Bank data load karanna, nethnam + button eken athin add karanna.
        </div>
        <button class="btn-primary-sm" id="btnEmptySample">Load Sample Data</button>
      </div>
    `;
    const sampleBtn = document.getElementById("btnEmptySample");
    if (sampleBtn) sampleBtn.addEventListener("click", loadSampleData);
  } else {
    homeList.innerHTML = sum.sorted.slice(0, 8).map(createTxRowHtml).join("");
  }

  // History List
  const query = (document.getElementById("historySearch").value || "").trim().toLowerCase();
  document.getElementById("historySearchClear").style.display = query ? "inline-block" : "none";

  const filtered = sum.sorted.filter((tx) => {
    const matchFilter =
      historyFilter === "ALL" ||
      (historyFilter === "INCOME" && tx.type === "INCOME") ||
      (historyFilter === "EXPENSE" && tx.type === "EXPENSE") ||
      (historyFilter === "SMS" && tx.source === "SMS") ||
      (historyFilter === "MANUAL" && tx.source === "MANUAL");
    const matchQuery =
      !query ||
      (tx.note || "").toLowerCase().includes(query) ||
      (tx.category || "").toLowerCase().includes(query) ||
      (tx.rawSms || "").toLowerCase().includes(query);
    return matchFilter && matchQuery;
  });

  const filteredNet = filtered.reduce((s, t) => s + (t.type === "INCOME" ? t.amount : -t.amount), 0);
  document.getElementById("historyCountLine").textContent = `${filtered.length} items • Net: ${formatLkr(filteredNet)}`;

  const historyList = document.getElementById("historyTxList");
  historyList.innerHTML = filtered.length === 0
    ? `<div class="empty-card"><div class="empty-title">No matching transactions</div><div class="empty-desc">Filter wenas karanna nethnam + eken ekathu karanna.</div></div>`
    : filtered.map(createTxRowHtml).join("");

  // Settings & Summary
  document.getElementById("sumMonthIncome").textContent = formatLkr(sum.monthIncome);
  document.getElementById("sumMonthExpense").textContent = formatLkr(sum.monthExpense);
  const netMonth = sum.monthIncome - sum.monthExpense;
  const netEl = document.getElementById("sumMonthNet");
  netEl.textContent = formatLkr(netMonth);
  netEl.className = netMonth >= 0 ? "income-color" : "expense-color";
  const maxVal = Math.max(sum.monthIncome, sum.monthExpense, 1);
  document.getElementById("ratioFill").style.width = `${Math.min(100, Math.round((sum.monthIncome / maxVal) * 100))}%`;

  const catList = document.getElementById("categoryBreakdownList");
  if (sum.expenseByCategory.length === 0) {
    catList.innerHTML = `<div class="setting-desc">No expenses recorded this month yet.</div>`;
  } else {
    catList.innerHTML = sum.expenseByCategory.map((c) => `
      <div>
        <div class="cat-row-top">
          <span>${escapeHtml(c.category)}</span>
          <strong>${formatLkr(c.total)} (${Math.round(c.percentage * 100)}%)</strong>
        </div>
        <div class="progress-track">
          <div class="progress-fill expense-fill" style="width:${Math.round(c.percentage * 100)}%"></div>
        </div>
      </div>
    `).join("");
  }

  document.getElementById("toggleAutoSms").checked = state.settings.autoSmsEnabled;
  document.getElementById("togglePreferSmsBalance").checked = state.settings.preferLatestSmsBalance;
  document.getElementById("toggleDarkMode").checked = state.settings.darkMode;
  document.getElementById("openingBalanceDisplay").textContent = formatLkr(state.settings.openingBalance);
  document.getElementById("sendersDisplay").textContent = state.settings.customSenders;

  const lockOn = Boolean(state.settings.appLockEnabled && state.settings.appLockPin);
  document.getElementById("toggleAppLock").checked = lockOn;
  document.getElementById("appLockStatusText").textContent = lockOn
    ? "ON — app eka open karanna 4-digit PIN ona"
    : "Off — app eka open karanna PIN ona naha";
  document.getElementById("appLockActions").style.display = lockOn ? "grid" : "none";

  // Bind row clicks
  document.querySelectorAll(".tx-row").forEach((el) => {
    el.addEventListener("click", () => {
      const id = el.getAttribute("data-tx-id");
      const tx = state.transactions.find((t) => String(t.id) === id);
      if (tx) openTxModal(tx.type, tx);
    });
  });
}

function renderLoansList(allLoans) {
  const listEl = document.getElementById("loansList");
  if (!listEl) return;

  const sorted = [...allLoans].sort((a, b) => (b.timestamp || 0) - (a.timestamp || 0));
  const filtered = sorted.filter((l) => {
    const rem = Math.max(0, l.amount - (l.paidAmount || 0));
    const settled = rem <= 0.009;
    if (loanFilter === "PENDING") return !settled;
    if (loanFilter === "SETTLED") return settled;
    if (loanFilter === "GIVEN") return l.type === "GIVEN";
    if (loanFilter === "BORROWED") return l.type === "BORROWED";
    return true;
  });

  if (filtered.length === 0) {
    listEl.innerHTML = `
      <div class="empty-card">
        <div class="empty-title">Naya records naha</div>
        <div class="empty-desc">Kattiyata dunna naya "+ Add Naya" button eken add karanna.</div>
      </div>
    `;
    return;
  }

  listEl.innerHTML = filtered.map((l) => {
    const paid = Number(l.paidAmount || 0);
    const rem = Math.max(0, l.amount - paid);
    const settled = rem <= 0.009;
    const pct = l.amount > 0 ? Math.min(100, Math.round((paid / l.amount) * 100)) : 0;
    const badge = settled
      ? `<span class="badge-settled">Settled ✓</span>`
      : l.type === "GIVEN"
        ? `<span class="badge-given">Naya Dunna</span>`
        : `<span class="badge-borrowed">Gaththa</span>`;
    const amtColor = settled ? "income-color" : (l.type === "GIVEN" ? "loan-color" : "expense-color");
    const actionLabel = l.type === "GIVEN" ? "Labuna (Receive)" : "Gewanna (Pay)";

    return `
      <div class="loan-card">
        <div class="loan-card-top">
          <div>
            <div class="loan-person-row">
              <span class="loan-person-name">${escapeHtml(l.person)}</span>
              ${badge}
            </div>
            <div class="tx-date">
              ${formatShortDate(l.timestamp)}${l.dueDate ? ` • Due: ${escapeHtml(l.dueDate)}` : ""}
            </div>
            ${l.note ? `<div class="card-desc" style="margin-top:4px;">${escapeHtml(l.note)}</div>` : ""}
          </div>
          <div class="tx-right">
            <div class="tx-amount ${amtColor}">${formatLkr(settled ? l.amount : rem)}</div>
            <div class="tx-bal">Total ${formatLkr(l.amount)}</div>
          </div>
        </div>
        ${paid > 0 && !settled ? `
          <div>
            <div class="cat-row-top"><span>Paid: ${formatLkr(paid)}</span><span>${pct}%</span></div>
            <div class="progress-track"><div class="progress-fill income-fill" style="width:${pct}%"></div></div>
          </div>
        ` : ""}
        <div class="loan-card-actions">
          <button type="button" class="btn-text" data-edit-loan="${l.id}">Edit</button>
          ${!settled ? `<button type="button" class="btn-primary-sm" data-repay-loan="${l.id}">${actionLabel}</button>` : ""}
        </div>
      </div>
    `;
  }).join("");

  listEl.querySelectorAll("[data-edit-loan]").forEach((btn) => {
    btn.addEventListener("click", () => {
      const id = btn.getAttribute("data-edit-loan");
      const loan = state.loans.find((x) => String(x.id) === id);
      if (loan) openLoanModal(loan.type, loan);
    });
  });

  listEl.querySelectorAll("[data-repay-loan]").forEach((btn) => {
    btn.addEventListener("click", () => {
      const id = btn.getAttribute("data-repay-loan");
      const loan = state.loans.find((x) => String(x.id) === id);
      if (loan) openRepayModal(loan);
    });
  });
}

function setLoanModalType(type) {
  loanModalType = type;
  document.getElementById("chipLoanGiven").className = `type-chip ${type === "GIVEN" ? "active-loan" : ""}`;
  document.getElementById("chipLoanBorrowed").className = `type-chip ${type === "BORROWED" ? "active-expense" : ""}`;
  document.getElementById("loanSyncTxLabel").textContent = type === "GIVEN"
    ? "Dan bank balance eken adu karanna (Parana naya nam untick karala thiyanna)"
    : "Dan bank balance ekata ekathu karanna (Parana naya nam untick karala thiyanna)";
}

function openLoanModal(type = "GIVEN", existing = null) {
  editingLoanId = existing ? existing.id : null;
  document.getElementById("loanModalTitle").textContent = existing ? "Edit Naya (Loan)" : "Add Naya (Loan)";
  document.getElementById("btnSaveLoan").textContent = existing ? "Update" : "Save";
  document.getElementById("btnDeleteLoan").style.display = existing ? "inline-block" : "none";
  document.getElementById("loanSyncTxWrap").style.display = existing ? "none" : "flex";
  document.getElementById("chkLoanAddTx").checked = false;

  setLoanModalType(existing ? existing.type : type);
  document.getElementById("inputLoanPerson").value = existing ? existing.person : "";
  document.getElementById("inputLoanAmount").value = existing ? existing.amount : "";
  document.getElementById("inputLoanDue").value = existing ? (existing.dueDate || "") : "";
  document.getElementById("inputLoanNote").value = existing ? (existing.note || "") : "";

  showModal("loanModal");
}

function openRepayModal(loan) {
  repayLoanId = loan.id;
  const rem = Math.max(0, loan.amount - (loan.paidAmount || 0));
  document.getElementById("repayModalTitle").textContent = loan.type === "GIVEN"
    ? `${loan.person} gen labuna`
    : `${loan.person} ta gewanna`;
  document.getElementById("repayModalHint").textContent = `Remaining: ${formatLkr(rem)}`;
  document.getElementById("inputRepayAmount").value = rem.toFixed(2);
  document.getElementById("chkRepayAddTx").checked = true;
  document.getElementById("repaySyncTxLabel").textContent = loan.type === "GIVEN"
    ? "Wallet balance ekata auto add karanna (Income)"
    : "Wallet balance eken auto adu karanna (Expense)";
  showModal("repayModal");
}

// ===== Navigation =====
function switchTab(tab) {
  currentTab = tab;
  document.querySelectorAll(".tab-view").forEach((el) => el.classList.remove("active"));
  document.getElementById(`tab-${tab}`).classList.add("active");
  document.querySelectorAll(".nav-item").forEach((el) => {
    el.classList.toggle("active", el.getAttribute("data-tab") === tab);
  });
  document.getElementById("fabAdd").style.display = tab === "settings" ? "none" : "flex";
}

// ===== Modals =====
function showModal(id) {
  document.querySelectorAll(".modal-card").forEach((m) => (m.style.display = "none"));
  document.getElementById(id).style.display = "flex";
  document.getElementById("modalOverlay").classList.add("show");
}

function closeModals() {
  document.getElementById("modalOverlay").classList.remove("show");
  editingTxId = null;
}

function getCategoriesForType(type) {
  const base = type === "INCOME" ? INCOME_CATEGORIES : EXPENSE_CATEGORIES;
  const custom = type === "INCOME"
    ? (state.settings.customIncomeCategories || [])
    : (state.settings.customExpenseCategories || []);
  return [...base, ...custom.filter((c) => !base.includes(c))];
}

function isCustomCategory(type, name) {
  const custom = type === "INCOME"
    ? (state.settings.customIncomeCategories || [])
    : (state.settings.customExpenseCategories || []);
  return custom.includes(name);
}

function renderModalCategories() {
  const cats = getCategoriesForType(modalTxType);
  if (!cats.includes(modalSelectedCategory)) modalSelectedCategory = cats[0];
  const container = document.getElementById("modalCategories");
  const chipsHtml = cats.map((c) => {
    const isCustom = isCustomCategory(modalTxType, c);
    const removeSpan = isCustom
      ? `<span class="chip-remove" data-remove-cat="${escapeHtml(c)}" title="Remove">×</span>`
      : "";
    return `<button type="button" class="chip ${c === modalSelectedCategory ? "active" : ""}" data-cat="${escapeHtml(c)}">${escapeHtml(c)}${removeSpan}</button>`;
  }).join("");

  container.innerHTML = chipsHtml + `<button type="button" class="chip chip-add" id="btnToggleCustomCat">+ Custom</button>`;

  container.querySelectorAll(".chip[data-cat]").forEach((btn) => {
    btn.addEventListener("click", (e) => {
      const removeEl = e.target.closest(".chip-remove");
      if (removeEl) {
        e.stopPropagation();
        const nameToRemove = removeEl.getAttribute("data-remove-cat");
        if (modalTxType === "INCOME") {
          state.settings.customIncomeCategories = (state.settings.customIncomeCategories || []).filter((x) => x !== nameToRemove);
        } else {
          state.settings.customExpenseCategories = (state.settings.customExpenseCategories || []).filter((x) => x !== nameToRemove);
        }
        saveState();
        if (modalSelectedCategory === nameToRemove) {
          modalSelectedCategory = getCategoriesForType(modalTxType)[0];
        }
        renderModalCategories();
        showSnackbar(`"${nameToRemove}" removed`);
        return;
      }
      modalSelectedCategory = btn.getAttribute("data-cat");
      renderModalCategories();
    });
  });

  document.getElementById("btnToggleCustomCat").addEventListener("click", () => {
    const row = document.getElementById("customCatRow");
    const isOpen = row.style.display !== "none";
    row.style.display = isOpen ? "none" : "flex";
    if (!isOpen) {
      document.getElementById("inputCustomCat").focus();
    }
  });
}

function setModalType(type) {
  modalTxType = type;
  const chipIn = document.getElementById("chipIncome");
  const chipEx = document.getElementById("chipExpense");
  chipIn.className = `type-chip ${type === "INCOME" ? "active-income" : ""}`;
  chipEx.className = `type-chip ${type === "EXPENSE" ? "active-expense" : ""}`;
  renderModalCategories();
}

function openTxModal(type = "EXPENSE", existing = null) {
  editingTxId = existing ? existing.id : null;
  document.getElementById("txModalTitle").textContent = existing ? "Edit Transaction" : "Add Transaction";
  document.getElementById("btnSaveTx").textContent = existing ? "Update" : "Save";
  document.getElementById("btnDeleteTx").style.display = existing ? "inline-block" : "none";
  document.getElementById("customCatRow").style.display = "none";
  document.getElementById("inputCustomCat").value = "";

  modalSelectedCategory = existing ? existing.category : (type === "INCOME" ? INCOME_CATEGORIES[0] : EXPENSE_CATEGORIES[0]);
  setModalType(existing ? existing.type : type);

  document.getElementById("inputAmount").value = existing ? existing.amount : "";
  document.getElementById("inputNote").value = existing ? existing.note : "";

  const rawBox = document.getElementById("rawSmsBox");
  if (existing && existing.rawSms) {
    rawBox.style.display = "block";
    document.getElementById("rawSmsSender").textContent = existing.smsSender || "Bank";
    document.getElementById("rawSmsText").textContent = existing.rawSms;
  } else {
    rawBox.style.display = "none";
  }

  showModal("txModal");
}

function updateSmsPreview() {
  const body = document.getElementById("smsInputBody").value;
  const parsed = parsePeoplesBankSms(body);
  const preview = document.getElementById("smsParsePreview");
  const btnAdd = document.getElementById("btnAddParsedSms");
  if (parsed) {
    preview.innerHTML = `
      <strong class="${parsed.type === "INCOME" ? "income-color" : "expense-color"}">✓ Matched (${parsed.type})</strong><br/>
      Amount: <strong>${formatLkr(parsed.amount)}</strong><br/>
      Balance: <strong>${parsed.availableBalance != null ? formatLkr(parsed.availableBalance) : "Not found"}</strong><br/>
      Category: ${escapeHtml(parsed.category)}<br/>
      Note: ${escapeHtml(parsed.note)}
    `;
    btnAdd.disabled = false;
  } else {
    preview.innerHTML = `<span class="expense-color">Could not parse this SMS as a credit/debit alert.</span>`;
    btnAdd.disabled = true;
  }
}

// ===== Sample Data =====
function loadSampleData() {
  const now = Date.now();
  const h = 3600 * 1000;
  state.transactions = [
    {
      id: now - 1,
      type: "INCOME",
      amount: 85000,
      category: "Salary",
      note: "People's Bank Salary (****4821)",
      timestamp: now - h * 72,
      source: "SMS",
      bankBalanceAfter: 112450,
      smsSender: "PEOPLES",
      rawSms: "Your A/C XXXXX4821 has been credited with LKR 85,000.00 Salary on 23/12/2026. Avail Bal: LKR 112,450.00"
    },
    {
      id: now - 2,
      type: "EXPENSE",
      amount: 4250,
      category: "Card Payment",
      note: "KEELLS SUPER (****4821)",
      timestamp: now - h * 36,
      source: "SMS",
      bankBalanceAfter: 108200,
      smsSender: "PEOPLES",
      rawSms: "POS purchase of LKR 4,250.00 at KEELLS SUPER from A/C XXXX4821. Avl Bal: LKR 108,200.00"
    },
    {
      id: now - 3,
      type: "EXPENSE",
      amount: 5000,
      category: "ATM / Cash",
      note: "People's Bank ATM / Cash (****4821)",
      timestamp: now - h * 18,
      source: "SMS",
      bankBalanceAfter: 103200,
      smsSender: "PBANK",
      rawSms: "ATM withdrawal of LKR 5,000.00 from A/C XXXX4821 on 25/12/2026. Avail Bal: LKR 103,200.00"
    },
    {
      id: now - 4,
      type: "INCOME",
      amount: 12000,
      category: "Freelance",
      note: "Web design advance (cash)",
      timestamp: now - h * 6,
      source: "MANUAL"
    },
    {
      id: now - 5,
      type: "EXPENSE",
      amount: 850,
      category: "Food",
      note: "Lunch & tea",
      timestamp: now - h * 2,
      source: "MANUAL"
    }
  ];
  state.loans = [
    {
      id: now - 101,
      type: "GIVEN",
      person: "Kasun",
      amount: 10000,
      paidAmount: 2500,
      dueDate: "2027-01-05",
      note: "Phone repair walata dunna",
      timestamp: now - h * 120
    },
    {
      id: now - 102,
      type: "GIVEN",
      person: "Nimal",
      amount: 5000,
      paidAmount: 0,
      dueDate: "2027-01-10",
      note: "Bus ticket & lunch",
      timestamp: now - h * 48
    }
  ];
  saveState();
  renderAll();
  showSnackbar("Sample People's Bank data loaded!");
}

// ===== JSON Backup & Restore =====
function downloadJsonBackup() {
  const payload = {
    app: "PB Wallet",
    version: 2,
    exportedAt: new Date().toISOString(),
    settings: state.settings,
    transactions: state.transactions,
    loans: state.loans || []
  };
  const dateTag = new Date().toISOString().slice(0, 10);
  const blob = new Blob([JSON.stringify(payload, null, 2)], { type: "application/json;charset=utf-8;" });
  const a = document.createElement("a");
  a.href = URL.createObjectURL(blob);
  a.download = `pb-wallet-backup-${dateTag}.json`;
  a.click();
  URL.revokeObjectURL(a.href);
  showSnackbar(`Backup saved (${state.transactions.length} transactions)!`);
}

function handleRestoreFile(file) {
  if (!file) return;
  const reader = new FileReader();
  reader.onload = () => {
    try {
      const parsed = JSON.parse(String(reader.result || ""));
      if (!parsed || !Array.isArray(parsed.transactions)) {
        showSnackbar("Invalid backup file! PB Wallet JSON file ekak select karanna.");
        return;
      }
      const count = parsed.transactions.length;
      if (!confirm(`Me backup eke ${count} transactions thiyanawa. Dan thiyena data replace karala restore karannada?`)) {
        return;
      }
      state = {
        settings: { ...defaultState().settings, ...(parsed.settings || {}) },
        transactions: parsed.transactions,
        loans: Array.isArray(parsed.loans) ? parsed.loans : []
      };
      saveState();
      renderAll();
      showSnackbar(`Backup restored! (${count} transactions)`);
    } catch {
      showSnackbar("Backup file eka read karanna bari una (corrupt JSON).");
    }
  };
  reader.readAsText(file);
}

// ===== App Lock (4-digit PIN) =====
let enteredPin = "";

function hashPin(pin) {
  // Simple deterministic obfuscation for localStorage (works offline & file://)
  let h = 2166136261;
  const s = `pbwallet_v1:${pin}`;
  for (let i = 0; i < s.length; i++) {
    h ^= s.charCodeAt(i);
    h = Math.imul(h, 16777619);
  }
  return (h >>> 0).toString(16);
}

function showLockScreen() {
  enteredPin = "";
  updatePinDots();
  document.getElementById("lockMessage").textContent = "4-digit PIN eka enter karanna";
  document.getElementById("lockOverlay").classList.add("show");
}

function hideLockScreen() {
  enteredPin = "";
  document.getElementById("lockOverlay").classList.remove("show");
}

function updatePinDots() {
  const dots = document.querySelectorAll("#pinDots span");
  dots.forEach((d, idx) => d.classList.toggle("filled", idx < enteredPin.length));
}

function handleKeypadPress(key) {
  if (key === "back") {
    enteredPin = enteredPin.slice(0, -1);
    updatePinDots();
    return;
  }
  if (enteredPin.length >= 4) return;
  enteredPin += key;
  updatePinDots();
  if (enteredPin.length === 4) {
    setTimeout(() => {
      if (hashPin(enteredPin) === state.settings.appLockPin) {
        hideLockScreen();
      } else {
        const dotsWrap = document.getElementById("pinDots");
        dotsWrap.classList.add("shake");
        document.getElementById("lockMessage").textContent = "Wrong PIN! Aaye try karanna";
        setTimeout(() => {
          dotsWrap.classList.remove("shake");
          enteredPin = "";
          updatePinDots();
        }, 400);
      }
    }, 100);
  }
}

// ===== Export CSV =====
function exportCsv() {
  const rows = [
    ["Date", "Type", "Amount (LKR)", "Category", "Source", "Bank Balance", "Note"]
  ];
  state.transactions.forEach((t) => {
    rows.push([
      new Date(t.timestamp).toISOString().slice(0, 16).replace("T", " "),
      t.type,
      t.amount,
      t.category,
      t.source,
      t.bankBalanceAfter ?? "",
      (t.note || "").replace(/"/g, '""')
    ]);
  });
  const csv = rows.map((r) => r.map((v) => `"${v}"`).join(",")).join("\n");
  const blob = new Blob([csv], { type: "text/csv;charset=utf-8;" });
  const a = document.createElement("a");
  a.href = URL.createObjectURL(blob);
  a.download = "pb-wallet-transactions.csv";
  a.click();
  URL.revokeObjectURL(a.href);
  showSnackbar("CSV exported!");
}

// ===== Wire Events =====
function init() {
  // Status bar clock
  const updateClock = () => {
    const d = new Date();
    document.getElementById("statusTime").textContent =
      d.toLocaleTimeString("en-GB", { hour: "2-digit", minute: "2-digit" });
  };
  updateClock();
  setInterval(updateClock, 30000);

  // Nav tabs
  document.querySelectorAll(".nav-item").forEach((btn) => {
    btn.addEventListener("click", () => switchTab(btn.getAttribute("data-tab")));
  });

  document.getElementById("btnSeeAll").addEventListener("click", () => switchTab("history"));
  document.getElementById("btnFixLoanExpenses").addEventListener("click", () => {
    const before = state.transactions.length;
    state.transactions = state.transactions.filter((t) => !(t.category === "Loan Given" && t.type === "EXPENSE"));
    const removed = before - state.transactions.length;
    saveState();
    renderAll();
    showSnackbar(`Fixed! Removed ${removed} auto Naya expense(s).`);
  });
  document.getElementById("btnQuickIncome").addEventListener("click", () => openTxModal("INCOME"));
  document.getElementById("btnQuickExpense").addEventListener("click", () => openTxModal("EXPENSE"));
  document.getElementById("fabAdd").addEventListener("click", () => {
    if (currentTab === "loans") openLoanModal("GIVEN");
    else openTxModal("EXPENSE");
  });

  // Home & Tab Loan controls
  document.getElementById("homeLoanCard").addEventListener("click", (e) => {
    if (e.target.id === "btnHomeAddLoan") return;
    switchTab("loans");
  });
  document.getElementById("btnHomeAddLoan").addEventListener("click", (e) => {
    e.stopPropagation();
    openLoanModal("GIVEN");
  });
  document.getElementById("btnTabAddLoan").addEventListener("click", () => openLoanModal("GIVEN"));

  document.getElementById("chipLoanGiven").addEventListener("click", () => setLoanModalType("GIVEN"));
  document.getElementById("chipLoanBorrowed").addEventListener("click", () => setLoanModalType("BORROWED"));

  document.getElementById("btnSaveLoan").addEventListener("click", () => {
    const person = document.getElementById("inputLoanPerson").value.trim();
    const amount = parseFloat(document.getElementById("inputLoanAmount").value);
    const dueDate = document.getElementById("inputLoanDue").value || "";
    const note = document.getElementById("inputLoanNote").value.trim();
    const addTx = document.getElementById("chkLoanAddTx").checked;

    if (!person) {
      showSnackbar("Person name ekak liyanna!");
      return;
    }
    if (!amount || amount <= 0) {
      showSnackbar("Enter a valid amount!");
      return;
    }

    if (editingLoanId != null) {
      const idx = state.loans.findIndex((l) => String(l.id) === String(editingLoanId));
      if (idx >= 0) {
        state.loans[idx] = { ...state.loans[idx], type: loanModalType, person, amount, dueDate, note };
      }
      showSnackbar("Naya updated!");
    } else {
      state.loans = Array.isArray(state.loans) ? state.loans : [];
      state.loans.push({
        id: Date.now() + Math.floor(Math.random() * 1000),
        type: loanModalType,
        person,
        amount,
        paidAmount: 0,
        dueDate,
        note,
        timestamp: Date.now()
      });
      if (addTx) {
        state.transactions.push({
          id: Date.now() + Math.floor(Math.random() * 1000) + 1,
          type: loanModalType === "GIVEN" ? "EXPENSE" : "INCOME",
          amount,
          category: loanModalType === "GIVEN" ? "Loan Given" : "Loan Received",
          note: loanModalType === "GIVEN" ? `Naya dunna: ${person}` : `Naya gaththa: ${person}`,
          timestamp: Date.now(),
          source: "MANUAL"
        });
      }
      showSnackbar(loanModalType === "GIVEN" ? `Naya dunna: ${person}` : `Naya gaththa: ${person}`);
    }
    saveState();
    closeModals();
    renderAll();
  });

  document.getElementById("btnDeleteLoan").addEventListener("click", () => {
    if (editingLoanId == null) return;
    state.loans = state.loans.filter((l) => String(l.id) !== String(editingLoanId));
    saveState();
    closeModals();
    renderAll();
    showSnackbar("Naya deleted");
  });

  document.getElementById("btnSaveRepay").addEventListener("click", () => {
    const loan = state.loans.find((l) => String(l.id) === String(repayLoanId));
    if (!loan) return;
    const payAmt = parseFloat(document.getElementById("inputRepayAmount").value);
    const addTx = document.getElementById("chkRepayAddTx").checked;
    const rem = Math.max(0, loan.amount - (loan.paidAmount || 0));
    if (!payAmt || payAmt <= 0) {
      showSnackbar("Enter a valid payment amount!");
      return;
    }
    const applied = Math.min(payAmt, rem);
    loan.paidAmount = Number(((loan.paidAmount || 0) + applied).toFixed(2));
    if (addTx) {
      state.transactions.push({
        id: Date.now() + Math.floor(Math.random() * 1000),
        type: loan.type === "GIVEN" ? "INCOME" : "EXPENSE",
        amount: applied,
        category: loan.type === "GIVEN" ? "Loan Repaid" : "Loan Paid",
        note: loan.type === "GIVEN" ? `${loan.person} gen naya labuna` : `${loan.person} ta naya gewuwa`,
        timestamp: Date.now(),
        source: "MANUAL"
      });
    }
    saveState();
    closeModals();
    renderAll();
    showSnackbar(loan.amount - loan.paidAmount <= 0.009 ? `${loan.person} settled! ✓` : `Recorded ${formatLkr(applied)}`);
  });

  document.querySelectorAll("#loanFilterChips .chip").forEach((chip) => {
    chip.addEventListener("click", () => {
      loanFilter = chip.getAttribute("data-loan-filter");
      document.querySelectorAll("#loanFilterChips .chip").forEach((c) => c.classList.remove("active"));
      chip.classList.add("active");
      renderAll();
    });
  });

  document.getElementById("modeBadge").addEventListener("click", () => {
    state.settings.autoSmsEnabled = !state.settings.autoSmsEnabled;
    saveState();
    renderAll();
    showSnackbar(state.settings.autoSmsEnabled ? "SMS Auto-Track ON" : "Manual Mode (SMS Auto-Track OFF)");
  });

  document.getElementById("themeToggleBtn").addEventListener("click", () => {
    state.settings.darkMode = !state.settings.darkMode;
    saveState();
    renderAll();
  });

  // Modals close
  document.querySelectorAll("[data-close-modal]").forEach((btn) => btn.addEventListener("click", closeModals));
  document.getElementById("modalOverlay").addEventListener("click", (e) => {
    if (e.target.id === "modalOverlay") closeModals();
  });

  // Add/Edit tx
  document.getElementById("chipIncome").addEventListener("click", () => setModalType("INCOME"));
  document.getElementById("chipExpense").addEventListener("click", () => setModalType("EXPENSE"));

  const addCustomCategory = () => {
    const input = document.getElementById("inputCustomCat");
    const name = input.value.trim();
    if (!name) {
      showSnackbar("Category name ekak liyanna!");
      return;
    }
    const existingCats = getCategoriesForType(modalTxType).map((c) => c.toLowerCase());
    if (existingCats.includes(name.toLowerCase())) {
      modalSelectedCategory = getCategoriesForType(modalTxType).find((c) => c.toLowerCase() === name.toLowerCase());
      input.value = "";
      document.getElementById("customCatRow").style.display = "none";
      renderModalCategories();
      return;
    }
    if (modalTxType === "INCOME") {
      state.settings.customIncomeCategories = [...(state.settings.customIncomeCategories || []), name];
    } else {
      state.settings.customExpenseCategories = [...(state.settings.customExpenseCategories || []), name];
    }
    saveState();
    modalSelectedCategory = name;
    input.value = "";
    document.getElementById("customCatRow").style.display = "none";
    renderModalCategories();
    showSnackbar(`"${name}" category ekathu kala!`);
  };

  document.getElementById("btnAddCustomCat").addEventListener("click", addCustomCategory);
  document.getElementById("inputCustomCat").addEventListener("keydown", (e) => {
    if (e.key === "Enter") {
      e.preventDefault();
      addCustomCategory();
    }
  });

  document.getElementById("btnSaveTx").addEventListener("click", () => {
    const amount = parseFloat(document.getElementById("inputAmount").value);
    const note = document.getElementById("inputNote").value.trim() || modalSelectedCategory;
    if (!amount || amount <= 0) {
      showSnackbar("Enter a valid amount!");
      return;
    }
    if (editingTxId != null) {
      const idx = state.transactions.findIndex((t) => String(t.id) === String(editingTxId));
      if (idx >= 0) {
        state.transactions[idx] = {
          ...state.transactions[idx],
          type: modalTxType,
          amount,
          category: modalSelectedCategory,
          note
        };
      }
      showSnackbar("Updated successfully");
    } else {
      state.transactions.push({
        id: Date.now() + Math.floor(Math.random() * 1000),
        type: modalTxType,
        amount,
        category: modalSelectedCategory,
        note,
        timestamp: Date.now(),
        source: "MANUAL"
      });
      showSnackbar(modalTxType === "INCOME" ? "Income added! (Adayama)" : "Expense added! (Viyadama)");
    }
    saveState();
    closeModals();
    renderAll();
  });

  document.getElementById("btnDeleteTx").addEventListener("click", () => {
    if (editingTxId == null) return;
    state.transactions = state.transactions.filter((t) => String(t.id) !== String(editingTxId));
    saveState();
    closeModals();
    renderAll();
    showSnackbar("Deleted");
  });

  // SMS Modal
  const openSms = () => {
    updateSmsPreview();
    showModal("smsModal");
  };
  document.getElementById("btnOpenSmsModal").addEventListener("click", openSms);
  document.getElementById("btnTestSmsSettings").addEventListener("click", openSms);
  document.getElementById("smsInputBody").addEventListener("input", updateSmsPreview);

  document.getElementById("sampleCreditBtn").addEventListener("click", () => {
    document.getElementById("smsInputBody").value =
      "Your A/C XXXXX1234 has been credited with LKR 25,000.00 on 26/12/2026. Avail Bal: LKR 75,450.00";
    updateSmsPreview();
  });
  document.getElementById("sampleAtmBtn").addEventListener("click", () => {
    document.getElementById("smsInputBody").value =
      "ATM withdrawal of LKR 5,000.00 from A/C XXXX1234 on 26/12/2026. Avail Bal: LKR 70,450.00";
    updateSmsPreview();
  });
  document.getElementById("samplePosBtn").addEventListener("click", () => {
    document.getElementById("smsInputBody").value =
      "POS purchase of LKR 2,350.00 at CARGILLS FOOD CITY from A/C XXXX1234. Avl Bal: LKR 68,100.00";
    updateSmsPreview();
  });

  document.getElementById("btnAddParsedSms").addEventListener("click", () => {
    const body = document.getElementById("smsInputBody").value.trim();
    const sender = document.getElementById("smsInputSender").value.trim() || "PEOPLES";
    const parsed = parsePeoplesBankSms(body);
    if (!parsed) return;
    state.transactions.push({
      id: Date.now() + Math.floor(Math.random() * 1000),
      type: parsed.type,
      amount: parsed.amount,
      category: parsed.category,
      note: parsed.note,
      timestamp: Date.now(),
      source: "SMS",
      bankBalanceAfter: parsed.availableBalance,
      smsSender: sender,
      rawSms: body
    });
    saveState();
    closeModals();
    renderAll();
    showSnackbar(`SMS added: ${parsed.type === "INCOME" ? "+" : "-"}${formatLkr(parsed.amount)}`);
  });

  // History Search & Filters
  document.getElementById("historySearch").addEventListener("input", renderAll);
  document.getElementById("historySearchClear").addEventListener("click", () => {
    document.getElementById("historySearch").value = "";
    renderAll();
  });
  document.querySelectorAll("#historyFilterChips .chip").forEach((chip) => {
    chip.addEventListener("click", () => {
      historyFilter = chip.getAttribute("data-filter");
      document.querySelectorAll("#historyFilterChips .chip").forEach((c) => c.classList.remove("active"));
      chip.classList.add("active");
      renderAll();
    });
  });

  // Settings Toggles & Modals
  document.getElementById("toggleAutoSms").addEventListener("change", (e) => {
    state.settings.autoSmsEnabled = e.target.checked;
    saveState();
    renderAll();
  });
  document.getElementById("togglePreferSmsBalance").addEventListener("change", (e) => {
    state.settings.preferLatestSmsBalance = e.target.checked;
    saveState();
    renderAll();
  });
  document.getElementById("toggleDarkMode").addEventListener("change", (e) => {
    state.settings.darkMode = e.target.checked;
    saveState();
    renderAll();
  });

  document.getElementById("btnEditOpening").addEventListener("click", () => {
    document.getElementById("inputOpening").value = state.settings.openingBalance;
    showModal("openingModal");
  });
  document.getElementById("btnSaveOpening").addEventListener("click", () => {
    state.settings.openingBalance = parseFloat(document.getElementById("inputOpening").value) || 0;
    saveState();
    closeModals();
    renderAll();
    showSnackbar("Opening balance updated");
  });

  document.getElementById("btnEditSenders").addEventListener("click", () => {
    document.getElementById("inputSenders").value = state.settings.customSenders;
    showModal("sendersModal");
  });
  document.getElementById("btnSaveSenders").addEventListener("click", () => {
    state.settings.customSenders = document.getElementById("inputSenders").value.trim() || "PEOPLES,PB";
    saveState();
    closeModals();
    renderAll();
    showSnackbar("Bank sender IDs saved");
  });

  document.getElementById("btnLoadSamples").addEventListener("click", loadSampleData);

  // App Lock controls
  const openPinSetupModal = (title) => {
    document.getElementById("pinModalTitle").textContent = title;
    document.getElementById("inputNewPin").value = "";
    document.getElementById("inputConfirmPin").value = "";
    showModal("pinModal");
  };

  document.getElementById("toggleAppLock").addEventListener("change", (e) => {
    if (e.target.checked) {
      e.target.checked = false; // Enable only after valid PIN is saved
      openPinSetupModal("Set 4-Digit PIN");
    } else {
      state.settings.appLockEnabled = false;
      state.settings.appLockPin = "";
      saveState();
      renderAll();
      showSnackbar("App Lock disabled");
    }
  });

  document.getElementById("btnChangePin").addEventListener("click", () => {
    openPinSetupModal("Change 4-Digit PIN");
  });

  document.getElementById("btnSavePin").addEventListener("click", () => {
    const p1 = document.getElementById("inputNewPin").value.trim();
    const p2 = document.getElementById("inputConfirmPin").value.trim();
    if (!/^\d{4}$/.test(p1)) {
      showSnackbar("Ilakkam 4ka (0-9) PIN ekak danna!");
      return;
    }
    if (p1 !== p2) {
      showSnackbar("PIN deka match wenne naha!");
      return;
    }
    state.settings.appLockPin = hashPin(p1);
    state.settings.appLockEnabled = true;
    saveState();
    closeModals();
    renderAll();
    showSnackbar("App Lock ON! PIN saved.");
  });

  document.getElementById("btnLockNow").addEventListener("click", () => {
    if (state.settings.appLockEnabled && state.settings.appLockPin) {
      showLockScreen();
    }
  });

  document.querySelectorAll("#pinKeypad button[data-key]").forEach((btn) => {
    btn.addEventListener("click", () => handleKeypadPress(btn.getAttribute("data-key")));
  });

  document.getElementById("btnBackupJson").addEventListener("click", downloadJsonBackup);
  const restoreInput = document.getElementById("restoreFileInput");
  document.getElementById("btnRestoreJson").addEventListener("click", () => {
    restoreInput.value = "";
    restoreInput.click();
  });
  restoreInput.addEventListener("change", (e) => {
    const file = e.target.files && e.target.files[0];
    if (file) handleRestoreFile(file);
  });
  document.getElementById("btnExportCsv").addEventListener("click", exportCsv);
  document.getElementById("btnClearAll").addEventListener("click", () => {
    if (confirm("Okkoma transactions, naya & opening balance zero (clear) karannada?")) {
      state.transactions = [];
      state.loans = [];
      state.settings.openingBalance = 0;
      saveState();
      renderAll();
      showSnackbar("App eka Rs. 0.00 walata reset kala!");
    }
  });

  // Preload sample data on very first open so user immediately sees the phone UI!
  if (!localStorage.getItem(STORAGE_KEY)) {
    loadSampleData();
  } else {
    renderAll();
  }

  // Show App Lock screen on startup if enabled
  if (state.settings.appLockEnabled && state.settings.appLockPin) {
    showLockScreen();
  }
}

init();
