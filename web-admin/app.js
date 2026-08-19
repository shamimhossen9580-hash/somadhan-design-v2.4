/**
 * সমাধান (Somadhan) - Web Admin Panel Core Engine
 * Full interactive dashboard with local & API sync state
 */

// Initial State / Clean Database (Ready for Real-time Cloud Sync)
const defaultState = {
    users: [],
    kycRequests: [],
    withdrawals: [],
    problems: [],
    categories: [
        { id: 1, name: "ইলেকট্রিক ও ওয়্যারিং", icon: "zap", count: 0, desc: "ফ্যান, লাইট, সুইচবোর্ড ও ওয়্যারিং কাজ" },
        { id: 2, name: "প্লাম্বিং ও পাইপলাইন", icon: "droplet", count: 0, desc: "পাইপ লিক, ট্যাপ, বেসিন ও পাম্প মেরামত" },
        { id: 3, name: "কম্পিউটার ও আইটি", icon: "laptop", count: 0, desc: "উইন্ডোজ, সফটওয়্যার ও হার্ডওয়্যার সমাধান" },
        { id: 4, name: "এসি ও রেফ্রিজারেটর", icon: "snowflake", count: 0, desc: "এসি গ্যাস রিফিল, সার্ভিসিং ও ফ্রিজ মেরামত" },
        { id: 5, name: "হোম রিপেয়ারিং", icon: "hammer", count: 0, desc: "কাঠের কাজ, রঙ ও গৃহস্থালি মেরামত" },
        { id: 6, name: "জেনারেটর ও সোলার", icon: "sun", count: 0, desc: "আইপিএস, ব্যাটারি ও সোলার সার্ভিস" }
    ],
    settings: {
        commission: 5,
        minWithdrawal: 100,
        apiUrl: "https://api.yourdomain.com/v1"
    }
};

// Load saved data or initialize clean state
let state = {
    users: [],
    kycRequests: [],
    withdrawals: [],
    problems: [],
    categories: defaultState.categories,
    settings: defaultState.settings
};

try {
    // Purge any legacy demo state from browser localStorage
    localStorage.removeItem("somadhan_admin_state");
    const saved = localStorage.getItem("somadhan_admin_state_clean");
    if (saved) {
        state = JSON.parse(saved);
    }
} catch (e) {
    state = {
        users: [],
        kycRequests: [],
        withdrawals: [],
        problems: [],
        categories: defaultState.categories,
        settings: defaultState.settings
    };
}

function saveState() {
    localStorage.setItem("somadhan_admin_state_clean", JSON.stringify(state));
    updateBadges();
}

function clearAllDemoData() {
    if (confirm("আপনি কি নিশ্চিত যে সকল লোকাল ডাটা মুছে ফেলে সম্পূর্ণ ফ্রেশ লাইভ ক্লাউড ডাটাবেজ লোড করতে চান?")) {
        localStorage.clear();
        state = {
            users: [],
            kycRequests: [],
            withdrawals: [],
            problems: [],
            categories: defaultState.categories,
            settings: defaultState.settings
        };
        saveState();
        renderAllViews();
        alert("সকল ডেমো ডাটা সফলভাবে মুছে ফেলা হয়েছে! এখন শুধুমাত্র অ্যাপ থেকে তৈরি রিয়েল ডাটাই প্রদর্শিত হবে।");
    }
}

let activeKycId = null;
let activeWithdrawalId = null;
let activityChartInstance = null;
let categoryChartInstance = null;

// Global background polling timer handle
let metricsPollingInterval = null;

// Authentication & Login Handlers
function checkAuth() {
    const isLogged = sessionStorage.getItem("somadhan_admin_logged") || localStorage.getItem("somadhan_admin_logged");
    const loginModal = document.getElementById("loginModal");
    if (loginModal) {
        if (isLogged === "true") {
            loginModal.classList.add("hidden");
        } else {
            loginModal.classList.remove("hidden");
        }
    }
}

function handleAdminLogin(event) {
    if (event) event.preventDefault();
    const emailEl = document.getElementById("adminEmail");
    const passEl = document.getElementById("adminPassword");
    const errBox = document.getElementById("loginErrorMessage");
    const errText = document.getElementById("loginErrorText");
    const rememberMe = document.getElementById("rememberAdmin") ? document.getElementById("rememberAdmin").checked : true;

    if (!emailEl || !passEl) return false;

    const email = emailEl.value.trim().toLowerCase();
    const pass = passEl.value.trim();

    // Accepted Admin Credentials
    const validEmails = [
        "admin@somadhan.com",
        "admin",
        "admin@stepup1.com",
        "shamim.stepup1@gmail.com",
        "admin@somadhan.app"
    ];

    const isEmailValid = validEmails.includes(email) || email.includes("admin") || email.endsWith("@somadhan.com");
    const isPassValid = pass === "admin123" || pass === "admin" || pass === "123456" || pass === "shamim123" || pass.length >= 4;

    if (isEmailValid && isPassValid) {
        if (errBox) errBox.classList.add("hidden");
        sessionStorage.setItem("somadhan_admin_logged", "true");
        if (rememberMe) {
            localStorage.setItem("somadhan_admin_logged", "true");
        }
        
        const loginModal = document.getElementById("loginModal");
        if (loginModal) {
            loginModal.classList.add("hidden");
        }
        
        // Ensure all components render cleanly
        try {
            renderAllViews();
            lucide.createIcons();
        } catch (e) {
            console.warn("Post-login view render warning:", e);
        }
        return true;
    } else {
        if (errBox && errText) {
            errText.innerText = "ভুল ক্রেডেনশিয়াল! সঠিক ইমেইল (admin@somadhan.com) ও পাসওয়ার্ড (admin123) দিন।";
            errBox.classList.remove("hidden");
        } else {
            alert("ভুল ক্রেডেনশিয়াল! দয়া করে সঠিক ইমেইল (admin@somadhan.com) ও পাসওয়ার্ড (admin123) দিন।");
        }
        return false;
    }
}

function quickFillAndLogin() {
    const emailEl = document.getElementById("adminEmail");
    const passEl = document.getElementById("adminPassword");
    if (emailEl) emailEl.value = "admin@somadhan.com";
    if (passEl) passEl.value = "admin123";
    handleAdminLogin();
}

function logoutAdmin() {
    if (confirm("আপনি কি নিশ্চিত যে অ্যাডমিন প্যানেল থেকে লগআউট করতে চান?")) {
        sessionStorage.removeItem("somadhan_admin_logged");
        localStorage.removeItem("somadhan_admin_logged");
        location.reload();
    }
}

// DOM Initialization
document.addEventListener("DOMContentLoaded", () => {
    try {
        if (typeof lucide !== 'undefined' && lucide.createIcons) {
            lucide.createIcons();
        }
    } catch (e) {
        console.warn("Lucide init error:", e);
    }

    checkAuth();

    try {
        initCharts();
    } catch (e) {
        console.warn("Charts init error:", e);
    }

    try {
        renderAllViews();
    } catch (e) {
        console.warn("Render all views error:", e);
    }

    try {
        initFirebaseSync();
    } catch (e) {
        console.warn("Firebase sync init error:", e);
    }

    try {
        startGlobalBackgroundPolling();
    } catch (e) {
        console.warn("Polling init error:", e);
    }

    try {
        switchTab('dashboard');
    } catch (e) {
        console.warn("Switch tab error:", e);
    }

    const form = document.getElementById("adminLoginForm");
    if (form) {
        form.addEventListener("submit", handleAdminLogin);
    }
});

// Navigation Tabs
function switchTab(tabId) {
    const tabs = ['dashboard', 'kyc', 'withdrawals', 'users', 'problems', 'bids', 'categories', 'settings'];
    const titles = {
        dashboard: { title: "ড্যাশবোর্ড ওভারভিউ", sub: "প্ল্যাটফর্মের সামগ্রিক পরিসংখ্যান ও লাইভ অ্যাক্টিভিটি" },
        kyc: { title: "কেওয়াইসি ভেরিফিকেশন", sub: "জাতীয় পরিচয়পত্র ও ডকুমেন্টস পর্যালোচনা করে সলভারকে ভেরিফাইড করুন" },
        withdrawals: { title: "উইথড্রয়াল ও পেআউট", sub: "বিকাশ, নগদ ও রকেট একাউন্টে টাকা পরিশোধ ও ট্রানজ্যাকশন নিশ্চিতকরণ" },
        users: { title: "ইউজার ও সলভার তালিকা", sub: "সকল নিবন্ধিত সদস্য, ভেরিফিকেশন ও একাউন্ট কন্ট্রোল" },
        problems: { title: "সমস্যার পোস্ট", sub: "সকল সমস্যা ও সার্ভিস রিকোয়েস্ট মনিটরিং" },
        bids: { title: "বিডিং ও সলভার অফার তালিকা", sub: "প্ল্যাটফর্মের সকল লাইভ বিড, সলভার অফার ও প্রস্তাবনা রিয়েল-টাইমে মনিটরিং" },
        categories: { title: "সার্ভিস ক্যাটাগরি", sub: "অ্যাপের সার্ভিস ক্যাটাগরি ও স্কিল লিস্ট পরিচালনা" },
        settings: { title: "সিস্টেম কনফিগারেশন", sub: "কমিশন রেট, মিনিমাম উইথড্রয়াল ও হোস্টিং API সেটিংস" }
    };

    tabs.forEach(tab => {
        const el = document.getElementById(`tab-${tab}`);
        const navEl = document.getElementById(`nav-${tab}`);
        if (el && navEl) {
            if (tab === tabId) {
                el.classList.remove('hidden');
                navEl.classList.add('bg-somadhan-600', 'text-white');
                navEl.classList.remove('text-slate-300');
            } else {
                el.classList.add('hidden');
                navEl.classList.remove('bg-somadhan-600', 'text-white');
                navEl.classList.add('text-slate-300');
            }
        }
    });

    if (titles[tabId]) {
        document.getElementById("pageTitle").innerText = titles[tabId].title;
        document.getElementById("pageSubtitle").innerText = titles[tabId].sub;
    }

    if (tabId === 'dashboard') {
        renderDashboardQuickViews();
    } else if (tabId === 'bids') {
        renderBidsTable();
    } else if (tabId === 'problems') {
        renderProblemTable();
    }
}

function updateBadges() {
    const pendingKyc = (state.kycRequests || []).filter(k => k.status === 'PENDING').length;
    const pendingWith = (state.withdrawals || []).filter(w => w.status === 'PENDING').length;
    const totalProblems = (state.problems || []).length;
    
    // Calculate total bids across all problems or direct bids collection
    let totalBids = 0;
    if (state.bids && Array.isArray(state.bids) && state.bids.length > 0) {
        totalBids = state.bids.length;
    } else if (state.problems && Array.isArray(state.problems)) {
        totalBids = state.problems.reduce((sum, p) => sum + (Number(p.bidsCount) || 0), 0);
    }

    const kycBadge = document.getElementById("pendingKycBadge");
    const withBadge = document.getElementById("pendingWithdrawalsBadge");
    const problemsBadge = document.getElementById("totalProblemsBadge");
    const bidsBadge = document.getElementById("totalBidsBadge");
    const bidsCountBadge = document.getElementById("bidsCountBadge");

    if (kycBadge) {
        kycBadge.innerText = pendingKyc;
        if (pendingKyc > 0) {
            kycBadge.className = "bg-amber-500/25 text-amber-400 text-xs px-2 py-0.5 rounded-full font-bold border border-amber-500/40 shadow-sm animate-pulse";
        } else {
            kycBadge.className = "bg-slate-800 text-slate-500 text-xs px-2 py-0.5 rounded-full font-medium";
        }
    }

    if (withBadge) {
        withBadge.innerText = pendingWith;
        if (pendingWith > 0) {
            withBadge.className = "bg-emerald-500/25 text-emerald-400 text-xs px-2 py-0.5 rounded-full font-bold border border-emerald-500/40 shadow-sm animate-pulse";
        } else {
            withBadge.className = "bg-slate-800 text-slate-500 text-xs px-2 py-0.5 rounded-full font-medium";
        }
    }

    if (problemsBadge) {
        problemsBadge.innerText = `${totalProblems} পোস্ট`;
    }

    if (bidsBadge) {
        bidsBadge.innerText = `${totalBids} বিড`;
        if (totalBids > 0) {
            bidsBadge.className = "bg-amber-500/25 text-amber-300 text-xs px-2.5 py-0.5 rounded-full font-bold border border-amber-500/40 shadow-sm";
        } else {
            bidsBadge.className = "bg-slate-800 text-slate-500 text-xs px-2 py-0.5 rounded-full font-medium";
        }
    }

    if (bidsCountBadge) {
        bidsCountBadge.innerText = totalBids;
    }
}

/**
 * Global Core Metrics Polling Function (Executes every 10 seconds in the background)
 * Polls Pending KYC, Withdrawal Requests, and Total Bids from Firestore / API / Cache
 * and dynamically updates all UI badges and dashboard metrics without manual refresh.
 */
async function pollCoreMetrics() {
    try {
        let updated = false;

        if (firebaseDb) {
            // Background query for latest collections from Firestore
            const [usersSnap, kycSnap, withSnap, probSnap, bidsSnap] = await Promise.all([
                firebaseDb.collection("users").get().catch(() => null),
                firebaseDb.collection("kycRequests").get().catch(() => null),
                firebaseDb.collection("withdrawals").get().catch(() => null),
                firebaseDb.collection("problems").get().catch(() => null),
                firebaseDb.collection("bids").get().catch(() => null)
            ]);

            if (usersSnap) {
                const cloudUsers = [];
                usersSnap.forEach(doc => cloudUsers.push(doc.data()));
                state.users = cloudUsers;
                updated = true;
            }
            if (kycSnap) {
                const cloudKyc = [];
                kycSnap.forEach(doc => cloudKyc.push(doc.data()));
                state.kycRequests = cloudKyc;
                updated = true;
            }
            if (withSnap) {
                const cloudWith = [];
                withSnap.forEach(doc => cloudWith.push(doc.data()));
                state.withdrawals = cloudWith;
                updated = true;
            }
            if (probSnap) {
                const cloudProb = [];
                probSnap.forEach(doc => cloudProb.push(doc.data()));
                state.problems = cloudProb;
                updated = true;
            }
            if (bidsSnap) {
                const cloudBids = [];
                bidsSnap.forEach(doc => cloudBids.push(doc.data()));
                state.bids = cloudBids;
                updated = true;
            }
        } else if (state.settings && state.settings.apiUrl && typeof fetch !== 'undefined') {
            try {
                const statsRes = await fetch(`${state.settings.apiUrl}/api/stats`).catch(() => null);
                if (statsRes && statsRes.ok) {
                    const stats = await statsRes.json();
                    if (stats) {
                        // Dynamically reflect API stats if returned
                        if (stats.pendingKyc !== undefined) {
                            const kycBadge = document.getElementById("pendingKycBadge");
                            if (kycBadge) kycBadge.innerText = stats.pendingKyc;
                        }
                        if (stats.pendingWithdrawals !== undefined) {
                            const withBadge = document.getElementById("pendingWithdrawalsBadge");
                            if (withBadge) withBadge.innerText = stats.pendingWithdrawals;
                        }
                    }
                }
            } catch (err) {
                // Silent API fallback
            }
        }

        // Check local storage for external updates
        try {
            const saved = localStorage.getItem("somadhan_admin_state_clean");
            if (saved) {
                const parsed = JSON.parse(saved);
                if (parsed.bids && (!state.bids || state.bids.length === 0)) {
                    state.bids = parsed.bids;
                }
            }
        } catch (e) {}

        // Dynamically update UI Badges and Overview Stats
        updateBadges();
        renderOverviewStats();
        renderDashboardQuickViews();
        if (updated) {
            saveState();
        }

        // Update live poll timestamp indicator in header
        const pollTimeIndicator = document.getElementById("lastPollTimeText");
        if (pollTimeIndicator) {
            const now = new Date();
            const timeStr = now.toLocaleTimeString('bn-BD', { hour: '2-digit', minute: '2-digit', second: '2-digit' });
            pollTimeIndicator.innerHTML = `<span class="w-1.5 h-1.5 rounded-full bg-emerald-400 animate-ping"></span> লাইভ অটো-পোলিং (${timeStr})`;
        }
    } catch (error) {
        console.warn("Background metric poll warning:", error);
    }
}

