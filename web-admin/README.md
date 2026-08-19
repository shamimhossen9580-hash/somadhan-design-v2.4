# 🌐 সমাধান (Somadhan) - Web Admin Panel & API Deployment Guide

আপনার নিজস্ব ডোমেইন (যেমন: `admin.yourdomain.com`) এবং ওয়েব হোস্টিংয়ে (cPanel, Hostinger, Namecheap, VPS ইত্যাদি) অ্যাডমিন প্যানেলটি কীভাবে আপলোড ও চালু করবেন তার সহজ নির্দেশিকা নিচে দেওয়া হলো:

---

## 📁 এই ফোল্ডারের ফাইলসমূহ:
1. `index.html` — আধুনিক Tailwind CSS ও Lucide Icons যুক্ত রেসপন্সিভ সিঙ্গেল-পেজ অ্যাডমিন ড্যাশবোর্ড UI
2. `app.js` — ড্যাশবোর্ড লজিক, চার্ট, KYC অনুমোদন, বিকাশ/নগদ পেআউট ও ইউজার কন্ট্রোল ইঞ্জিন
3. `server.js` — সেন্ট্রাল REST API ব্যাকএন্ড সার্ভার (Node.js Express)
4. `package.json` — সার্ভার ডিপেনডেন্সি ও স্ক্রিপ্ট কনফিগারেশন

---

## 🚀 মেথড ১: cPanel হোস্টিংয়ে আপলোড (সবচেয়ে সহজ - স্ট্যাটিক মোড)

যদি আপনি শুধু cPanel ফাইল ম্যানেজার দিয়ে কোনো কোডিং ছাড়াই অ্যাডমিন প্যানেল চালাতে চান:

1. **সাবডোমেইন তৈরি করুন:**
   - cPanel-এ লগইন করে **Subdomains** অপশনে যান।
   - `admin` নামে একটি সাবডোমেইন তৈরি করুন (যেমন: `admin.yourdomain.com`)। এর ফলে `public_html/admin` নামে একটি ফোল্ডার তৈরি হবে।
2. **ফাইল আপলোড করুন:**
   - cPanel-এর **File Manager** ওপেন করে `public_html/admin` ফোল্ডারে প্রবেশ করুন।
   - `web-admin` ফোল্ডারের ভেতরের ফাইলগুলো (`index.html`, `app.js`) সরাসরি আপলোড করুন।
3. **ব্রাউজারে ওপেন করুন:**
   - আপনার ব্রাউজারে যান: `https://admin.yourdomain.com`
   - ডেমো লগইন ক্রেডেনশিয়াল:
     - **ইমেইল:** `admin@somadhan.com`
     - **পাসওয়ার্ড:** `admin123`

---

## ⚡ মেথড ২: cPanel "Setup Node.js App" দিয়ে API সহ চালানো

যদি আপনি ব্যাকএন্ড API এবং ডাটাবেজ সহ চালাতে চান:

1. cPanel থেকে **Setup Node.js App** অপশনে যান।
2. **Create Application**-এ ক্লিক করুন:
   - **Node.js Version:** 18.x বা 20.x সিলেক্ট করুন।
   - **Application Root:** `admin`
   - **Application URL:** `admin.yourdomain.com`
   - **Application startup file:** `server.js`
3. ফাইল ম্যানেজারে গিয়ে `package.json`, `server.js`, `index.html`, `app.js` আপলোড করুন।
4. Node.js App ম্যানেজারে ফিরে এসে **"Run NPM Install"** বাটনে ক্লিক করুন।
5. **Restart Application** দিন। আপনার সম্পূর্ণ API ও অ্যাডমিন প্যানেল লাইভ হয়ে যাবে!

---

## 🖥️ মেথড ৩: VPS হোস্টিংয়ে চালানো (Ubuntu / DigitalOcean / Linode)

```bash
# ১. রিপোজিটরি ক্লোন বা ফাইল কপি করুন
cd web-admin

# ২. ডিপেনডেন্সি ইনস্টল করুন
npm install

# ৩. PM2 দিয়ে ব্যাকগ্রাউন্ডে চালু রাখুন
npm install -g pm2
pm2 start server.js --name "somadhan-admin"
pm2 startup
pm2 save
```

---

## ⚡ মেথড ৪: Firebase Realtime Cloud Sync (অ্যাপ ও অ্যাডমিন লাইভ কানেক্ট)

1. [Firebase Console](https://console.firebase.google.com)-এ গিয়ে একটি প্রজেক্ট তৈরি করুন (বা পূর্বের প্রজেক্ট ওপেন করুন)।
2. **Build ➜ Firestore Database** তৈরি করুন (Test Mode-এ চালু করুন)।
3. **Project Settings ➜ General** থেকে Web App যোগ করে Firebase Config JSON কপি করুন:
   ```json
   {
     "apiKey": "AIzaSy...",
     "authDomain": "somadhan-xyz.firebaseapp.com",
     "projectId": "somadhan-xyz",
     "storageBucket": "somadhan-xyz.appspot.com",
     "messagingSenderId": "...",
     "appId": "..."
   }
   ```
4. অ্যাডমিন প্যানেলে লগইন করে **⚙️ প্ল্যাটফর্ম সেটিংস** ট্যাবে যান।
5. **Firebase Realtime Cloud Sync** বক্সে উক্ত JSON টি পেস্ট করে **"Firebase কানেকশন সক্রিয় করুন"** বাটনে চাপুন।
6. সাথে সাথে স্ট্যাটাস **"Live Cloud Connected 🟢"** হয়ে যাবে এবং অ্যান্ড্রয়েড অ্যাপের প্রতিটি ইউজার, সমস্যা, KYC এবং উইথড্রয়াল অ্যাডমিন প্যানেলে রিয়েলটাইমে সিঙ্ক হবে!

---

## 🛠️ অ্যাডমিন প্যানেলের প্রধান সুবিধাসমূহ:
- **📊 রিয়েলটাইম মেট্রিক্স ও চার্ট:** মোট ইউজার, সলভার, সমাধানকৃত সমস্যা ও কমিশন আয়।
- **🪪 KYC ভেরিফিকেশন প্যানেল:** NID প্রিভিউ দেখে এক ক্লিকে **Approve (Green Verified)** বা রিজেক্ট করা।
- **💰 বিকাশ/নগদ/রকেট উইথড্রয়াল:** TrxID দিয়ে পেমেন্ট কনফার্মেশন ও রিফান্ড ম্যানেজমেন্ট।
- **👥 ইউজার ও সলভার কন্ট্রোল:** ব্যান/আনব্যান, রোল পরিবর্তন ও প্রোফাইল মনিটরিং।
- **📋 পোস্ট ও বিড মনিটরিং:** স্প্যাম বা অননুমোদিত সমস্যা পোস্ট মুছে ফেলা।
- **⚙️ প্ল্যাটফর্ম কনফিগারেশন:** প্ল্যাটফর্ম ফি/কমিশন পার্সেন্টেজ এবং মিনিমাম উইথড্র লিমিট পরিবর্তন।
