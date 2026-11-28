# 📱 PesaTrack — Automated Smart Financial Tracker

<p align="center">
  <img src="app/src/main/res/drawable/ic_launcher_foreground.xml" width="120" height="120" alt="PesaTrack Logo" />
</p>

<p align="center">
  <b>Effortless financial clarity, built for mobile money and modern banking ecosystems.</b>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Platform-Android-green?logo=android" alt="Android" />
  <img src="https://img.shields.io/badge/Language-Kotlin%202.1.0-purple?logo=kotlin" alt="Kotlin" />
  <img src="https://img.shields.io/badge/UI-Jetpack%20Compose-blue?logo=jetpackcompose" alt="Jetpack Compose" />
  <img src="https://img.shields.io/badge/Database-Room%20(SQLite)-red" alt="Room" />
  <img src="https://img.shields.io/badge/Auth-Firebase%20Authentication-orange?logo=firebase" alt="Firebase Auth" />
  <img src="https://img.shields.io/badge/Min%20SDK-26%20(Android%208.0)-brightgreen" alt="Min SDK" />
</p>

---

## 💡 About PesaTrack

Manual expense tracking is time-consuming and often abandoned within days. **PesaTrack** solves this by listening to incoming financial notifications and scanning transaction SMS receipts automatically on-device.

From local East African mobile money (M-PESA, Airtel Money, local commercial banks, and Money Market Funds) to global freelance gateways (PayPal, Payoneer, Wise), PesaTrack parses transactions, automatically categorizes them, and provides immediate visual feedback on spending habits without ever compromising private banking credentials.

---

## ✨ Key Features

### ⚡ Automated Financial Parser & Inbox Scanner
- **Real-Time Notification Listener:** Intercepts incoming transaction notifications (`NotificationListenerService`) and extracts transaction details in the background.
- **Bulk SMS Inbox Scanner:** One-click scan of existing SMS messages (`Telephony.Sms`) to populate historical financial records.
- **Multi-Platform Support:**
  - **Mobile Wallets:** Safaricom M-PESA (Send Money, Paybill, Till/Buy Goods, Pochi la Biashara), Airtel Money.
  - **Commercial Banks:** Equity Bank, KCB, NCBA, Stanbic, Co-op Bank, and generic bank alerts.
  - **Investments & MMFs:** Sanlam, CIC, Britam, Genghis, Standard Investment Bank, etc.
  - **International Payments:** PayPal, Payoneer, Wise, Remitly, WorldRemit.
- **Interactive Manual Dialog:** Paste and test any custom transaction message for instant parsing preview and logging.

### 📊 Real-Time Financial Visualizations
- **Dynamic Donut Balance Chart:** High-performance Canvas-based donut chart displaying income vs. expenses with center balance indicators.
- **Multi-Period Filtering:** Filter expenditures across custom date ranges, weekly, monthly, quarterly, or yearly views.
- **Smart Categorization:** Auto-detects transaction category (Groceries, Utilities, Salary, Transfer, Entertainment, etc.) with customizable rules.

### 🎯 Budget Limits & Goal Management
- **Budget Alerts:** Define spending thresholds per category and receive notifications when nearing limits.
- **Savings Goals:** Set milestone targets and monitor your progress toward long-term savings.

### 🔐 Secure Multi-Tier Authentication
- **Username / Email + Password Login:** Clean, simplified login flow.
- **Firebase Email Verification:** Automated Google verification links for account security.
- **Multi-Tier Fallbacks:** Instant 6-digit notification OTP code and a guest "Skip" mode for friction-free onboarding.
- **Forgot Password Workflow:** Self-serve email link dispatch with secure password reset screens.

### 🎨 Brand Identity
- **Custom Launcher Icon:** Hexagonal dark emerald branding with adaptive icon support on Android 8.0+.
- **Material 3 Theming:** Full dark/light system adaptation with custom color palettes (`EmeraldGreen`, `AlertRed`, `IncomeBlue`).