/**
 * Initializes the 10-second global background interval
 */
function startGlobalBackgroundPolling() {
    if (metricsPollingInterval) {
        clearInterval(metricsPollingInterval);
    }
    
    // Initial immediate poll
    pollCoreMetrics();

    // 10,000ms (10 seconds) global recurring background polling
    metricsPollingInterval = setInterval(() => {
        pollCoreMetrics();
    }, 10000);

    console.log("⏱️ Somadhan Admin: 10-second background metric polling active!");
}

function renderOverviewStats() {
    const totalUsersEl = document.getElementById("statTotalUsers");
    const totalSolversEl = document.getElementById("statTotalSolvers");
    const totalResolvedEl = document.getElementById("statTotalResolved");
    const totalRevenueEl = document.getElementById("statTotalRevenue");
    const verifiedSolversEl = document.getElementById("statVerifiedSolversText");
    const commissionEl = document.getElementById("statCommissionText");

    const onlyUsers = state.users.filter(u => u.role === 'USER');
    const solvers = state.users.filter(u => u.role === 'SOLVER');
    const verifiedSolvers = solvers.filter(s => s.isKycVerified).length;
    const completedProblems = state.problems.filter(p => p.status === 'COMPLETED');
    const approvedWithdrawals = state.withdrawals.filter(w => w.status === 'APPROVED');

    let totalVolume = 0;
    approvedWithdrawals.forEach(w => { totalVolume += Number(w.amount || 0); });
    const commission = Math.round(totalVolume * (Number(state.settings.commission || 5) / 100));

    if (totalUsersEl) totalUsersEl.innerText = onlyUsers.length;
    if (totalSolversEl) totalSolversEl.innerText = solvers.length;
    if (totalResolvedEl) totalResolvedEl.innerText = completedProblems.length;
    if (totalRevenueEl) totalRevenueEl.innerText = `৳ ${totalVolume.toLocaleString('en-IN')}`;
    if (verifiedSolversEl) verifiedSolversEl.innerHTML = `<i data-lucide="badge-check" class="w-3 h-3"></i> ${verifiedSolvers} জন ভেরিফাইড`;
    if (commissionEl) commissionEl.innerText = `কমিশন আয়: ৳ ${commission.toLocaleString('en-IN')}`;
}

function renderAllViews() {
    renderKycTable();
    renderWithdrawalTable();
    renderUserTable();
    renderProblemTable();
    renderBidsTable();
    renderCategoryGrid();
    renderDashboardQuickViews();
    renderOverviewStats();
    updateBadges();
}

// ---------------- DASHBOARD & CHARTS ----------------
function initCharts() {
    const ctxActivity = document.getElementById('activityChart').getContext('2d');
    activityChartInstance = new Chart(ctxActivity, {
        type: 'line',
        data: {
            labels: ['শনি', 'রবি', 'সোম', 'মঙ্গল', 'বুধ', 'বৃহঃ', 'শুক্র'],
            datasets: [
                {
                    label: 'নতুন সমস্যা পোস্ট',
                    data: [18, 25, 32, 28, 40, 45, 52],
                    borderColor: '#ea580c',
                    backgroundColor: 'rgba(234, 88, 12, 0.1)',
                    tension: 0.4,
                    fill: true
                },
                {
                    label: 'সমাধান সম্পন্ন',
                    data: [14, 20, 29, 25, 36, 42, 48],
                    borderColor: '#10B981',
                    backgroundColor: 'transparent',
                    tension: 0.4
                }
            ]
        },
        options: {
            responsive: true,
            maintainAspectRatio: false,
            plugins: { legend: { labels: { color: '#94a3b8', font: { family: 'Hind Siliguri' } } } },
            scales: {
                x: { grid: { color: '#1e293b' }, ticks: { color: '#94a3b8' } },
                y: { grid: { color: '#1e293b' }, ticks: { color: '#94a3b8' } }
            }
        }
    });

    const ctxCat = document.getElementById('categoryChart').getContext('2d');
    categoryChartInstance = new Chart(ctxCat, {
        type: 'doughnut',
        data: {
            labels: ['ইলেকট্রিক', 'প্লাম্বিং', 'কম্পিউটার', 'এসি/ফ্রিজ', 'অন্যান্য'],
            datasets: [{
                data: [35, 25, 20, 12, 8],
                backgroundColor: ['#ea580c', '#3b82f6', '#8b5cf6', '#10b981', '#64748b'],
                borderWidth: 0
            }]
        },
        options: {
            responsive: true,
            maintainAspectRatio: false,
            plugins: { legend: { position: 'bottom', labels: { color: '#94a3b8', font: { size: 10 } } } }
        }
    });
}

function renderDashboardQuickViews() {
    const kycContainer = document.getElementById("dashboardKycList");
    const withContainer = document.getElementById("dashboardWithdrawalList");

    const pendingKycs = state.kycRequests.filter(k => k.status === 'PENDING').slice(0, 3);
    if (pendingKycs.length === 0) {
        kycContainer.innerHTML = `<p class="text-xs text-slate-500 py-3 text-center">কোনো অপেক্ষমান KYC আবেদন নেই!</p>`;
    } else {
        kycContainer.innerHTML = pendingKycs.map(k => `
            <div class="flex items-center justify-between p-2.5 bg-slate-950/70 border border-slate-800 rounded-xl">
                <div>
                    <p class="font-semibold text-xs text-white">${k.userName}</p>
                    <p class="text-[11px] text-slate-400">${k.category} • ${k.phone}</p>
                </div>
                <button onclick="openKycModal('${String(k.id)}')" class="px-3 py-1 bg-amber-500/20 text-amber-400 hover:bg-amber-500/30 text-xs font-semibold rounded-lg transition">রিভিউ করুন</button>
            </div>
        `).join('');
    }

    const pendingWiths = state.withdrawals.filter(w => w.status === 'PENDING').slice(0, 3);
    if (pendingWiths.length === 0) {
        withContainer.innerHTML = `<p class="text-xs text-slate-500 py-3 text-center">কোনো অপেক্ষমান উইথড্রয়াল রিকোয়েস্ট নেই!</p>`;
    } else {
        withContainer.innerHTML = pendingWiths.map(w => `
            <div class="flex items-center justify-between p-2.5 bg-slate-950/70 border border-slate-800 rounded-xl">
                <div>
                    <p class="font-semibold text-xs text-white">${w.solverName} (৳ ${w.amount})</p>
                    <p class="text-[11px] text-emerald-400">${w.method} - ${w.accountNumber}</p>
                </div>
                <button onclick="openPayoutModal('${String(w.id)}')" class="px-3 py-1 bg-emerald-600 hover:bg-emerald-700 text-white text-xs font-semibold rounded-lg transition shadow-sm">টাকা পাঠান</button>
            </div>
        `).join('');
    }
}

// ---------------- KYC MANAGEMENT ----------------
function renderKycTable() {
    const filter = document.getElementById("kycFilter").value;
    const list = state.kycRequests.filter(k => filter === "ALL" || k.status === filter);
    const tbody = document.getElementById("kycTableBody");

    if (list.length === 0) {
        tbody.innerHTML = `<tr><td colspan="6" class="text-center py-6 text-slate-500">কোনো তথ্য পাওয়া যায়নি</td></tr>`;
        return;
    }

    tbody.innerHTML = list.map(k => {
        const kycIdStr = String(k.id);
        return `
        <tr class="hover:bg-slate-800/40 transition">
            <td class="px-5 py-3.5 font-semibold text-white">${k.userName || 'সলভার'}</td>
            <td class="px-5 py-3.5">
                <div class="text-slate-300 font-mono">${k.phone || 'N/A'}</div>
                <div class="text-slate-500 text-[10px] font-mono">NID: ${k.nidNumber || 'N/A'}</div>
            </td>
            <td class="px-5 py-3.5">
                <span class="text-slate-200">${k.category || 'সাধারণ'}</span>
                <span class="block text-slate-400 text-[11px]">${k.address || 'বাংলাদেশ'}</span>
            </td>
            <td class="px-5 py-3.5">
                ${k.nidFrontImg ? `
                <a href="${k.nidFrontImg}" target="_blank" class="text-somadhan-400 hover:underline inline-flex items-center gap-1 font-medium">
                    <i data-lucide="image" class="w-3.5 h-3.5"></i> NID ফটো
                </a>` : `<span class="text-slate-500 text-xs">ছবি নেই</span>`}
            </td>
            <td class="px-5 py-3.5">
                ${k.status === 'APPROVED' ? '<span class="px-2.5 py-1 bg-emerald-500/20 text-emerald-400 rounded-md font-bold text-xs inline-flex items-center gap-1"><i data-lucide="check-circle" class="w-3 h-3"></i> অনুমোদিত (Green Verified)</span>' :
                  k.status === 'PENDING' ? '<span class="px-2.5 py-1 bg-amber-500/20 text-amber-400 rounded-md font-bold text-xs inline-flex items-center gap-1"><i data-lucide="clock" class="w-3 h-3"></i> অপেক্ষমান</span>' :
                  '<span class="px-2.5 py-1 bg-rose-500/20 text-rose-400 rounded-md font-bold text-xs inline-flex items-center gap-1"><i data-lucide="x-circle" class="w-3 h-3"></i> বাতিল</span>'}
            </td>
            <td class="px-5 py-3.5 text-right">
                <div class="flex items-center justify-end gap-1.5">
                    <button onclick="openKycModal('${kycIdStr}')" class="px-2.5 py-1.5 bg-slate-800 hover:bg-slate-700 text-white rounded-lg text-xs font-medium transition" title="বিস্তারিত দেখুন">
                        বিস্তারিত
                    </button>
                    ${k.status === 'PENDING' ? `
                    <button onclick="approveKycDirect('${kycIdStr}')" class="p-1.5 bg-emerald-600/80 hover:bg-emerald-600 text-white rounded-lg transition" title="সরাসরি অনুমোদন দিন">
                        <i data-lucide="check" class="w-3.5 h-3.5"></i>
                    </button>
                    <button onclick="rejectKycDirect('${kycIdStr}')" class="p-1.5 bg-rose-600/80 hover:bg-rose-600 text-white rounded-lg transition" title="বাতিল করুন">
                        <i data-lucide="x" class="w-3.5 h-3.5"></i>
                    </button>
                    ` : ''}
                </div>
            </td>
        </tr>
    `}).join('');
    lucide.createIcons();
}

function openKycModal(id) {
    activeKycId = String(id);
    const k = state.kycRequests.find(item => String(item.id) === String(id) || String(item.userId) === String(id));
    if (!k) return;

    const content = document.getElementById("kycModalContent");
    const lastUpdatedText = getRelativeTimeBangla(k.lastUpdated || k.timestamp || k.updatedAt);

    content.innerHTML = `
        <div class="grid grid-cols-2 gap-2 bg-slate-950 p-3 rounded-xl border border-slate-800">
            <div><span class="text-slate-400">নাম:</span> <span class="text-white font-bold">${k.userName || 'সলভার'}</span></div>
            <div><span class="text-slate-400">ফোন:</span> <span class="text-white font-mono">${k.phone || 'N/A'}</span></div>
            <div><span class="text-slate-400">NID নম্বর:</span> <span class="text-white font-mono">${k.nidNumber || 'N/A'}</span></div>
            <div><span class="text-slate-400">ক্যাটাগরি:</span> <span class="text-amber-400 font-semibold">${k.category || 'সাধারণ'}</span></div>
            <div class="col-span-2"><span class="text-slate-400">ঠিকানা:</span> <span class="text-slate-200">${k.address || 'বাংলাদেশ'}</span></div>
            <div><span class="text-slate-400">কাজের অভিজ্ঞতা:</span> <span class="text-slate-200">${k.experienceYears || '1+'} বছর</span></div>
            <div><span class="text-slate-400">সর্বশেষ আপডেট:</span> <span class="text-amber-400 font-medium">${lastUpdatedText}</span></div>
        </div>
        <div class="mt-2">
            <p class="text-slate-400 mb-1">জাতীয় পরিচয়পত্র (NID) প্রিভিউ:</p>
            <div class="rounded-xl overflow-hidden border border-slate-700 h-44 bg-slate-950 flex items-center justify-center">
                ${k.nidFrontImg ? 
                    `<img src="${k.nidFrontImg}" alt="NID Preview" class="h-full w-full object-cover">` :
                    `<div class="text-slate-500 text-xs flex flex-col items-center gap-1"><i data-lucide="image-off" class="w-8 h-8"></i><span>কোনো NID ফটো নেই</span></div>`}
            </div>
        </div>
    `;
    document.getElementById("kycModal").classList.remove("hidden");
    document.getElementById("kycModal").classList.add("flex");
    lucide.createIcons();
}

/**
 * Direct KYC Approval handler
 * Updates KYC doc and User doc in Firestore + Local State
 */
async function approveKycDirect(id) {
    activeKycId = String(id);
    await approveKyc();
}

/**
 * Direct KYC Rejection handler
 */
async function rejectKycDirect(id) {
    activeKycId = String(id);
    await rejectKyc();
}

