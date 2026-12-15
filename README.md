# 📱 PesaTrack: Automated Smart Financial Tracker

<p align="center">
  <img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher.webp" width="120" height="120" alt="PesaTrack logo" />
</p>

<p align="center">
  <b>Your money, tracked automatically. Built for M-PESA, Kenyan banks and modern mobile money.</b>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Platform-Android-green?logo=android" alt="Android" />
  <img src="https://img.shields.io/badge/Kotlin-2.1.0-purple?logo=kotlin" alt="Kotlin" />
  <img src="https://img.shields.io/badge/UI-Jetpack%20Compose-blue?logo=jetpackcompose" alt="Jetpack Compose" />
  <img src="https://img.shields.io/badge/Database-Room-red" alt="Room" />
  <img src="https://img.shields.io/badge/Firebase-Auth%20%7C%20AI%20Logic%20%7C%20App%20Check-orange?logo=firebase" alt="Firebase" />
  <img src="https://img.shields.io/badge/AI-Gemini-4285F4?logo=googlegemini" alt="Gemini" />
  <img src="https://img.shields.io/badge/Min%20SDK-26%20(Android%208.0)-brightgreen" alt="Min SDK" />
</p>

---

## 💡 About

Most people give up on expense tracking within days because typing every purchase is tedious. **PesaTrack** removes the typing. It reads the transaction messages your phone already receives (M-PESA, Airtel Money, banks, PayPal and others), records each one, sorts it into a category and shows you where your money is going.

It also includes **PesaBot**, an AI money coach that answers questions using your own spending summary, and tools built for Kenyan users, such as an M-PESA and bank fee calculator and Money Market Fund (MMF) growth projections.

---

## ✨ Features

### ⚡ Automatic transaction capture
- **Live notification reader:** picks up new transaction notifications in the background (`NotificationListenerService`). Only messages from financial apps and senders are read; chats and other notifications are ignored.
- **SMS history import:** scan your existing SMS inbox once to fill in past transactions, keeping each message's original date.
- **Duplicate protection:** the same transaction arriving by SMS and by notification is only recorded once.
- **Supported sources:**
  - **Mobile money:** Safaricom M-PESA (Send Money, Paybill, Buy Goods/Till, Pochi la Biashara, withdrawals, Fuliza, M-Shwari), Airtel Money
  - **Banks:** Equity, KCB, NCBA, Co-op, Stanbic and generic bank alerts
  - **Investments and MMFs:** Sanlam, CIC, Britam, Genghis and others
  - **International:** PayPal, Payoneer, Wise, Remitly, WorldRemit
- **Manual test tool:** paste any transaction message to preview how it will be read before saving it.

### 💱 Multi-currency
- Each transaction stores its own currency.
- Totals are converted to your chosen display currency using live exchange rates (cached for offline use).

### 📊 Dashboard and reports
- Income vs expenses donut chart with your balance in the centre.
- Filter by week, month, quarter, year or a custom date range.
- Automatic categories (Food, Transport, Utilities, Salary, Transfers and more), which you can edit.
- **PDF monthly statements** and shareable text reports.

### 🎯 Budgets and goals
- Spending limits per category, with a notification when you get close.
- Savings goals with progress tracking and reminders.
- Recurring expenses such as rent and subscriptions.
- **MMF growth projections:** see how regular contributions could grow over time.
- End-of-month financial health check, run automatically.

### 🧮 Fee calculator
- Works out the charges before you send: M-PESA send money, Paybill, agent and ATM withdrawals, Equity and NCBA to M-PESA, and PesaLink.

### 🤖 PesaBot AI advisor
- Chat with a personal finance coach powered by **Google Gemini** through **Firebase AI Logic**.
- Answers are based on your current income, expenses, top categories and goals.
- Understands Kenyan money: M-PESA, Fuliza, SACCOs, chamas and MMFs.
- Replies in the app language you choose.
- No API key is stored in the app. Requests go through Firebase and are protected by **App Check**.

### 🌍 Languages and accessibility
- 8 languages: English, Kiswahili, Français, Afrikaans, Español, Italiano, Deutsch and العربية (with right-to-left layout).
- **Voice reader** that reads figures and summaries aloud using Android text-to-speech.

### 🔐 Account security
- Email and password sign-up with **Firebase email verification**.
- **Forgot password** through a Firebase reset link sent to your registered email.
- Passwords stored on the device are hashed with **PBKDF2-SHA256** (120,000 iterations, random salt).
- Sign-in lockout after repeated wrong attempts.

---

## 🛠️ Architecture and tech stack

