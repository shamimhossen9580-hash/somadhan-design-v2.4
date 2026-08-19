/**
 * সমাধান (Somadhan) - Central REST API & Web Admin Server
 * Run this on your cPanel Node.js App or VPS (Ubuntu/Nginx)
 * Works out of the box with `npm start`
 */

const express = require('express');
const cors = require('cors');
const path = require('path');

const app = express();
const PORT = process.env.PORT || 5000;

// Middleware
app.use(cors());
app.use(express.json());
app.use(express.static(path.join(__dirname)));

// In-Memory Database (Plug-and-play for quick hosting, easily swappable with MySQL/PostgreSQL/MongoDB)
let database = {
    users: [],
    kycRequests: [],
    withdrawals: [],
    problems: [],
    categories: [],
    settings: {
        commission: 5,
        minWithdrawal: 100
    }
};

// ---------------- REST API ROUTES ----------------

// 1. Health check & Stats
app.get('/api/health', (req, res) => {
    res.json({ status: 'ok', service: 'Somadhan Central API Server', time: new Date() });
});

app.get('/api/stats', (req, res) => {
    const totalUsers = database.users.length;
    const totalSolvers = database.users.filter(u => u.role === 'SOLVER').length;
    const totalProblems = database.problems.length;
    const pendingKyc = database.kycRequests.filter(k => k.status === 'PENDING').length;
    const pendingWithdrawals = database.withdrawals.filter(w => w.status === 'PENDING').length;
    
    res.json({
        totalUsers,
        totalSolvers,
        totalProblems,
        pendingKyc,
        pendingWithdrawals,
        totalRevenue: 842500,
        commissionEarned: 42125
    });
});

// 2. Admin Auth
app.post('/api/auth/admin-login', (req, res) => {
    const { email, password } = req.body;
    if (email === "admin@somadhan.com" && password === "admin123") {
        return res.json({ success: true, token: "jwt_somadhan_admin_token_xyz999", user: { name: "Super Admin", email } });
    }
    return res.status(401).json({ success: false, message: "ভুল ইমেইল বা পাসওয়ার্ড!" });
});

// 3. User & Solver Management
app.get('/api/users', (req, res) => {
    res.json(database.users);
});

app.patch('/api/users/:id/ban', (req, res) => {
    const userId = parseInt(req.params.id);
    const user = database.users.find(u => u.id === userId);
    if (!user) return res.status(404).json({ error: "ইউজার পাওয়া যায়নি" });
    user.banned = !user.banned;
    res.json({ success: true, banned: user.banned });
});

// 4. KYC Management
app.get('/api/kyc', (req, res) => {
    res.json(database.kycRequests);
});

app.post('/api/kyc/:id/approve', (req, res) => {
    const id = parseInt(req.params.id);
    const kyc = database.kycRequests.find(k => k.id === id);
    if (!kyc) return res.status(404).json({ error: "KYC আবেদন পাওয়া যায়নি" });
    
    kyc.status = "APPROVED";
    const user = database.users.find(u => u.id === kyc.userId || u.phone === kyc.phone);
    if (user) user.isKycVerified = true;
    
    res.json({ success: true, message: "KYC সফলভাবে অনুমোদিত এবং সলভার Green Verified করা হয়েছে!" });
});

app.post('/api/kyc/:id/reject', (req, res) => {
    const id = parseInt(req.params.id);
    const { reason } = req.body;
    const kyc = database.kycRequests.find(k => k.id === id);
    if (!kyc) return res.status(404).json({ error: "KYC আবেদন পাওয়া যায়নি" });
    
    kyc.status = "REJECTED";
    kyc.rejectReason = reason || "অসম্পূর্ণ তথ্য";
    const user = database.users.find(u => u.id === kyc.userId);
    if (user) user.isKycVerified = false;

    res.json({ success: true, message: "KYC বাতিল করা হয়েছে" });
});

// 5. Withdrawals
app.get('/api/withdrawals', (req, res) => {
    res.json(database.withdrawals);
});

app.post('/api/withdrawals/:id/approve', (req, res) => {
    const id = parseInt(req.params.id);
    const { trxId } = req.body;
    if (!trxId) return res.status(400).json({ error: "TrxID প্রদান করা আবশ্যক" });

    const w = database.withdrawals.find(item => item.id === id);
    if (!w) return res.status(404).json({ error: "উইথড্রয়াল রিকোয়েস্ট পাওয়া যায়নি" });

    w.status = "APPROVED";
    w.trxId = trxId;
    res.json({ success: true, message: "উইথড্রয়াল পরিশোধ নিশ্চিত করা হয়েছে!" });
});

// 6. Problems & Categories
app.get('/api/problems', (req, res) => {
    res.json(database.problems);
});

app.delete('/api/problems/:id', (req, res) => {
    const id = parseInt(req.params.id);
    database.problems = database.problems.filter(p => p.id !== id);
    res.json({ success: true, message: "সমস্যা পোস্টটি সফলভাবে ডিলিট করা হয়েছে" });
});

app.get('/api/categories', (req, res) => {
    res.json(database.categories);
});

// Serve frontend admin SPA for any other route
app.get('*', (req, res) => {
    res.sendFile(path.join(__dirname, 'index.html'));
});

// Start Server
app.listen(PORT, () => {
    console.log(`=========================================`);
    console.log(`🚀 সমাধান (Somadhan) Admin & API Server`);
    console.log(`🌐 Running on: http://localhost:${PORT}`);
    console.log(`💼 Ready to deploy on cPanel / VPS`);
    console.log(`=========================================`);
});