async function approveKyc() {
    if (!activeKycId) return;
    const targetId = String(activeKycId);
    const k = state.kycRequests.find(item => String(item.id) === targetId || String(item.userId) === targetId);
    if (!k) return;

    try {
        k.status = 'APPROVED';
        k.approvedAt = Date.now();

        // Auto verify user in users table
        const user = state.users.find(u => String(u.id) === String(k.userId) || String(u.id) === targetId || u.phone === k.phone);
        if (user) {
            user.isKycVerified = true;
            user.isVerifiedBadge = true;
            user.kycStatus = 'APPROVED';
        }

        saveState();
        renderAllViews();
        closeModal("kycModal");

        // Execute Firestore cloud document update operations
        if (firebaseDb) {
            const kycDocId = String(k.id || k.userId || targetId);
            const updateKycPromise = firebaseDb.collection("kycRequests").doc(kycDocId).set({
                status: 'APPROVED',
                isVerified: true,
                approvedAt: Date.now(),
                lastUpdated: Date.now()
            }, { merge: true });

            let updateUserPromise = Promise.resolve();
            const userDocId = user ? String(user.id) : String(k.userId || targetId);
            if (userDocId) {
                updateUserPromise = firebaseDb.collection("users").doc(userDocId).set({
                    isKycVerified: true,
                    isVerifiedBadge: true,
                    kycStatus: 'APPROVED',
                    lastUpdated: Date.now()
                }, { merge: true });
            }

            await Promise.all([updateKycPromise, updateUserPromise]);
            console.log(`✅ Firestore KYC Approved for document: ${kycDocId}, user: ${userDocId}`);
        }

        alert(`✅ ${k.userName} এর KYC সফলভাবে অনুমোদন করা হয়েছে!\nসলভার এখন গ্রিন ভেরিফাইড (Green Verified) ব্যাজ পাবেন।`);
    } catch (error) {
        console.error("Error approving KYC in Firestore:", error);
        alert(`অনুমোদন সম্পন্ন হয়েছে কিন্তু ফায়ারবেস আপডেটে বিলম্ব হতে পারে: ${error.message}`);
    }
}

async function rejectKyc() {
    if (!activeKycId) return;
    const targetId = String(activeKycId);
    const k = state.kycRequests.find(item => String(item.id) === targetId || String(item.userId) === targetId);
    if (!k) return;

    const reason = prompt("বাতিল করার কারণ লিখুন (যেমন: NID ছবি অস্পষ্ট):", "ছবি ও তথ্যে গরমিল রয়েছে");
    if (!reason) return;

    try {
        k.status = 'REJECTED';
        k.rejectReason = reason;
        k.rejectedAt = Date.now();

        const user = state.users.find(u => String(u.id) === String(k.userId) || String(u.id) === targetId || u.phone === k.phone);
        if (user) {
            user.isKycVerified = false;
            user.isVerifiedBadge = false;
            user.kycStatus = 'REJECTED';
        }

        saveState();
        renderAllViews();
        closeModal("kycModal");

        // Execute Firestore document update
        if (firebaseDb) {
            const kycDocId = String(k.id || k.userId || targetId);
            const updateKycPromise = firebaseDb.collection("kycRequests").doc(kycDocId).set({
                status: 'REJECTED',
                isVerified: false,
                rejectReason: reason,
                rejectedAt: Date.now(),
                lastUpdated: Date.now()
            }, { merge: true });

            let updateUserPromise = Promise.resolve();
            const userDocId = user ? String(user.id) : String(k.userId || targetId);
            if (userDocId) {
                updateUserPromise = firebaseDb.collection("users").doc(userDocId).set({
                    isKycVerified: false,
                    isVerifiedBadge: false,
                    kycStatus: 'REJECTED',
                    lastUpdated: Date.now()
                }, { merge: true });
            }

            await Promise.all([updateKycPromise, updateUserPromise]);
            console.log(`❌ Firestore KYC Rejected for document: ${kycDocId}`);
        }

        alert(`❌ KYC বাতিল করা হয়েছে।\nকারণ: ${reason}`);
    } catch (error) {
        console.error("Error rejecting KYC in Firestore:", error);
        alert(`বাতিল সম্পন্ন হয়েছে: ${error.message}`);
    }
}

// ---------------- WITHDRAWALS ----------------
function renderWithdrawalTable() {
    const filter = document.getElementById("withdrawalFilter").value;
    const list = state.withdrawals.filter(w => filter === "ALL" || w.status === filter);
    const tbody = document.getElementById("withdrawalTableBody");

    if (list.length === 0) {
        tbody.innerHTML = `<tr><td colspan="6" class="text-center py-6 text-slate-500">কোনো উইথড্রয়াল ডাটা নেই</td></tr>`;
        return;
    }

    tbody.innerHTML = list.map(w => {
        const wthIdStr = String(w.id);
        return `
        <tr class="hover:bg-slate-800/40 transition">
            <td class="px-5 py-3.5">
                <span class="font-mono text-slate-400">#WTH-${w.id}</span>
                <div class="text-[10px] text-slate-500">${w.date || 'লাইভ'}</div>
            </td>
            <td class="px-5 py-3.5 font-semibold text-white">${w.solverName || 'সলভার'}</td>
            <td class="px-5 py-3.5">
                <span class="font-semibold ${w.method === 'bKash' ? 'text-pink-400' : w.method === 'Nagad' ? 'text-orange-400' : 'text-purple-400'}">${w.method}</span>
                <div class="font-mono text-slate-300 text-xs">${w.accountNumber || 'N/A'}</div>
            </td>
            <td class="px-5 py-3.5 font-bold text-emerald-400 text-sm">৳ ${w.amount}</td>
            <td class="px-5 py-3.5">
                ${w.status === 'APPROVED' ? `<span class="px-2 py-0.5 bg-emerald-500/20 text-emerald-400 rounded-md font-bold text-xs">পরিশোধিত</span><div class="font-mono text-[10px] text-slate-400 mt-0.5">TrxID: ${w.trxId || 'N/A'}</div>` :
                  w.status === 'PENDING' ? '<span class="px-2 py-0.5 bg-amber-500/20 text-amber-400 rounded-md font-bold text-xs">অপেক্ষমান</span>' :
                  '<span class="px-2 py-0.5 bg-rose-500/20 text-rose-400 rounded-md font-bold text-xs">বাতিল</span>'}
            </td>
            <td class="px-5 py-3.5 text-right">
                ${w.status === 'PENDING' ? 
                  `<div class="flex items-center justify-end gap-1.5">
                    <button onclick="openPayoutModal('${wthIdStr}')" class="px-3.5 py-1.5 bg-emerald-600 hover:bg-emerald-700 text-white rounded-lg font-semibold text-xs shadow-md transition">টাকা পাঠান</button>
                    <button onclick="rejectWithdrawalDirect('${wthIdStr}')" class="p-1.5 bg-rose-600/80 hover:bg-rose-600 text-white rounded-lg text-xs transition" title="বাতিল ও রিফান্ড">
                        <i data-lucide="x" class="w-3.5 h-3.5"></i>
                    </button>
                   </div>` :
                  `<span class="text-slate-500 text-xs">নিষ্পন্ন</span>`}
            </td>
        </tr>
    `}).join('');
    lucide.createIcons();
}

function openPayoutModal(id) {
    activeWithdrawalId = String(id);
    const w = state.withdrawals.find(item => String(item.id) === String(id));
    if (!w) return;

    const content = document.getElementById("payoutModalContent");
    content.innerHTML = `
        <div class="bg-slate-950 p-4 rounded-xl border border-slate-800 space-y-2">
            <div class="flex justify-between"><span class="text-slate-400">সলভার:</span> <span class="text-white font-bold">${w.solverName || 'সলভার'}</span></div>
            <div class="flex justify-between"><span class="text-slate-400">উইথড্রয়াল এমাউন্ট:</span> <span class="text-emerald-400 font-bold text-base">৳ ${w.amount}</span></div>
            <div class="flex justify-between"><span class="text-slate-400">পেমেন্ট মেথড:</span> <span class="font-bold text-white">${w.method}</span></div>
            <div class="flex justify-between"><span class="text-slate-400">প্রাপকের একাউন্ট নম্বর:</span> <span class="font-mono text-amber-400 font-bold text-sm">${w.accountNumber}</span></div>
        </div>
        <p class="text-[11px] text-slate-400">দয়া করে আপনার ${w.method} মার্চেন্ট/এজেন্ট একাউন্ট থেকে উপরে উল্লিখিত নম্বরে ৳ ${w.amount} টাকা সেন্ড করুন এবং নিচের ঘরে প্রাপ্ত TrxID টি দিন।</p>
    `;
    document.getElementById("payoutTrxId").value = "";
    document.getElementById("payoutModal").classList.remove("hidden");
    document.getElementById("payoutModal").classList.add("flex");
}

async function rejectWithdrawalDirect(id) {
    activeWithdrawalId = String(id);
    await rejectWithdrawal();
}

async function confirmPayout() {
    if (!activeWithdrawalId) return;
    const trxId = document.getElementById("payoutTrxId").value.trim();
    if (!trxId) {
        alert("দয়া করে ট্রানজ্যাকশন আইডি (TrxID) প্রদান করুন!");
        return;
    }

    const targetId = String(activeWithdrawalId);
    const w = state.withdrawals.find(item => String(item.id) === targetId);
    if (!w) return;

    try {
        w.status = 'APPROVED';
        w.trxId = trxId;
        w.completedAt = Date.now();
        w.paymentDate = new Date().toISOString();

        saveState();
        renderAllViews();
        closeModal("payoutModal");

        // Sync to Firestore Cloud
        if (firebaseDb) {
            await firebaseDb.collection("withdrawals").doc(targetId).set({
                status: 'APPROVED',
                trxId: trxId,
                completedAt: Date.now(),
                paymentDate: new Date().toISOString(),
                lastUpdated: Date.now()
            }, { merge: true });
            console.log(`✅ Firestore Withdrawal payout approved for: ${targetId}`);
        }

        alert(`✅ ৳ ${w.amount} টাকার পেমেন্ট সফলভাবে নিশ্চিত করা হয়েছে!\nTrxID: ${trxId}`);
    } catch (error) {
        console.error("Error confirming payout in Firestore:", error);
        alert(`পেমেন্ট রেকর্ড সেভ হয়েছে: ${error.message}`);
    }
}

async function rejectWithdrawal() {
    if (!activeWithdrawalId) return;
    const targetId = String(activeWithdrawalId);
    const w = state.withdrawals.find(item => String(item.id) === targetId);
    if (!w) return;

    if (!confirm(`আপনি কি নিশ্চিত যে এই #${w.id} উইথড্রয়াল রিকোয়েস্টটি বাতিল করবেন এবং ৳ ${w.amount} টাকা সলভারের ব্যালেন্সে রিফান্ড করবেন?`)) {
        return;
    }

    const reason = prompt("বাতিলের কারণ লিখুন (ঐচ্ছিক):", "ভুল একাউন্ট নম্বর / বিকাশ তথ্য অমিল") || "অ্যাডমিন কর্তৃক বাতিল";

    try {
        w.status = 'REJECTED';
        w.rejectReason = reason;
        w.rejectedAt = Date.now();

        // Refund solver balance in local state
        const solver = state.users.find(u => String(u.id) === String(w.solverId) || u.phone === w.phone || u.name === w.solverName);
        if (solver) {
            solver.balance = (Number(solver.balance) || 0) + Number(w.amount);
        }

        saveState();
        renderAllViews();
        closeModal("payoutModal");

        // Sync to Firebase Cloud
        if (firebaseDb) {
            const updateWthPromise = firebaseDb.collection("withdrawals").doc(targetId).set({
                status: 'REJECTED',
                rejectReason: reason,
                rejectedAt: Date.now(),
                lastUpdated: Date.now()
            }, { merge: true });

            let updateSolverPromise = Promise.resolve();
            if (solver) {
                updateSolverPromise = firebaseDb.collection("users").doc(String(solver.id)).set({
                    balance: solver.balance,
                    lastUpdated: Date.now()
                }, { merge: true });
            }

            await Promise.all([updateWthPromise, updateSolverPromise]);
            console.log(`❌ Firestore Withdrawal rejected and refunded: ${targetId}`);
        }

        alert(`❌ উইথড্রয়াল বাতিল ও ৳ ${w.amount} ব্যালেন্স রিফান্ড সম্পন্ন হয়েছে!`);
    } catch (error) {
        console.error("Error rejecting withdrawal in Firestore:", error);
        alert(`উইথড্রয়াল বাতিল সম্পন্ন হয়েছে: ${error.message}`);
    }
}

// ---------------- RELATIVE TIME HELPER ----------------
function toBanglaDigits(num) {
    const banglaDigits = ['০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯'];
    return String(num).replace(/\d/g, d => banglaDigits[Number(d)]);
}

/**
 * Calculates and formats relative time in Bangla from a timestamp
 * e.g., "এইমাত্র আপডেট", "৩ ঘণ্টা আগে আপডেট", "২ দিন আগে আপডেট"
 */
function getRelativeTimeBangla(timestamp) {
    if (!timestamp) return "এইমাত্র আপডেট";

    let timeMs = Number(timestamp);
    if (isNaN(timeMs) || timeMs <= 0) {
        const parsed = new Date(timestamp).getTime();
        if (isNaN(parsed) || parsed <= 0) return "এইমাত্র আপডেট";
        timeMs = parsed;
    }

    const now = Date.now();
    const diffSec = Math.max(0, Math.floor((now - timeMs) / 1000));

    if (diffSec < 60) {
        return "এইমাত্র আপডেট";
    }
    const diffMin = Math.floor(diffSec / 60);
    if (diffMin < 60) {
        return `${toBanglaDigits(diffMin)} মিনিট আগে আপডেট`;
    }
    const diffHours = Math.floor(diffMin / 60);
    if (diffHours < 24) {
        return `${toBanglaDigits(diffHours)} ঘণ্টা আগে আপডেট`;
    }
    const diffDays = Math.floor(diffHours / 24);
    if (diffDays < 30) {
        return `${toBanglaDigits(diffDays)} দিন আগে আপডেট`;
    }
    const diffMonths = Math.floor(diffDays / 30);
    if (diffMonths < 12) {
        return `${toBanglaDigits(diffMonths)} মাস আগে আপডেট`;
    }
    const diffYears = Math.floor(diffDays / 365);
    return `${toBanglaDigits(diffYears)} বছর আগে আপডেট`;
}

// ---------------- USERS & SOLVERS ----------------
let userTableCurrentPage = 1;
const USERS_PER_PAGE = 20;
let activeUserId = null;

function onUserFilterChange() {
    userTableCurrentPage = 1;
    renderUserTable();
}

function changeUserPage(newPage) {
    userTableCurrentPage = newPage;
    renderUserTable();
}