| Area | Technology |
|---|---|
| Language | Kotlin 2.1 |
| UI | Jetpack Compose, Material 3 |
| Architecture | MVVM with a repository layer |
| Local storage | Room (SQLite) with KSP, Jetpack DataStore |
| Async | Kotlin Coroutines, StateFlow |
| Background work | WorkManager |
| Authentication | Firebase Authentication |
| AI | Firebase AI Logic (Gemini Developer API) |
| API protection | Firebase App Check (Play Integrity in release, debug provider in debug) |
| Build | Gradle (Kotlin DSL) with a version catalog, AGP 8.7 |

---

## 📁 Project structure

```text
com.example.pesatrack/
├── data/
│   ├── local/
│   │   ├── dao/              # Room data access objects
│   │   ├── entity/           # Transactions, categories, budgets, goals, recurring expenses
│   │   └── database/         # AppDatabase and migrations
│   ├── preferences/          # User settings (DataStore)
│   └── repository/           # FinanceRepository
├── di/                       # App-wide dependencies
├── services/
│   └── TransactionNotificationListenerService.kt   # Live notification reader
├── ui/
│   ├── components/           # Charts, logo, shared widgets
│   ├── dialogs/              # Message reader and other dialogs
│   ├── navigation/           # App navigation
│   ├── screens/              # Dashboard, History, Goals, Reports, Advisor, Budget, Calculator, Login...
│   ├── theme/                # Colours, typography
│   └── viewmodel/            # MainViewModel
├── util/
│   ├── TransactionParser.kt       # Reads M-PESA, bank and payment messages
│   ├── SmsInboxScanner.kt         # Imports SMS history
│   ├── GeminiAdvisorService.kt    # PesaBot (Firebase AI Logic)
│   ├── FirebaseAuthHelper.kt      # Sign-up, verification, password reset
│   ├── SecurityUtil.kt            # Password hashing
│   ├── TariffHelper.kt            # Fee calculator
│   ├── CurrencyExchangeHelper.kt  # Exchange rates
│   ├── SavingsGrowthHelper.kt     # MMF projections
│   └── PdfReportGenerator.kt      # PDF statements
├── viewmodel/                # ChatViewModel (PesaBot)
└── workers/                  # Monthly audit and goal reminders
```

---

## 🚀 Getting started

### Requirements
- Android Studio Ladybug or newer
- JDK 17
- Android SDK 35 (min SDK 26, Android 8.0)
- A Firebase project (free Spark plan is enough)

### Setup

1. **Clone the repository**
   ```bash
   git clone https://github.com/Emmanuel-Igathe/PesaTrack.git
   cd PesaTrack
   ```

2. **Connect Firebase**
   - Create a project in the [Firebase Console](https://console.firebase.google.com).
   - Add an Android app with the package name **`com.littlepeopleintech.PesaTrack`**.
   - Download `google-services.json` and place it in the `app/` folder.
   - **Authentication** → Sign-in method → enable **Email/Password**.
   - **AI Logic** → get started with the **Gemini Developer API**.
   - **App Check** → register the app with **Play Integrity** (needed for release builds).

3. **Allow your debug build through App Check**
   - Run the app once in debug mode and open Logcat.
   - Search for `DebugAppCheckProvider` and copy the debug secret it prints.
   - In Firebase, go to **App Check** → **Apps** → ⋮ → **Manage debug tokens** and add it.

4. **Build and run**
   ```bash
   ./gradlew installDebug
   ```
   Or press **Run** in Android Studio with your phone connected over USB (USB debugging on).

> No Gemini API key is needed in `local.properties`. PesaBot authenticates through Firebase.

---

## 🔒 Permissions and privacy

| Permission | Why it's needed |
|---|---|
| `READ_SMS` | Import past transaction messages, only when you choose to |
| Notification access | Record new transactions as they arrive |
| `POST_NOTIFICATIONS` | Budget alerts, goal reminders, monthly check |
| `INTERNET` | Sign-in, PesaBot, exchange rates |

**What stays on your phone:** all transactions, balances and message text are stored only in the app's local database.

**What leaves your phone:**
- **Firebase Authentication:** your email address and password, to create and verify your account.
- **PesaBot (Google Gemini via Firebase):** when you chat, your question plus a short summary of your finances (totals, top categories, goals) is sent so the answer can be personal. Raw SMS messages are never sent.
- **Exchange rates:** fetched from a public rates service; no personal data is sent.

PesaTrack never asks for your M-PESA PIN, bank passwords or card numbers.

---

## 🗺️ Roadmap
- Profile page (view, edit and delete your account)
- Streaming PesaBot replies for faster responses
- Play Store release

---

## 👤 Author

**Emmanuel Igathe** ([@Emmanuel-Igathe](https://github.com/Emmanuel-Igathe))