---

## 🛠️ Architecture & Tech Stack

PesaTrack follows the **Modern Android Architecture** guidelines recommended by Google:

- **UI Layer:** 100% Declarative UI with **Jetpack Compose** & **Material 3**.
- **Architecture Pattern:** **MVVM (Model-View-ViewModel)** with Repository pattern for clean separation of concerns.
- **Local Database:** **Room Database** with Kotlin Symbol Processing (**KSP**) for local-first, privacy-respecting storage.
- **Preferences:** **Jetpack DataStore** (Preferences) for type-safe key-value configurations.
- **Asynchrony:** Kotlin **Coroutines** & **StateFlow/SharedFlow** for reactive UI pipelines.
- **Background Tasks:** Android **WorkManager** for scheduled background checks and budget threshold notifications.
- **Cloud Authentication:** **Firebase Authentication** for account verification and password recovery.

---

## 📁 Project Structure

```text
com.example.pesatrack/
├── data/
│   ├── local/
│   │   ├── dao/             # Room Data Access Objects
│   │   ├── entity/          # Database entities (Transaction, Category, Budget, Goal)
│   │   └── PesaTrackDatabase.kt
│   ├── preferences/         # UserPreferences (DataStore)
│   └── repository/          # Repository implementations
├── services/
│   └── TransactionNotificationListenerService.kt # System notification observer
├── ui/
│   ├── components/          # Reusable Compose widgets (Charts, Logo, Buttons)
│   ├── dialogs/             # Message parser and review dialogs
│   ├── navigation/          # Compose Navigation routes & graph
│   ├── screens/             # Screens (Dashboard, Reports, Goals, Login, Register, etc.)
│   └── theme/               # Material 3 colors, shapes, typography
├── util/
│   ├── TransactionParser.kt # Regex engines for M-PESA, Banks, PayPal, Payoneer
│   ├── SmsInboxScanner.kt   # System SMS content resolver reader
│   ├── FirebaseAuthHelper.kt# Google Firebase Auth wrapper
│   └── EmailService.kt      # Branded HTML email templates
└── viewmodel/               # MainViewModel and shared UI state logic
```

---

## 🚀 Getting Started

### Prerequisites
- Android Studio Ladybug / Meerkat (or newer)
- Android SDK 35 (Compile SDK: 35, Min SDK: 26)
- JDK 17 / JDK 21

### Installation & Setup

1. **Clone the repository:**
   ```bash
   git clone https://github.com/your-username/PesaTrack.git
   cd PesaTrack
   ```

2. **Add Firebase Configuration:**
   - Create a project on the [Firebase Console](https://console.firebase.google.com).
   - Enable **Authentication** (Email/Password).
   - Register an Android app with package name `com.example.pesatrack`.
   - Download `google-services.json` and place it in the `app/` folder:
     ```text
     app/google-services.json
     ```

3. **Build the Application:**
   ```bash
   ./gradlew assembleDebug
   ```
   The APK will be generated at:
   ```text
   app/build/outputs/apk/debug/app-debug.apk
   ```

4. **Run on Device / Emulator:**
   - Connect your Android device (USB Debugging enabled).
   - Press **Run** (`Shift + F10`) in Android Studio.

---

## 🔒 Permissions & Privacy

PesaTrack is designed with privacy as the core foundation:
- **`READ_SMS`** & **`BIND_NOTIFICATION_LISTENER_SERVICE`**: Used strictly on-device to capture financial notifications and receipts.
- **No Private Data Uploads**: Financial transactions, balances, and SMS text remain strictly inside the local SQLite/Room database on the user's device.
- **No Bank Credentials**: PesaTrack never asks for PINs, banking passwords, or account numbers.

---

## 📄 License

This project is licensed under the MIT License - see the [LICENSE](LICENSE) file for details.