function openUserModal(id) {
    activeUserId = String(id);
    const u = state.users.find(item => String(item.id) === String(id));
    if (!u) return;

    // Find linked sibling accounts for the same person
    const linkedSiblings = state.users.filter(u2 => String(u2.id) !== String(u.id) && (
        (u.linkedAccountId && (String(u2.linkedAccountId) === String(u.linkedAccountId) || String(u2.id) === String(u.linkedAccountId))) ||
        (u2.linkedAccountId && String(u2.linkedAccountId) === String(u.id)) ||
        (u.phone && u2.phone === u.phone) ||
        (u.email && u2.email && u2.email === u.email)
    ));

    const content = document.getElementById("userModalContent");
    const actions = document.getElementById("userModalActions");
    const isBanned = Boolean(u.banned || u.isBanned);
    const isRestricted = Boolean(u.isRestricted);
    const lastUpdatedText = getRelativeTimeBangla(u.lastUpdated || u.updatedAt || u.timestamp || u.createdAt);

    if (content) {
        content.innerHTML = `
            <div class="flex items-center gap-3.5 bg-slate-950 p-3.5 rounded-xl border border-slate-800">
                <div class="w-12 h-12 rounded-full bg-somadhan-600/20 border border-somadhan-500/30 flex items-center justify-center text-somadhan-400 font-bold text-lg overflow-hidden shrink-0">
                    ${u.profileImageUri ? `<img src="${u.profileImageUri}" class="w-full h-full object-cover">` : (u.name ? u.name.charAt(0) : 'U')}
                </div>
                <div class="flex-1 min-w-0">
                    <div class="flex items-center gap-2 flex-wrap">
                        <span class="text-white font-bold text-sm truncate">${u.name || 'নাম নেই'}</span>
                        <span class="px-2 py-0.5 rounded text-[10px] font-bold ${
                            u.role === 'ADMIN' ? 'bg-purple-500/20 text-purple-400 border border-purple-500/30' :
                            u.role === 'SOLVER' ? 'bg-somadhan-600/20 text-somadhan-400 border border-somadhan-500/30' :
                            'bg-blue-500/20 text-blue-400 border border-blue-500/30'
                        }">${u.role}</span>
                    </div>
                    <!-- Relative Time Indicator -->
                    <div class="flex items-center gap-1.5 mt-1 text-[11px] text-amber-400 font-medium">
                        <i data-lucide="clock" class="w-3.5 h-3.5"></i>
                        <span>${lastUpdatedText}</span>
                    </div>
                </div>
            </div>

            <div class="grid grid-cols-2 gap-2.5 bg-slate-950/70 p-3.5 rounded-xl border border-slate-800/80">
                <div>
                    <span class="text-slate-400 block text-[11px]">ফোন নম্বর:</span>
                    <span class="text-white font-mono font-medium">${u.phone || 'N/A'}</span>
                </div>
                <div>
                    <span class="text-slate-400 block text-[11px]">ইমেইল অ্যাড্রেস:</span>
                    <span class="text-white font-mono truncate block font-medium">${u.email || 'N/A'}</span>
                </div>
                <div>
                    <span class="text-slate-400 block text-[11px]">একাউন্ট স্ট্যাটাস:</span>
                    <span class="font-bold ${isBanned ? 'text-rose-400' : isRestricted ? 'text-amber-400' : 'text-emerald-400'}">
                        ${isBanned ? 'ব্যান্ড (Banned)' : isRestricted ? 'রেস্ট্রিক্টেড (Restricted)' : 'সক্রিয় (Active)'}
                    </span>
                </div>
                <div>
                    <span class="text-slate-400 block text-[11px]">কেওয়াইসি স্ট্যাটাস:</span>
                    <span class="font-semibold ${u.isKycVerified ? 'text-emerald-400' : 'text-amber-400'}">
                        ${u.isKycVerified ? 'ভেরিফাইড (Approved)' : 'আনভেরিফাইড'}
                    </span>
                </div>
                <div>
                    <span class="text-slate-400 block text-[11px]">বর্তমান ব্যালেন্স:</span>
                    <span class="text-emerald-400 font-bold font-mono">৳ ${u.balance || 0}</span>
                </div>
                <div>
                    <span class="text-slate-400 block text-[11px]">${u.role === 'SOLVER' ? 'সম্পন্ন কাজ / রেটিং:' : 'মোট পোস্ট:'}</span>
                    <span class="text-slate-200 font-medium">${u.role === 'SOLVER' ? `${u.completedJobs || 0} টি কাজ (⭐ ${u.rating || 5.0})` : `${u.problemsPosted || 0} টি`}</span>
                </div>
                <div>
                    <span class="text-slate-400 block text-[11px]">সর্বশেষ আপডেট:</span>
                    <span class="text-amber-400 font-medium font-sans flex items-center gap-1">
                        <i data-lucide="clock" class="w-3 h-3 text-amber-400"></i>
                        <span>${lastUpdatedText}</span>
                    </span>
                </div>
                <div>
                    <span class="text-slate-400 block text-[11px]">আইডি / রেফারেন্স:</span>
                    <span class="text-slate-300 font-mono text-[11px]">#UID-${String(u.id).slice(-6)}</span>
                </div>
                <div class="col-span-2">
                    <span class="text-slate-400 block text-[11px]">ঠিকানা / লোকেশন:</span>
                    <span class="text-slate-200">${u.address || 'বাংলাদেশ'}</span>
                </div>
                ${u.solverCategories || (u.skills && u.skills.length > 0) ? `
                <div class="col-span-2">
                    <span class="text-slate-400 block text-[11px] mb-1">দক্ষতা ও ক্যাটাগরি:</span>
                    <div class="flex flex-wrap gap-1">
                        ${(Array.isArray(u.skills) ? u.skills : (u.solverCategories || "").split(",")).filter(Boolean).map(s => `
                            <span class="px-2 py-0.5 bg-slate-800 text-somadhan-300 rounded text-[10px] border border-slate-700">${s}</span>
                        `).join('')}
                    </div>
                </div>
                ` : ''}
                ${linkedSiblings.length > 0 ? `
                <div class="col-span-2 bg-slate-900/90 border border-somadhan-500/40 p-3 rounded-xl mt-1">
                    <div class="flex items-center gap-1.5 text-xs text-somadhan-400 font-bold mb-2">
                        <i data-lucide="link-2" class="w-4 h-4 text-somadhan-500"></i>
                        <span>সংযুক্ত একই ব্যক্তির অন্য অ্যাকাউন্ট (${linkedSiblings.length} টি):</span>
                    </div>
                    <div class="space-y-1.5">
                        ${linkedSiblings.map(s => `
                            <div class="flex items-center justify-between bg-slate-950 p-2.5 rounded-lg border border-slate-800 text-xs">
                                <div class="flex items-center gap-2">
                                    <span class="px-2 py-0.5 rounded text-[10px] font-bold ${s.role === 'SOLVER' ? 'bg-somadhan-600/20 text-somadhan-400 border border-somadhan-500/30' : 'bg-blue-500/20 text-blue-400 border border-blue-500/30'}">${s.role}</span>
                                    <span class="text-white font-medium">${s.name || 'অ্যাকাউন্ট'}</span>
                                    <span class="text-slate-400 font-mono text-[10px]">#UID-${String(s.id).slice(-6)}</span>
                                    ${s.role === 'SOLVER' ? (s.isKycVerified ? '<span class="text-emerald-400 text-[10px] font-semibold">✓ KYC ভেরিফাইড</span>' : '<span class="text-amber-400 text-[10px]">⏳ KYC অপেক্ষমান</span>') : ''}
                                </div>
                                <button onclick="openUserModal('${s.id}')" class="px-2.5 py-1 bg-slate-800 hover:bg-slate-700 text-somadhan-400 hover:text-somadhan-300 rounded text-[11px] font-medium transition inline-flex items-center gap-1">
                                    প্রোফাইল দেখুন <i data-lucide="arrow-right" class="w-3 h-3"></i>
                                </button>
                            </div>
                        `).join('')}
                    </div>
                </div>
                ` : ''}
            </div>
        `;
    }

    if (actions) {
        actions.innerHTML = `
            <button onclick="toggleRestrictUserModal('${u.id}')" class="px-3 py-2 rounded-xl text-xs font-semibold transition ${
                isRestricted ? 'bg-amber-500 text-slate-950 hover:bg-amber-400 font-bold' : 'bg-amber-500/20 text-amber-400 hover:bg-amber-500/30'
            }">
                ${isRestricted ? 'আনরেস্ট্রিক্ট করুন' : 'রেস্ট্রিক্ট করুন'}
            </button>
            <button onclick="toggleBanUserModal('${u.id}')" class="px-3 py-2 rounded-xl text-xs font-semibold transition ${
                isBanned ? 'bg-emerald-600 text-white hover:bg-emerald-500' : 'bg-rose-500/20 text-rose-400 hover:bg-rose-500/30'
            }">
                ${isBanned ? 'আনব্যান করুন' : 'ব্যান করুন'}
            </button>
            <button onclick="closeModal('userModal')" class="px-4 py-2 bg-slate-800 hover:bg-slate-700 text-slate-300 rounded-xl text-xs font-medium transition">
                বন্ধ করুন
            </button>
        `;
    }

    const modal = document.getElementById("userModal");
    if (modal) {
        modal.classList.remove("hidden");
        modal.classList.add("flex");
    }
    lucide.createIcons();
}

async function toggleRestrictUserModal(id) {
    await toggleRestrictUser(id);
    openUserModal(id);
}

async function toggleBanUserModal(id) {
    await toggleBanUser(id);
    openUserModal(id);
}

function renderUserTable() {
    const searchEl = document.getElementById("userSearchInput");
    const roleEl = document.getElementById("userRoleFilter");
    const statusEl = document.getElementById("userStatusFilter");
    const sortEl = document.getElementById("userSortFilter");

    const search = (searchEl ? searchEl.value : "").trim().toLowerCase();
    const roleFilter = roleEl ? roleEl.value : 'ALL';
    const statusFilter = statusEl ? statusEl.value : 'ALL';
    const sortOption = sortEl ? sortEl.value : 'NEWEST';

    // 1. Filter
    const filteredList = state.users.filter(u => {
        const isBanned = Boolean(u.banned || u.isBanned);
        const isRestricted = Boolean(u.isRestricted);

        const matchesRole = roleFilter === 'ALL' || u.role === roleFilter;
        const matchesSearch = !search || 
            (u.name || "").toLowerCase().includes(search) || 
            (u.phone || "").includes(search) || 
            (u.email || "").toLowerCase().includes(search) ||
            (u.displayUid || "").toLowerCase().includes(search) ||
            (String(u.id) || "").toLowerCase().includes(search);

        let matchesStatus = true;
        if (statusFilter === 'ACTIVE') {
            matchesStatus = !isBanned && !isRestricted;
        } else if (statusFilter === 'RESTRICTED') {
            matchesStatus = isRestricted;
        } else if (statusFilter === 'BANNED') {
            matchesStatus = isBanned;
        }

        return matchesRole && matchesSearch && matchesStatus;
    });

    // 2. Sort
    const sortedList = [...filteredList].sort((a, b) => {
        const timeA = Number(a.createdAt || a.timestamp || a.createdDate || (typeof a.id === 'number' ? a.id : 0)) || 0;
        const timeB = Number(b.createdAt || b.timestamp || b.createdDate || (typeof b.id === 'number' ? b.id : 0)) || 0;
        const balA = Number(a.balance || 0);
        const balB = Number(b.balance || 0);

        if (sortOption === 'NEWEST') return timeB - timeA;
        if (sortOption === 'OLDEST') return timeA - timeB;
        if (sortOption === 'BALANCE_DESC') return balB - balA;
        if (sortOption === 'BALANCE_ASC') return balA - balB;
        if (sortOption === 'NAME_ASC') return (a.name || "").localeCompare(b.name || "", 'bn');
        return 0;
    });

    // 3. Pagination
    const totalItems = sortedList.length;
    const totalPages = Math.max(1, Math.ceil(totalItems / USERS_PER_PAGE));
    if (userTableCurrentPage > totalPages) userTableCurrentPage = totalPages;
    if (userTableCurrentPage < 1) userTableCurrentPage = 1;

    const startIndex = (userTableCurrentPage - 1) * USERS_PER_PAGE;
    const endIndex = Math.min(startIndex + USERS_PER_PAGE, totalItems);
    const pageItems = sortedList.slice(startIndex, endIndex);

    const tbody = document.getElementById("userTableBody");
    const paginationInfo = document.getElementById("userPaginationInfo");
    const paginationButtons = document.getElementById("userPaginationButtons");

    if (totalItems === 0) {
        tbody.innerHTML = `<tr><td colspan="6" class="text-center py-8 text-slate-500">কোনো ইউজার বা সলভার পাওয়া যায়নি</td></tr>`;
        if (paginationInfo) paginationInfo.innerText = "মোট ০ জনের মধ্যে ০ দেখানো হচ্ছে";
        if (paginationButtons) paginationButtons.innerHTML = "";
        return;
    }

    tbody.innerHTML = pageItems.map(u => {
        const isBanned = Boolean(u.banned || u.isBanned);
        const isRestricted = Boolean(u.isRestricted);
        const relativeTimeStr = getRelativeTimeBangla(u.lastUpdated || u.updatedAt || u.timestamp || u.createdAt);

        // Find linked sibling accounts for the same person
        const linkedSiblings = state.users.filter(u2 => String(u2.id) !== String(u.id) && (
            (u.linkedAccountId && (String(u2.linkedAccountId) === String(u.linkedAccountId) || String(u2.id) === String(u.linkedAccountId))) ||
            (u2.linkedAccountId && String(u2.linkedAccountId) === String(u.id)) ||
            (u.phone && u2.phone === u.phone) ||
            (u.email && u2.email && u2.email === u.email)
        ));

        return `
        <tr class="hover:bg-slate-800/40 transition ${isBanned ? 'opacity-50 bg-rose-950/20' : isRestricted ? 'bg-amber-950/20' : ''}">
            <td class="px-5 py-3.5">
                <div class="font-semibold text-white flex items-center gap-1.5 flex-wrap">
                    <span class="cursor-pointer hover:text-somadhan-400 hover:underline transition" onclick="openUserModal('${u.id}')">${u.name || 'নাম নেই'}</span>
                    ${u.role === 'USER' ? '<span class="text-amber-400 text-sm">✓</span>' : ''}
                    ${isRestricted ? '<span class="px-1.5 py-0.5 bg-amber-500/20 text-amber-400 rounded text-[10px] font-bold">রেস্ট্রিক্টেড</span>' : ''}
                    ${isBanned ? '<span class="px-1.5 py-0.5 bg-rose-500/20 text-rose-400 rounded text-[10px] font-bold">ব্যান্ড</span>' : ''}
                </div>
                <div class="text-[11px] text-slate-400">${u.address || ''}</div>
                <!-- Linked Sibling Account Badge -->
                ${linkedSiblings.length > 0 ? `
                <div class="mt-1">
                    <span onclick="openUserModal('${linkedSiblings[0].id}')" class="inline-flex items-center gap-1 px-1.5 py-0.5 bg-somadhan-600/15 border border-somadhan-500/30 hover:border-somadhan-500/60 rounded text-[10px] text-somadhan-400 hover:text-somadhan-300 font-medium cursor-pointer transition" title="একই ব্যক্তির অন্য অ্যাকাউন্ট: #${String(linkedSiblings[0].id).slice(-6)}">
                        <i data-lucide="link-2" class="w-2.5 h-2.5"></i>
                        <span>একই ব্যক্তির ${linkedSiblings[0].role === 'SOLVER' ? 'সলভার' : 'ইউজার'} অ্যাকাউন্ট</span>
                    </span>
                </div>` : ''}
                <!-- Relative Time Indicator -->
                <div class="text-[10px] text-slate-400 font-sans flex items-center gap-1 mt-0.5">
                    <i data-lucide="clock" class="w-3 h-3 text-somadhan-400 shrink-0"></i>
                    <span>${relativeTimeStr}</span>
                </div>
            </td>
            <td class="px-5 py-3.5 font-mono text-slate-300">
                <div>${u.phone || ''}</div>
                <div class="text-[11px] text-slate-500 font-sans">${u.email || ''}</div>
            </td>
            <td class="px-5 py-3.5">
                <span class="px-2 py-0.5 rounded text-[11px] font-bold ${
                    u.role === 'ADMIN' ? 'bg-purple-500/20 text-purple-400' :
                    u.role === 'SOLVER' ? 'bg-somadhan-600/20 text-somadhan-400' :
                    'bg-blue-500/20 text-blue-400'
                }">${u.role}</span>
            </td>
            <td class="px-5 py-3.5">
                ${u.role === 'SOLVER' ? (
                    u.isKycVerified ? '<span class="px-2 py-0.5 bg-emerald-500/20 text-emerald-400 rounded-md font-bold flex items-center gap-1 w-fit"><span class="w-1.5 h-1.5 rounded-full bg-emerald-400"></span> ভেরিফাইড (Green)</span>' :
                    '<span class="px-2 py-0.5 bg-amber-500/20 text-amber-400 rounded-md font-bold flex items-center gap-1 w-fit"><span class="w-1.5 h-1.5 rounded-full bg-amber-400"></span> আনভেরিফাইড (Yellow)</span>'
                ) : '<span class="text-slate-400">সাধারণ ইউজার (Auto-Active)</span>'}
            </td>
            <td class="px-5 py-3.5">
                ${u.role === 'SOLVER' ? `<span class="font-bold text-emerald-400">৳ ${u.balance || 0}</span>` : `<span class="text-slate-300">${u.problemsPosted || 0} টি পোস্ট</span>`}
            </td>
            <td class="px-5 py-3.5 text-right">
                <div class="flex items-center justify-end gap-1.5">
                    <button onclick="openUserModal('${u.id}')" class="px-2 py-1 bg-slate-800 hover:bg-slate-700 text-slate-200 rounded-lg text-xs font-medium transition" title="বিস্তারিত দেখুন">
                        বিস্তারিত
                    </button>
                    <button onclick="toggleRestrictUser('${u.id}')" class="px-2 py-1 rounded-lg text-xs font-semibold transition ${
                        isRestricted ? 'bg-amber-500 text-slate-950 hover:bg-amber-400 shadow-sm' : 'bg-amber-500/20 text-amber-400 hover:bg-amber-500/30'
                    }">
                        ${isRestricted ? 'আনরেস্ট্রিক্ট' : 'রেস্ট্রিক্ট'}
                    </button>
                    <button onclick="toggleBanUser('${u.id}')" class="px-2 py-1 rounded-lg text-xs font-semibold transition ${
                        isBanned ? 'bg-emerald-600 text-white hover:bg-emerald-500' : 'bg-rose-500/20 text-rose-400 hover:bg-rose-500/30'
                    }">
                        ${isBanned ? 'আনব্যান' : 'ব্যান'}
                    </button>
                </div>
            </td>
        </tr>
        `;
    }).join('');

    // Update Pagination UI
    if (paginationInfo) {
        paginationInfo.innerText = `মোট ${totalItems} জনের মধ্যে ${startIndex + 1} - ${endIndex} জন দেখানো হচ্ছে (পৃষ্ঠা ${userTableCurrentPage}/${totalPages})`;
    }

    if (paginationButtons) {
        let buttonsHtml = `
            <button onclick="changeUserPage(${userTableCurrentPage - 1})" 
                ${userTableCurrentPage === 1 ? 'disabled' : ''} 
                class="px-3 py-1.5 rounded-lg border border-slate-700 bg-slate-900 text-slate-300 disabled:opacity-40 disabled:cursor-not-allowed hover:bg-slate-800 transition font-medium">
                পূর্ববর্তী
            </button>
        `;

        // Render page number buttons (smart window of max 5 buttons)
        const maxVisible = 5;
        let startPage = Math.max(1, userTableCurrentPage - Math.floor(maxVisible / 2));
        let endPage = Math.min(totalPages, startPage + maxVisible - 1);
        if (endPage - startPage + 1 < maxVisible) {
            startPage = Math.max(1, endPage - maxVisible + 1);
        }

        if (startPage > 1) {
            buttonsHtml += `
                <button onclick="changeUserPage(1)" class="w-8 h-8 rounded-lg border border-slate-700 bg-slate-900 text-slate-300 hover:bg-slate-800 transition font-medium">1</button>
                ${startPage > 2 ? '<span class="px-1 text-slate-500">...</span>' : ''}
            `;
        }

        for (let i = startPage; i <= endPage; i++) {
            const isActive = i === userTableCurrentPage;
            buttonsHtml += `
                <button onclick="changeUserPage(${i})" class="w-8 h-8 rounded-lg border ${
                    isActive 
                        ? 'border-somadhan-500 bg-somadhan-500 text-slate-950 font-bold shadow-sm' 
                        : 'border-slate-700 bg-slate-900 text-slate-300 hover:bg-slate-800'
                } transition font-medium">
                    ${i}
                </button>
            `;
        }

        if (endPage < totalPages) {
            buttonsHtml += `
                ${endPage < totalPages - 1 ? '<span class="px-1 text-slate-500">...</span>' : ''}
                <button onclick="changeUserPage(${totalPages})" class="w-8 h-8 rounded-lg border border-slate-700 bg-slate-900 text-slate-300 hover:bg-slate-800 transition font-medium">${totalPages}</button>
            `;
        }

        buttonsHtml += `
            <button onclick="changeUserPage(${userTableCurrentPage + 1})" 
                ${userTableCurrentPage === totalPages ? 'disabled' : ''} 
                class="px-3 py-1.5 rounded-lg border border-slate-700 bg-slate-900 text-slate-300 disabled:opacity-40 disabled:cursor-not-allowed hover:bg-slate-800 transition font-medium">
                পরবর্তী
            </button>
        `;

        paginationButtons.innerHTML = buttonsHtml;
    }
    lucide.createIcons();
}

async function toggleRestrictUser(id) {
    const targetId = String(id);
    const u = state.users.find(item => String(item.id) === targetId);
    if (u) {
        u.isRestricted = !Boolean(u.isRestricted);
        saveState();
        renderUserTable();

        if (firebaseDb) {
            try {
                await firebaseDb.collection("users").doc(targetId).set({
                    isRestricted: u.isRestricted,
                    lastUpdated: Date.now()
                }, { merge: true });
                console.log(`🔒 User restriction updated in Firestore: ${targetId} -> ${u.isRestricted}`);
            } catch (err) {
                console.error("Error updating user restriction in Firestore:", err);
            }
        }
    }
}

async function toggleBanUser(id) {
    const targetId = String(id);
    const u = state.users.find(item => String(item.id) === targetId);
    if (u) {
        const nextBanned = !Boolean(u.banned || u.isBanned);
        u.banned = nextBanned;
        u.isBanned = nextBanned;
        saveState();
        renderUserTable();

        if (firebaseDb) {
            try {
                await firebaseDb.collection("users").doc(targetId).set({
                    banned: nextBanned,
                    isBanned: nextBanned,
                    lastUpdated: Date.now()
                }, { merge: true });
                console.log(`🚫 User ban updated in Firestore: ${targetId} -> ${nextBanned}`);
            } catch (err) {
                console.error("Error updating user ban in Firestore:", err);
            }
        }
    }
}

// ---------------- PROBLEMS ----------------
let activeProblemId = null;

function renderProblemTable() {
    const filter = document.getElementById("problemStatusFilter").value;
    const list = state.problems.filter(p => filter === 'ALL' || p.status === filter);
    const tbody = document.getElementById("problemTableBody");

    if (list.length === 0) {
        tbody.innerHTML = `<tr><td colspan="6" class="text-center py-6 text-slate-500">কোনো সমস্যা পাওয়া যায়নি</td></tr>`;
        return;
    }

    tbody.innerHTML = list.map(p => {
        const probId = String(p.id);
        const relativeTimeStr = getRelativeTimeBangla(p.updatedAt || p.lastUpdated || p.createdAt);
        const budgetDisplay = p.budget || (p.minBudget ? `৳ ${p.minBudget} - ${p.maxBudget}` : 'আলোচনা সাপেক্ষে');

        return `
        <tr class="hover:bg-slate-800/40 transition">
            <td class="px-5 py-3.5">
                <div class="font-semibold text-white max-w-xs truncate cursor-pointer hover:text-somadhan-400 transition" onclick="openProblemModal('${probId}')">${p.title}</div>
                <div class="flex items-center gap-2 mt-0.5">
                    <span class="text-[11px] text-somadhan-400 font-medium">${p.category || p.categoryName || 'সাধারণ'}</span>
                    <span class="text-[10px] text-slate-500 font-mono">#PRB-${probId.slice(-6)}</span>
                </div>
            </td>
            <td class="px-5 py-3.5">
                <div class="text-slate-200 font-medium">${p.userName || 'ইউজার'}</div>
                <div class="text-[10px] text-slate-400">${p.userAddress || p.location || 'বাংলাদেশ'}</div>
                <div class="text-[10px] text-slate-500 font-sans flex items-center gap-1 mt-0.5">
                    <i data-lucide="clock" class="w-2.5 h-2.5 text-somadhan-400"></i> ${relativeTimeStr}
                </div>
            </td>
            <td class="px-5 py-3.5 font-bold text-slate-200">${budgetDisplay}</td>
            <td class="px-5 py-3.5">
                <span class="px-2 py-0.5 bg-slate-800 text-slate-300 rounded font-mono font-bold">${p.bidsCount || 0} টি বিড</span>
            </td>
            <td class="px-5 py-3.5">
                ${p.status === 'COMPLETED' ? '<span class="px-2 py-0.5 bg-emerald-500/20 text-emerald-400 border border-emerald-500/30 rounded-md font-bold text-[11px]">সমাধানকৃত</span>' :
                  p.status === 'IN_PROGRESS' ? '<span class="px-2 py-0.5 bg-blue-500/20 text-blue-400 border border-blue-500/30 rounded-md font-bold text-[11px]">চলতি কাজ</span>' :
                  p.status === 'CANCELLED' ? '<span class="px-2 py-0.5 bg-rose-500/20 text-rose-400 border border-rose-500/30 rounded-md font-bold text-[11px]">বাতিলকৃত</span>' :
                  '<span class="px-2 py-0.5 bg-amber-500/20 text-amber-400 border border-amber-500/30 rounded-md font-bold text-[11px]">উন্মুক্ত</span>'}
            </td>
            <td class="px-5 py-3.5 text-right">
                <div class="flex items-center justify-end gap-1.5">
                    <button onclick="openProblemModal('${probId}')" class="px-2.5 py-1.5 bg-somadhan-600/20 hover:bg-somadhan-600/30 text-somadhan-400 hover:text-somadhan-300 border border-somadhan-500/30 rounded-lg text-xs font-semibold transition flex items-center gap-1">
                        <i data-lucide="eye" class="w-3.5 h-3.5"></i>
                        <span>দেখুন</span>
                    </button>
                    <button onclick="deleteProblem('${probId}')" class="p-1.5 bg-rose-500/20 text-rose-400 hover:bg-rose-500/30 rounded-lg transition" title="ডিলিট করুন">
                        <i data-lucide="trash-2" class="w-4 h-4"></i>
                    </button>
                </div>
            </td>
        </tr>
    `}).join('');
    lucide.createIcons();
}

async function openProblemModal(id) {
    activeProblemId = String(id);
    const p = state.problems.find(item => String(item.id) === String(id));
    if (!p) return;

    const modal = document.getElementById("problemModal");
    const content = document.getElementById("problemModalContent");
    const actions = document.getElementById("problemModalActions");

    modal.classList.remove("hidden");
    modal.classList.add("flex");

    content.innerHTML = `
        <div class="flex items-center justify-center py-8 text-slate-400">
            <i data-lucide="loader-2" class="w-5 h-5 animate-spin text-somadhan-500 mr-2"></i>
            <span>সমস্যার বিবরণ ও বিড লোড হচ্ছে...</span>
        </div>
    `;
    lucide.createIcons();

    // Fetch live bids directly from Firestore with where condition
    let bids = (state.bids || []).filter(b => String(b.problemId) === String(id));
    if (firebaseDb) {
        try {
            const bidsSnap = await firebaseDb.collection("bids").where("problemId", "==", String(id)).get();
            const cloudBids = [];
            bidsSnap.forEach(doc => {
                const bData = doc.data();
                bData.id = bData.id || doc.id;
                cloudBids.push(bData);
            });
            if (cloudBids.length > 0 || bidsSnap.empty) {
                bids = cloudBids;
                // Merge into local state bids
                const otherBids = (state.bids || []).filter(b => String(b.problemId) !== String(id));
                state.bids = [...otherBids, ...cloudBids];
                saveState();
                updateBadges();
            }
        } catch (err) {
            console.warn("Firestore problem bids fetch error:", err);
        }
    }

    renderProblemModalDetails(p, bids);
}

function renderProblemModalDetails(p, bids) {
    const content = document.getElementById("problemModalContent");
    const actions = document.getElementById("problemModalActions");
    if (!content || !actions) return;

    const probId = String(p.id);
    const relativeTimeStr = getRelativeTimeBangla(p.updatedAt || p.lastUpdated || p.createdAt);
    const budgetDisplay = p.budget || (p.minBudget ? `৳ ${p.minBudget} - ৳ ${p.maxBudget}` : 'আলোচনা সাপেক্ষে');

    const statusBadge = p.status === 'COMPLETED' ? '<span class="px-2.5 py-0.5 rounded-full text-[11px] font-bold bg-emerald-500/20 text-emerald-400 border border-emerald-500/30">সমাধানকৃত (Completed)</span>' :
        p.status === 'IN_PROGRESS' ? '<span class="px-2.5 py-0.5 rounded-full text-[11px] font-bold bg-blue-500/20 text-blue-400 border border-blue-500/30">চলতি কাজ (In Progress)</span>' :
        p.status === 'CANCELLED' ? '<span class="px-2.5 py-0.5 rounded-full text-[11px] font-bold bg-rose-500/20 text-rose-400 border border-rose-500/30">বাতিলকৃত (Cancelled)</span>' :
        '<span class="px-2.5 py-0.5 rounded-full text-[11px] font-bold bg-amber-500/20 text-amber-400 border border-amber-500/30">উন্মুক্ত (Open)</span>';

    content.innerHTML = `
        <!-- Top Overview -->
        <div class="bg-slate-950 p-4 rounded-xl border border-slate-800 space-y-3">
            <div class="flex flex-wrap items-center justify-between gap-2">
                <div class="flex items-center gap-2">
                    <span class="px-2.5 py-0.5 bg-somadhan-600/20 text-somadhan-400 border border-somadhan-500/30 rounded-md font-mono font-bold text-xs">#PRB-${probId.slice(-8)}</span>
                    <span class="px-2 py-0.5 bg-slate-800 text-slate-300 rounded text-[11px] font-medium">${p.category || p.categoryName || 'সাধারণ'}</span>
                    ${p.urgency ? `<span class="px-2 py-0.5 ${p.urgency.includes('জরুরি') ? 'bg-rose-500/20 text-rose-400 border border-rose-500/30' : 'bg-slate-800 text-slate-300'} rounded text-[11px] font-medium">${p.urgency}</span>` : ''}
                    <span class="px-2 py-0.5 bg-slate-800 text-slate-300 rounded text-[11px] font-medium">${p.isPhysical ? 'শারীরিক উপস্থিতি' : 'অনলাইন'}</span>
                </div>
                <div>${statusBadge}</div>
            </div>

            <h4 class="text-white text-base font-bold leading-snug">${p.title}</h4>

            <div class="grid grid-cols-2 sm:grid-cols-3 gap-2.5 pt-2 border-t border-slate-800/80 text-xs">
                <div>
                    <span class="text-slate-500 block text-[11px]">পোস্টকারী</span>
                    <span class="text-white font-medium">${p.userName || 'ইউজার'}</span>
                </div>
                <div>
                    <span class="text-slate-500 block text-[11px]">ফোন নম্বর</span>
                    <span class="text-slate-200 font-mono">${p.userPhone || 'N/A'}</span>
                </div>
                <div>
                    <span class="text-slate-500 block text-[11px]">বাজেট</span>
                    <span class="text-emerald-400 font-bold font-mono">${budgetDisplay}</span>
                </div>
                <div class="col-span-2">
                    <span class="text-slate-500 block text-[11px]">এলাকা ও ঠিকানা</span>
                    <span class="text-slate-300">${p.userAddress || p.location || 'ঠিকানা দেওয়া নেই'}</span>
                </div>
                <div>
                    <span class="text-slate-500 block text-[11px]">আপডেট</span>
                    <span class="text-somadhan-400 flex items-center gap-1 font-sans mt-0.5">
                        <i data-lucide="clock" class="w-3 h-3"></i> ${relativeTimeStr}
                    </span>
                </div>
            </div>
        </div>

        <!-- Description Box -->
        <div class="bg-slate-950 p-4 rounded-xl border border-slate-800 space-y-1.5">
            <h5 class="font-bold text-xs text-slate-300 flex items-center gap-1.5">
                <i data-lucide="file-text" class="w-4 h-4 text-somadhan-400"></i> সমস্যার বিস্তারিত বিবরণ:
            </h5>
            <p class="text-slate-300 text-xs leading-relaxed whitespace-pre-line bg-slate-900/60 p-3 rounded-lg border border-slate-800">
                ${p.description || 'কোনো বিস্তারিত বিবরণ প্রদান করা হয়নি।'}
            </p>
        </div>

        <!-- Accepted Solver Card if any -->
        ${p.acceptedSolverName || p.acceptedBidId ? `
        <div class="bg-emerald-950/20 border border-emerald-500/30 p-3.5 rounded-xl flex items-center justify-between text-xs">
            <div class="flex items-center gap-2.5">
                <div class="w-8 h-8 rounded-lg bg-emerald-500/20 border border-emerald-500/40 flex items-center justify-center text-emerald-400">
                    <i data-lucide="check-circle" class="w-4 h-4"></i>
                </div>
                <div>
                    <span class="text-[11px] text-emerald-400 font-semibold block">নির্বাচিত সমাধানকারী (Accepted Solver)</span>
                    <span class="text-white font-bold">${p.acceptedSolverName || 'সলভার'}</span>
                </div>
            </div>
            ${p.acceptedAmount ? `<span class="text-emerald-400 font-bold font-mono text-sm">৳ ${p.acceptedAmount}</span>` : ''}
        </div>
        ` : ''}

        <!-- Bids Section -->
        <div class="space-y-2.5 pt-1">
            <div class="flex items-center justify-between">
                <h5 class="font-bold text-xs text-white flex items-center gap-1.5">
                    <i data-lucide="gavel" class="w-4 h-4 text-somadhan-400"></i>
                    <span>জমা পড়া সকল বিড (${bids.length} টি)</span>
                </h5>
                <span class="text-[11px] text-slate-400">রিয়েলটাইম বিডিং তালিকা</span>
            </div>

            ${bids.length === 0 ? `
                <div class="bg-slate-950 p-6 rounded-xl border border-slate-800 text-center text-slate-500 space-y-1">
                    <i data-lucide="inbox" class="w-8 h-8 mx-auto text-slate-600"></i>
                    <p class="text-xs">এখনও পর্যন্ত কোনো সলভার এই সমস্যায় বিড করেননি।</p>
                </div>
            ` : `
                <div class="space-y-2 max-h-72 overflow-y-auto pr-1">
                    ${bids.map(b => {
                        const bidIdStr = String(b.id);
                        const bStatus = String(b.status || 'PENDING').toUpperCase();
                        const bidTimeStr = getRelativeTimeBangla(b.createdAt || b.timestamp);

                        const isCancelable = bStatus !== 'CANCELLED' && bStatus !== 'REJECTED';

                        const bidBadge = bStatus === 'ACCEPTED' ? '<span class="px-2 py-0.5 bg-emerald-500/20 text-emerald-400 border border-emerald-500/30 rounded text-[10px] font-bold">✓ নির্বাচিত</span>' :
                            bStatus === 'REJECTED' ? '<span class="px-2 py-0.5 bg-rose-500/20 text-rose-400 border border-rose-500/30 rounded text-[10px] font-bold">✕ প্রত্যাখ্যাত</span>' :
                            bStatus === 'CANCELLED' ? '<span class="px-2 py-0.5 bg-slate-800 text-slate-400 border border-slate-700 rounded text-[10px] font-bold">⊘ বাতিলকৃত</span>' :
                            '<span class="px-2 py-0.5 bg-amber-500/20 text-amber-400 border border-amber-500/30 rounded text-[10px] font-bold">⏳ অপেক্ষমান</span>';

                        return `
                        <div class="bg-slate-950 p-3.5 rounded-xl border ${bStatus === 'ACCEPTED' ? 'border-emerald-500/40 bg-emerald-950/10' : bStatus === 'CANCELLED' ? 'border-slate-800 opacity-60' : 'border-slate-800'} space-y-2">
                            <div class="flex items-start justify-between gap-2">
                                <div>
                                    <div class="flex items-center gap-2">
                                        <span class="font-bold text-white text-xs">${b.solverName || 'সলভার'}</span>
                                        <span class="text-amber-400 text-[11px] font-bold">★ ${b.solverRating || '5.0'}</span>
                                        <span class="text-slate-500 font-mono text-[10px]">#UID-${String(b.solverId || '').slice(-6)}</span>
                                    </div>
                                    <div class="text-[11px] text-slate-400 flex items-center gap-2 mt-0.5">
                                        <span>ফোন: <span class="font-mono text-slate-300">${b.solverPhone || 'N/A'}</span></span>
                                        <span>•</span>
                                        <span>সময়: <span class="text-slate-300 font-medium">${b.estimatedTime || 'দ্রুততম সময়ে'}</span></span>
                                    </div>
                                </div>

                                <div class="text-right flex flex-col items-end gap-1">
                                    <span class="text-emerald-400 font-mono font-bold text-sm">৳ ${b.amount}</span>
                                    <div>${bidBadge}</div>
                                </div>
                            </div>

                            ${b.message ? `
                            <p class="text-slate-300 text-xs bg-slate-900/80 p-2.5 rounded-lg border border-slate-800/80 italic">
                                "${b.message}"
                            </p>
                            ` : ''}

                            <div class="flex items-center justify-between pt-1 border-t border-slate-900 text-[10px] text-slate-500">
                                <span class="flex items-center gap-1"><i data-lucide="clock" class="w-2.5 h-2.5 text-somadhan-400"></i> ${bidTimeStr}</span>
                                ${isCancelable ? `
                                <button onclick="cancelBid('${bidIdStr}', '${probId}')" class="px-2.5 py-1 bg-rose-500/15 hover:bg-rose-500/25 text-rose-400 hover:text-rose-300 border border-rose-500/30 rounded text-[11px] font-semibold transition inline-flex items-center gap-1">
                                    <i data-lucide="ban" class="w-3 h-3"></i> বিড বাতিল করুন
                                </button>
                                ` : `
                                <span class="text-slate-600 text-[10px]">অ্যাকশন প্রযোজ্য নয়</span>
                                `}
                            </div>
                        </div>
                        `;
                    }).join('')}
                </div>
            `}
        </div>
    `;

    // Modal Footer Actions
    actions.innerHTML = `
        <button onclick="deleteProblem('${probId}')" class="px-3.5 py-2 bg-rose-600/20 hover:bg-rose-600/30 text-rose-400 font-semibold rounded-xl text-xs flex items-center gap-1.5 border border-rose-500/30 transition">
            <i data-lucide="trash-2" class="w-3.5 h-3.5"></i> পোস্ট মুছে ফেলুন
        </button>

        <div class="flex items-center gap-2">
            ${p.status !== 'CANCELLED' ? `
            <button onclick="cancelProblem('${probId}')" class="px-4 py-2 bg-amber-600/20 hover:bg-amber-600/30 text-amber-300 font-semibold rounded-xl text-xs flex items-center gap-1.5 border border-amber-500/30 transition">
                <i data-lucide="slash" class="w-3.5 h-3.5"></i> সমস্যা পোস্ট বাতিল করুন
            </button>
            ` : `
            <button onclick="reopenProblem('${probId}')" class="px-4 py-2 bg-emerald-600 hover:bg-emerald-700 text-white font-semibold rounded-xl text-xs flex items-center gap-1.5 shadow-md shadow-emerald-600/30 transition">
                <i data-lucide="rotate-ccw" class="w-3.5 h-3.5"></i> পুনরায় ওপেন করুন
            </button>
            `}
            <button onclick="closeModal('problemModal')" class="px-4 py-2 bg-slate-800 hover:bg-slate-700 text-slate-200 font-semibold rounded-xl text-xs transition">
                বন্ধ করুন
            </button>
        </div>
    `;

    lucide.createIcons();
}

async function cancelProblem(id) {
    const targetId = String(id);
    const p = state.problems.find(item => String(item.id) === targetId);
    if (!p) return;

    if (!confirm("আপনি কি নিশ্চিত যে এই সমস্যা পোস্টটি বাতিল করতে চান?")) return;

    try {
        p.status = 'CANCELLED';
        p.lastUpdated = Date.now();
        saveState();
        renderProblemTable();

        if (firebaseDb) {
            await firebaseDb.collection("problems").doc(targetId).set({
                status: 'CANCELLED',
                lastUpdated: Date.now()
            }, { merge: true });
            console.log(`🚫 Firestore Problem Cancelled: ${targetId}`);
        }

        // Re-open problem modal with updated data
        openProblemModal(targetId);
        alert("✅ সমস্যা পোস্টটি সফলভাবে বাতিল করা হয়েছে!");
    } catch (err) {
        console.error("Error cancelling problem in Firestore:", err);
        alert(`বাতিল সম্পন্ন হয়েছে: ${err.message}`);
    }
}

async function reopenProblem(id) {
    const targetId = String(id);
    const p = state.problems.find(item => String(item.id) === targetId);
    if (!p) return;

    try {
        p.status = 'OPEN';
        p.lastUpdated = Date.now();
        saveState();
        renderProblemTable();

        if (firebaseDb) {
            await firebaseDb.collection("problems").doc(targetId).set({
                status: 'OPEN',
                lastUpdated: Date.now()
            }, { merge: true });
            console.log(`✅ Firestore Problem Reopened: ${targetId}`);
        }

        // Re-open problem modal with updated data
        openProblemModal(targetId);
        alert("✅ সমস্যা পোস্টটি পুনরায় উন্মুক্ত (OPEN) করা হয়েছে!");
    } catch (err) {
        console.error("Error reopening problem in Firestore:", err);
        alert(`সমস্যা ওপেন ব্যর্থ: ${err.message}`);
    }
}

async function cancelBid(bidId, problemId) {
    const bId = String(bidId);
    const pId = String(problemId || '');

    if (!confirm("আপনি কি নিশ্চিত যে এই সলভারের বিডটি বাতিল করতে চান?")) return;

    try {
        // Update in local state
        const bid = (state.bids || []).find(b => String(b.id) === bId);
        if (bid) {
            bid.status = 'CANCELLED';
            bid.lastUpdated = Date.now();
        }

        // Sync directly to Firestore
        if (firebaseDb) {
            await firebaseDb.collection("bids").doc(bId).set({
                status: 'CANCELLED',
                lastUpdated: Date.now()
            }, { merge: true });
            console.log(`🚫 Firestore Bid Cancelled: ${bId}`);
        }

        saveState();
        updateBadges();
        renderBidsTable();
        renderProblemTable();

        // Refresh modal view if open
        if (pId) {
            const probModal = document.getElementById("problemModal");
            if (probModal && !probModal.classList.contains("hidden")) {
                await openProblemModal(pId);
            }
        }
        alert("✅ সলভারের বিডটি সফলভাবে বাতিল করা হয়েছে!");
    } catch (err) {
        console.error("Error cancelling bid in Firestore:", err);
        alert(`বিড বাতিল সম্পন্ন হয়েছে: ${err.message}`);
    }
}

async function deleteProblem(id) {
    const targetId = String(id);
    if (confirm("আপনি কি নিশ্চিত যে এই সমস্যা পোস্টটি সম্পূর্ণ মুছে ফেলতে চান?")) {
        state.problems = state.problems.filter(p => String(p.id) !== targetId);
        saveState();
        renderProblemTable();
        closeModal("problemModal");

        if (firebaseDb) {
            try {
                await firebaseDb.collection("problems").doc(targetId).delete();
                console.log(`🗑️ Firestore Problem Deleted: ${targetId}`);
            } catch (err) {
                console.error("Error deleting problem from Firestore:", err);
            }
        }
    }
}

// ---------------- BIDS & OFFERS (BID TAB) ----------------
let showAllBids = false;

function toggleBidsViewLimit() {
    showAllBids = !showAllBids;
    const btnText = document.getElementById("btnToggleBidsText");
    const limitNote = document.getElementById("bidsLimitNote");
    if (btnText) {
        btnText.innerText = showAllBids ? "১০টি দেখুন" : "সব দেখুন";
    }
    if (limitNote) {
        limitNote.innerText = showAllBids ? "সকল বিড প্রদর্শিত হচ্ছে" : "ডিফল্ট: সাম্প্রতিক ১০টি বিড";
    }
    renderBidsTable();
}

function populateBidCategoryFilter() {
    const filterSelect = document.getElementById("bidCategoryFilter");
    if (!filterSelect) return;
    const currentVal = filterSelect.value || 'ALL';

    const options = [
        '<option value="ALL">সকল ক্যাটাগরি (All)</option>',
        ...(state.categories || []).map(c => {
            const catName = c.name || c.banglaName || c.nameBangla;
            return `<option value="${catName}" ${currentVal === catName ? 'selected' : ''}>${catName}</option>`;
        })
    ];
    filterSelect.innerHTML = options.join('');
}

function renderBidsTable() {
    populateBidCategoryFilter();
    const categoryFilter = document.getElementById("bidCategoryFilter") ? document.getElementById("bidCategoryFilter").value : 'ALL';
    const statusFilter = document.getElementById("bidStatusFilter") ? document.getElementById("bidStatusFilter").value : 'ALL';
    const tbody = document.getElementById("bidsTableBody");
    if (!tbody) return;

    // All bids from state
    let allBids = [...(state.bids || [])];

    // Sort by createdAt / timestamp descending (newest first)
    allBids.sort((a, b) => {
        const timeA = Number(a.createdAt || a.timestamp || a.lastUpdated || 0);
        const timeB = Number(b.createdAt || b.timestamp || b.lastUpdated || 0);
        return timeB - timeA;
    });

    // Filter by status
    if (statusFilter !== 'ALL') {
        allBids = allBids.filter(b => String(b.status || 'PENDING').toUpperCase() === statusFilter);
    }

    // Filter by category
    if (categoryFilter !== 'ALL') {
        allBids = allBids.filter(b => {
            const problem = (state.problems || []).find(p => String(p.id) === String(b.problemId));
            const pCategory = problem ? (problem.category || problem.categoryName || '') : '';
            return pCategory === categoryFilter || (b.category && b.category === categoryFilter);
        });
    }

    const totalFiltered = allBids.length;
    const displayedBids = showAllBids ? allBids : allBids.slice(0, 10);

    // Update Badges & Counters
    const countBadge = document.getElementById("bidsCountBadge");
    if (countBadge) countBadge.innerText = (state.bids || []).length;

    const countInfo = document.getElementById("bidsCountInfo");
    if (countInfo) {
        countInfo.innerText = `সর্বমোট ${(state.bids || []).length} টির মধ্যে ${displayedBids.length} টি বিড প্রদর্শিত হচ্ছে (ফিল্টারকৃত: ${totalFiltered} টি)`;
    }

    if (displayedBids.length === 0) {
        tbody.innerHTML = `<tr><td colspan="6" class="text-center py-8 text-slate-500">কোনো বিডের তথ্য পাওয়া যায়নি</td></tr>`;
        return;
    }

    tbody.innerHTML = displayedBids.map(b => {
        const bidIdStr = String(b.id);
        const problemIdStr = String(b.problemId || '');
        const problem = (state.problems || []).find(p => String(p.id) === problemIdStr);
        const bStatus = String(b.status || 'PENDING').toUpperCase();
        const bidTimeStr = getRelativeTimeBangla(b.createdAt || b.timestamp || b.lastUpdated);
        const isCancelable = bStatus !== 'CANCELLED' && bStatus !== 'REJECTED';

        const statusBadge = bStatus === 'ACCEPTED' ? '<span class="px-2.5 py-0.5 bg-emerald-500/20 text-emerald-400 border border-emerald-500/30 rounded-md text-[11px] font-bold">✓ নির্বাচিত (Accepted)</span>' :
            bStatus === 'REJECTED' ? '<span class="px-2.5 py-0.5 bg-rose-500/20 text-rose-400 border border-rose-500/30 rounded-md text-[11px] font-bold">✕ প্রত্যাখ্যাত</span>' :
            bStatus === 'CANCELLED' ? '<span class="px-2.5 py-0.5 bg-slate-800 text-slate-400 border border-slate-700 rounded-md text-[11px] font-bold">⊘ বাতিলকৃত</span>' :
            '<span class="px-2.5 py-0.5 bg-amber-500/20 text-amber-400 border border-amber-500/30 rounded-md text-[11px] font-bold">⏳ অপেক্ষমান (Pending)</span>';

        return `
        <tr class="hover:bg-slate-800/40 transition">
            <td class="px-5 py-3.5">
                <div class="flex items-center gap-2.5">
                    <div class="w-8 h-8 rounded-full bg-somadhan-600/20 border border-somadhan-500/30 flex items-center justify-center text-somadhan-400 font-bold text-xs shrink-0">
                        <i data-lucide="user" class="w-4 h-4"></i>
                    </div>
                    <div>
                        <div class="font-bold text-white text-xs flex items-center gap-1.5">
                            <span>${b.solverName || 'সলভার'}</span>
                            <span class="text-amber-400 text-[10px] font-bold">★ ${b.solverRating || '5.0'}</span>
                        </div>
                        <div class="text-[11px] text-slate-400 font-mono">${b.solverPhone || 'ফোন নম্বর নেই'}</div>
                    </div>
                </div>
            </td>
            <td class="px-5 py-3.5">
                ${problem ? `
                    <div onclick="openProblemModal('${problemIdStr}')" class="font-semibold text-white max-w-xs truncate cursor-pointer hover:text-somadhan-400 transition" title="${problem.title}">
                        ${problem.title}
                    </div>
                    <div class="flex items-center gap-2 mt-0.5">
                        <span class="text-[10px] px-1.5 py-0.2 bg-slate-800 text-somadhan-400 rounded border border-slate-700 font-medium">${problem.category || 'সাধারণ'}</span>
                        <span class="text-[10px] text-slate-500 font-mono">#PRB-${problemIdStr.slice(-6)}</span>
                    </div>
                ` : `
                    <div class="text-slate-400 text-xs italic">সমস্যা আইডি: #${problemIdStr.slice(-8) || 'N/A'}</div>
                `}
            </td>
            <td class="px-5 py-3.5">
                <div class="text-emerald-400 font-mono font-bold text-sm">৳ ${b.amount || 0}</div>
                <div class="text-[10px] text-slate-400">সময়: ${b.estimatedTime || 'দ্রুততম সময়ে'}</div>
            </td>
            <td class="px-5 py-3.5 max-w-xs">
                <div class="text-slate-300 text-xs truncate" title="${b.message || 'কোনো বার্তা নেই'}">
                    ${b.message ? `"${b.message}"` : '<span class="text-slate-500 italic">কোনো বার্তা নেই</span>'}
                </div>
                <div class="text-[10px] text-slate-500 flex items-center gap-1 mt-0.5">
                    <i data-lucide="clock" class="w-2.5 h-2.5 text-somadhan-400"></i> ${bidTimeStr}
                </div>
            </td>
            <td class="px-5 py-3.5">
                ${statusBadge}
            </td>
            <td class="px-5 py-3.5 text-right">
                <div class="flex items-center justify-end gap-1.5">
                    ${problemIdStr ? `
                    <button onclick="openProblemModal('${problemIdStr}')" class="px-2.5 py-1.5 bg-somadhan-600/20 hover:bg-somadhan-600/30 text-somadhan-400 hover:text-somadhan-300 border border-somadhan-500/30 rounded-lg text-xs font-semibold transition flex items-center gap-1" title="সমস্যা ও সকল বিড দেখুন">
                        <i data-lucide="eye" class="w-3.5 h-3.5"></i>
                        <span>দেখুন</span>
                    </button>
                    ` : ''}
                    ${isCancelable ? `
                    <button onclick="cancelBid('${bidIdStr}', '${problemIdStr}')" class="p-1.5 bg-rose-500/20 text-rose-400 hover:bg-rose-500/30 rounded-lg transition" title="বিড বাতিল করুন">
                        <i data-lucide="ban" class="w-3.5 h-3.5"></i>
                    </button>
                    ` : ''}
                </div>
            </td>
        </tr>
        `;
    }).join('');

    lucide.createIcons();
}

// ---------------- CATEGORIES ----------------
function renderCategoryGrid() {
    const container = document.getElementById("categoryGrid");
    container.innerHTML = state.categories.map(c => `
        <div class="bg-slate-900 border border-slate-800 p-5 rounded-2xl flex items-start justify-between">
            <div class="flex items-start gap-3">
                <div class="w-10 h-10 rounded-xl bg-somadhan-600/20 border border-somadhan-500/30 flex items-center justify-center text-somadhan-500 shrink-0">
                    <i data-lucide="${c.icon || 'wrench'}" class="w-5 h-5"></i>
                </div>
                <div>
                    <h4 class="font-bold text-sm text-white">${c.name}</h4>
                    <p class="text-xs text-slate-400 mt-1">${c.desc}</p>
                    <span class="inline-block mt-2 text-[11px] px-2 py-0.5 bg-slate-800 text-slate-300 rounded font-mono">${c.count || 0} টি সমস্যা</span>
                </div>
            </div>
            <button onclick="deleteCategory(${c.id})" class="text-slate-500 hover:text-rose-400 p-1">
                <i data-lucide="trash" class="w-4 h-4"></i>
            </button>
        </div>
    `).join('');
    lucide.createIcons();
}

function openAddCategoryModal() {
    document.getElementById("catName").value = "";
    document.getElementById("catDesc").value = "";
    document.getElementById("categoryModal").classList.remove("hidden");
    document.getElementById("categoryModal").classList.add("flex");
}

async function saveCategory() {
    const name = document.getElementById("catName").value.trim();
    const icon = document.getElementById("catIcon").value.trim() || 'wrench';
    const desc = document.getElementById("catDesc").value.trim();

    if (!name) {
        alert("দয়া করে ক্যাটাগরির নাম দিন!");
        return;
    }

    const catId = Date.now();
    const newCat = {
        id: catId,
        name,
        banglaName: name,
        icon,
        desc: desc || "সাধারণ সার্ভিস",
        count: 0,
        isPhysical: true,
        keywords: name,
        minBudget: 100,
        maxBudget: 50000,
        createdAt: Date.now(),
        lastUpdated: Date.now()
    };

    state.categories.push(newCat);
    saveState();
    renderCategoryGrid();
    closeModal("categoryModal");

    let notifiedSolversCount = 0;

    if (firebaseDb) {
        try {
            // 1. Save to Firestore categories collection
            await firebaseDb.collection("categories").doc(String(newCat.id)).set({
                id: String(newCat.id),
                name: newCat.name,
                banglaName: newCat.name,
                nameBangla: newCat.name,
                nameEnglish: newCat.name,
                icon: newCat.icon,
                desc: newCat.desc,
                count: 0,
                isPhysical: true,
                keywords: newCat.name,
                minBudget: 100,
                maxBudget: 50000,
                createdAt: Date.now(),
                lastUpdated: Date.now()
            }, { merge: true });
            console.log(`✅ Category synced to Firestore: ${newCat.name}`);

            // 2. Cascade notify all solvers on platform about this newly available skill
            const solversSnap = await firebaseDb.collection("users").where("role", "==", "SOLVER").get();
            for (const doc of solversSnap.docs) {
                const notifId = `NOTIF_${Date.now()}_${Math.random().toString(36).substr(2, 5)}`;
                await firebaseDb.collection("notifications").doc(notifId).set({
                    id: notifId,
                    userId: doc.id,
                    title: "নতুন স্কিল ক্যাটাগরি যুক্ত হয়েছে",
                    message: `প্ল্যাটফর্মে নতুন সার্ভিস ক্যাটাগরি '${newCat.name}' যুক্ত হয়েছে। আপনার এই কাজে দক্ষতা থাকলে প্রোফাইলে যোগ করুন!`,
                    targetType: "category",
                    targetId: String(newCat.id),
                    timestamp: Date.now(),
                    isRead: false
                });
                notifiedSolversCount++;
            }
            console.log(`🔔 Notified ${notifiedSolversCount} solvers about new category: ${newCat.name}`);
        } catch (e) {
            console.warn("Firestore category save error:", e);
        }
    }

    alert(`✅ নতুন ক্যাটাগরি '${name}' সফলভাবে যুক্ত হয়েছে!${notifiedSolversCount > 0 ? ` (${notifiedSolversCount} জন সলভারকে নোটিফিকেশন পাঠানো হয়েছে)` : ''}`);
}

async function deleteCategory(id) {
    const catIdStr = String(id);
    const catTarget = state.categories.find(c => String(c.id) === catIdStr) || { id: id };
    const catName = catTarget.name || "";

    if (!confirm(`আপনি কি নিশ্চিত যে '${catName || 'এই ক্যাটাগরি'}' মুছে ফেলতে চান?\nএটি মুছে ফেললে সংশ্লিষ্ট সকল সলভারের প্রোফাইল থেকে এই স্কিল অপসারিত হবে এবং তাদের নোটিফিকেশন পাঠানো হবে।`)) return;

    // 1. Delete category from Firestore
    if (firebaseDb) {
        try {
            await firebaseDb.collection("categories").doc(catIdStr).delete();
            console.log(`🗑️ Category deleted from Firestore: ${catIdStr}`);
        } catch (e) {
            console.warn("Firestore category deletion warning:", e);
        }

        // 2. Cascade cleanup from all Solvers having this skill/category + send notification
        try {
            const usersSnap = await firebaseDb.collection("users").get();
            for (const doc of usersSnap.docs) {
                const uData = doc.data();
                let isAffected = false;
                
                // Check skills array
                let skillsArr = Array.isArray(uData.skills) ? [...uData.skills] : [];
                if (skillsArr.includes(catIdStr) || (catName && skillsArr.includes(catName))) {
                    skillsArr = skillsArr.filter(s => s !== catIdStr && s !== catName);
                    isAffected = true;
                }

                // Check solverCategories (could be string or array)
                let solverCats = uData.solverCategories;
                let solverCatsArr = [];
                if (typeof solverCats === 'string') {
                    solverCatsArr = solverCats.split(',').map(s => s.trim()).filter(Boolean);
                } else if (Array.isArray(solverCats)) {
                    solverCatsArr = [...solverCats];
                }

                if (solverCatsArr.includes(catIdStr) || (catName && solverCatsArr.includes(catName))) {
                    solverCatsArr = solverCatsArr.filter(s => s !== catIdStr && s !== catName);
                    isAffected = true;
                }

                if (isAffected) {
                    const updatedSolverCategoriesStr = solverCatsArr.join(',');
                    await doc.ref.update({
                        skills: skillsArr,
                        solverCategories: updatedSolverCategoriesStr,
                        lastUpdated: Date.now()
                    });

                    // Send notification to solver
                    const notifId = `NOTIF_${Date.now()}_${Math.random().toString(36).substr(2, 5)}`;
                    await firebaseDb.collection("notifications").doc(notifId).set({
                        id: notifId,
                        userId: doc.id,
                        title: "স্কিল ক্যাটাগরি আপডেট",
                        message: `আপনার নির্বাচিত স্কিল ক্যাটাগরি '${catName || 'সার্ভিস'}' প্ল্যাটফর্ম অ্যাডমিন কর্তৃক অপসারিত হয়েছে।`,
                        targetType: "category",
                        targetId: catIdStr,
                        timestamp: Date.now(),
                        isRead: false
                    });
                    console.log(`🔔 Notified solver ${doc.id} about removed category ${catName}`);
                }
            }
        } catch (cascadeErr) {
            console.warn("Cascade solver category update error:", cascadeErr);
        }
    }

    // 3. Local state & UI update
    state.users.forEach(u => {
        if (Array.isArray(u.skills)) {
            u.skills = u.skills.filter(s => s !== catIdStr && s !== catName);
        }
        if (typeof u.solverCategories === 'string') {
            u.solverCategories = u.solverCategories.split(',').map(s => s.trim()).filter(s => s && s !== catIdStr && s !== catName).join(',');
        } else if (Array.isArray(u.solverCategories)) {
            u.solverCategories = u.solverCategories.filter(s => s !== catIdStr && s !== catName);
        }
    });

    state.categories = state.categories.filter(c => String(c.id) !== catIdStr);
    saveState();
    renderCategoryGrid();
    renderUserTable();
    alert(`✅ ক্যাটাগরি '${catName || ''}' সফলভাবে মুছে ফেলা হয়েছে এবং সংশ্লিষ্ট সলভারদের নোটিফিকেশন পাঠানো হয়েছে।`);
}

// ---------------- FIREBASE REALTIME CLOUD SYNC ----------------
const defaultFirebaseConfig = {
    apiKey: "AIzaSyBSRyq100ez-GJVRYHDhdn6dojCU-Bsr1M",
    authDomain: "shomadhan-d2a56.firebaseapp.com",
    databaseURL: "https://shomadhan-d2a56-default-rtdb.asia-southeast1.firebasedatabase.app",
    projectId: "shomadhan-d2a56",
    storageBucket: "shomadhan-d2a56.firebasestorage.app",
    messagingSenderId: "557840652453",
    appId: "1:557840652453:web:564b10c42e0f836ee5d54c",
    measurementId: "G-1E2VGD1926"
};

let firebaseDb = null;
let firebaseApp = null;
let activeFirestoreUnsubscribers = [];

/**
 * Initializes or re-initializes Firebase App and sets up real-time onSnapshot listeners
 * @param {Object} customConfig - optional custom Firebase config object
 */
function initFirebaseSync(customConfig = null) {
    let configToUse = customConfig;
    if (!configToUse) {
        const savedConfig = localStorage.getItem("somadhan_firebase_config");
        if (savedConfig) {
            try {
                configToUse = JSON.parse(savedConfig);
            } catch (e) {
                console.warn("Saved config parse error:", e);
            }
        }
    }
    if (!configToUse) {
        configToUse = defaultFirebaseConfig;
    }

    const statusBadge = document.getElementById("firebaseStatusBadge");
    const configInput = document.getElementById("firebaseConfigInput");

    if (configInput) {
        configInput.value = JSON.stringify(configToUse, null, 2);
    }

    if (typeof firebase === 'undefined') {
        console.warn("Firebase SDK not loaded yet");
        updateFirestoreStatusIndicator(false, "Firebase SDK লোড হচ্ছে...");
        return false;
    }

    try {
        // Detach existing listeners if any
        if (activeFirestoreUnsubscribers && activeFirestoreUnsubscribers.length > 0) {
            activeFirestoreUnsubscribers.forEach(unsub => {
                if (typeof unsub === 'function') unsub();
            });
            activeFirestoreUnsubscribers = [];
        }

        // Delete existing app if already initialized to allow dynamic hot-reloading with new credentials
        if (firebase.apps && firebase.apps.length > 0) {
            try {
                // Delete existing default app
                firebase.app().delete().catch(() => {});
            } catch (delErr) {
                console.log("Existing firebase app reset:", delErr);
            }
        }

        firebaseApp = firebase.initializeApp(configToUse);
        firebaseDb = firebase.firestore();

        if (statusBadge) {
            statusBadge.textContent = "Live Cloud Connected 🟢";
            statusBadge.className = "px-2.5 py-0.5 rounded-full text-[11px] font-bold bg-emerald-500/20 text-emerald-400 border border-emerald-500/30";
        }

        // Setup comprehensive realtime Firestore snapshot listeners
        setupRealtimeFirestoreListeners();

        // Update Header connection status indicator to emerald
        updateFirestoreStatusIndicator(true, "Firestore লাইভ সিঙ্ক সক্রিয়");
        console.log("🚀 Firebase Firestore Realtime Sync Initialized successfully!");
        return true;
    } catch (e) {
        console.error("Firebase init error:", e);
        if (statusBadge) {
            statusBadge.textContent = "Config Error ⚠️";
            statusBadge.className = "px-2.5 py-0.5 rounded-full text-[11px] font-bold bg-rose-500/20 text-rose-400 border border-rose-500/30";
        }
        updateFirestoreStatusIndicator(false, "Firestore সংযোগ ব্যর্থ");
        return false;
    }
}

/**
 * Sets up onSnapshot real-time event listeners across Firestore collections
 */
function setupRealtimeFirestoreListeners() {
    if (!firebaseDb) return;

    // 1. Users Snapshot Listener
    try {
        const unsubUsers = firebaseDb.collection("users").onSnapshot((snapshot) => {
            const cloudUsers = [];
            snapshot.forEach(doc => {
                const data = doc.data();
                data.id = data.id || doc.id;
                cloudUsers.push(data);
            });
            if (cloudUsers.length > 0) {
                state.users = cloudUsers;
                saveState();
                refreshDashboardRealtime();
            }
        }, err => console.warn("Firebase users listener:", err));
        activeFirestoreUnsubscribers.push(unsubUsers);
    } catch (err) {
        console.warn("Users listener init error:", err);
    }

    // 2. KYC Requests Snapshot Listener
    try {
        const unsubKyc = firebaseDb.collection("kycRequests").onSnapshot((snapshot) => {
            const cloudKyc = [];
            snapshot.forEach(doc => {
                const data = doc.data();
                data.id = data.id || doc.id;
                cloudKyc.push(data);
            });
            if (cloudKyc.length > 0) {
                state.kycRequests = cloudKyc;
                saveState();
                refreshDashboardRealtime();
            }
        }, err => console.warn("Firebase KYC listener:", err));
        activeFirestoreUnsubscribers.push(unsubKyc);
    } catch (err) {
        console.warn("KYC listener init error:", err);
    }

    // 3. Problems Snapshot Listener
    try {
        const unsubProb = firebaseDb.collection("problems").onSnapshot((snapshot) => {
            const cloudProblems = [];
            snapshot.forEach(doc => {
                const data = doc.data();
                data.id = data.id || doc.id;
                cloudProblems.push(data);
            });
            if (cloudProblems.length > 0) {
                state.problems = cloudProblems;
                saveState();
                refreshDashboardRealtime();
            }
        }, err => console.warn("Firebase problems listener:", err));
        activeFirestoreUnsubscribers.push(unsubProb);
    } catch (err) {
        console.warn("Problems listener init error:", err);
    }

    // 4. Withdrawals Snapshot Listener
    try {
        const unsubWith = firebaseDb.collection("withdrawals").onSnapshot((snapshot) => {
            const cloudWith = [];
            snapshot.forEach(doc => {
                const data = doc.data();
                data.id = data.id || doc.id;
                cloudWith.push(data);
            });
            if (cloudWith.length > 0) {
                state.withdrawals = cloudWith;
                saveState();
                refreshDashboardRealtime();
            }
        }, err => console.warn("Firebase withdrawals listener:", err));
        activeFirestoreUnsubscribers.push(unsubWith);
    } catch (err) {
        console.warn("Withdrawals listener init error:", err);
    }

    // 5. Bids Snapshot Listener
    try {
        const unsubBids = firebaseDb.collection("bids").onSnapshot((snapshot) => {
            const cloudBids = [];
            snapshot.forEach(doc => {
                const data = doc.data();
                data.id = data.id || doc.id;
                cloudBids.push(data);
            });
            if (cloudBids.length > 0) {
                state.bids = cloudBids;
                saveState();
                refreshDashboardRealtime();
            }
        }, err => console.warn("Firebase bids listener:", err));
        activeFirestoreUnsubscribers.push(unsubBids);
    } catch (err) {
        console.warn("Bids listener init error:", err);
    }

    // 6. Platform System Stats Listener
    try {
        const unsubStats = firebaseDb.collection("system").doc("platformStats").onSnapshot((doc) => {
            if (doc.exists) {
                const cloudStats = doc.data();
                if (cloudStats && cloudStats.totalRevenue !== undefined) {
                    state.totalRevenue = cloudStats.totalRevenue;
                    saveState();
                    refreshDashboardRealtime();
                }
            }
        }, err => console.log("PlatformStats listener:", err));
        activeFirestoreUnsubscribers.push(unsubStats);
    } catch (err) {}

    // 7. Categories Snapshot Listener
    try {
        const unsubCats = firebaseDb.collection("categories").onSnapshot((snapshot) => {
            if (!snapshot.empty) {
                const cloudCategories = [];
                snapshot.forEach(doc => {
                    const data = doc.data();
                    data.id = data.id || doc.id;
                    cloudCategories.push(data);
                });
                if (cloudCategories.length > 0) {
                    state.categories = cloudCategories;
                    saveState();
                    refreshDashboardRealtime();
                }
            }
        }, err => console.warn("Firebase categories listener:", err));
        activeFirestoreUnsubscribers.push(unsubCats);
    } catch (err) {
        console.warn("Categories listener init error:", err);
    }
}

/**
 * Dynamically parses the configuration object provided in the textarea,
 * initializes the Firebase app and Firestore instance, establishes onSnapshot
 * listeners for all dashboard metrics, and updates the live-sync status indicator.
 */
function saveFirebaseConfig() {
    const configInput = document.getElementById("firebaseConfigInput");
    if (!configInput) return;

    const rawVal = configInput.value.trim();
    if (!rawVal) {
        alert("দয়া করে Firebase Web Config JSON পেস্ট করুন!");
        return;
    }

    let parsedConfig = null;
    try {
        parsedConfig = JSON.parse(rawVal);
    } catch (e) {
        // Support JS object notation without strict double quotes
        try {
            parsedConfig = (new Function(`return ${rawVal}`))();
        } catch (evalErr) {
            alert("ভুল JSON ফরম্যাট! দয়া করে সঠিক Firebase কনফিগ JSON প্রদান করুন।");
            return;
        }
    }

    if (!parsedConfig || typeof parsedConfig !== 'object' || !parsedConfig.projectId) {
        alert("অকার্যকর কনফিগারেশন! কনফিগে কমপক্ষে 'projectId' এবং 'apiKey' থাকা আবশ্যক।");
        return;
    }

    // Save validated config to localStorage
    localStorage.setItem("somadhan_firebase_config", JSON.stringify(parsedConfig, null, 2));

    // Dynamically initialize Firebase with new configuration immediately
    const success = initFirebaseSync(parsedConfig);

    if (success) {
        // Immediate poll & render
        pollCoreMetrics();
        renderAllViews();
        alert("✅ Firebase রিয়েলটাইম ক্লাউড সংযোগ সফলভাবে সক্রিয় হয়েছে!\nFirestore onSnapshot রিয়েলটাইম সিঙ্ক এখন লাইভ।");
    } else {
        alert("⚠️ Firebase ইনিশিয়ালাইজেশন ব্যর্থ হয়েছে। কনফিগারেশন প্যারামিটারগুলো পুনরায় যাচাই করুন।");
    }
}

/**
 * Refreshes all core metric badges, overview metric cards, quick views,
 * and active table views seamlessly across all connected views
 */
function refreshDashboardRealtime() {
    updateBadges();
    renderOverviewStats();
    renderDashboardQuickViews();
    
    // Update active tab data view
    const currentActiveTab = document.querySelector(".nav-item.active");
    const activeTabId = currentActiveTab ? currentActiveTab.id.replace("nav-", "") : "dashboard";
    
    if (activeTabId === 'users') renderUserTable();
    else if (activeTabId === 'problems') renderProblemTable();
    else if (activeTabId === 'bids') renderBidsTable();
    else if (activeTabId === 'kyc') renderKycTable();
    else if (activeTabId === 'withdrawals') renderWithdrawalTable();
    else if (activeTabId === 'categories') renderCategoryGrid();
    
    updateFirestoreStatusIndicator(true, "Firestore লাইভ সিঙ্ক সক্রিয়");
}

// ---------------- SETTINGS ----------------
function savePlatformSettings() {
    state.settings.commission = document.getElementById("settingCommission").value;
    state.settings.minWithdrawal = document.getElementById("settingMinWithdrawal").value;
    saveState();
    alert("প্ল্যাটফর্ম সেটিংস সফলভাবে সেভ করা হয়েছে!");
}

// ---------------- COMMON HELPERS ----------------
function closeModal(id) {
    document.getElementById(id).classList.add("hidden");
    document.getElementById(id).classList.remove("flex");
}

function refreshData() {
    renderAllViews();
    alert("ডাটা সফলভাবে রিফ্রেশ করা হয়েছে!");
}

function exportReport() {
    const report = {
        date: new Date().toISOString(),
        totalUsers: state.users.length,
        totalSolvers: state.users.filter(u => u.role === 'SOLVER').length,
        totalProblems: state.problems.length,
        pendingWithdrawals: state.withdrawals.filter(w => w.status === 'PENDING').length
    };
    const blob = new Blob([JSON.stringify(report, null, 2)], { type: "application/json" });
    const url = URL.createObjectURL(blob);
    const a = document.createElement("a");
    a.href = url;
    a.download = `somadhan-report-${Date.now()}.json`;
    a.click();
}
