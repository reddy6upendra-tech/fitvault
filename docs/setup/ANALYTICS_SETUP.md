# FitVault Analytics, Uninstalls & User Feedback Setup ($0 / Free)

FitVault uses a hybrid zero-cost telemetry setup that stays privacy-first (**no photos, names, or wardrobe items ever leave the user's phone**) while giving you a complete dashboard:

| Metric | Where You See It | Cost |
| :--- | :--- | :--- |
| Website APK Downloads | Google Sheet (`Summary` tab + live on site) | $0 |
| Unique Users & Daily Active Users (DAU) | Google Sheet (`UniqueInstalls` & `DailyActive`) + Firebase | $0 |
| **App Uninstalls (`app_remove`) & Retention** | Firebase Console (`Events` -> `app_remove`) | $0 (Spark Plan) |
| Real User Ratings & Feedback (App + Web) | Google Sheet (`Feedback` tab) | $0 |
| **Instant Phone Push Alerts** | Telegram Bot (`app_install`, `feedback`, downloads) | $0 |
| **PIN-Protected Admin Dashboard** | `docs/admin.html` + `ADMIN_PIN` Script Property | $0 |

---

## Part 1: 2-Minute Google Sheet, Telegram & Admin PIN Setup

1. Open [sheets.new](https://sheets.new) and rename the sheet to **`Attire Metrics`**.
2. Go to **Extensions → Apps Script**.
3. Replace the default code with [`google-apps-script.js`](./google-apps-script.js) and press **Ctrl + S** to save.
4. Go to **Project Settings (gear icon) → Script Properties → Add script property** and add:
   - `TELEGRAM_BOT_TOKEN`: Token from `@BotFather` (`/newbot`) on Telegram
   - `TELEGRAM_CHAT_ID`: Your numeric Telegram ID from `@userinfobot`
   - `ADMIN_PIN`: Your private PIN (e.g. `482910`) used to unlock `docs/admin.html`
5. Click **Deploy → New deployment** (or **Manage deployments → Edit → New version**):
   - Click the gear icon next to *Select type* → choose **Web app**.
   - **Execute as:** `Me`
   - **Who has access:** `Anyone`
   - Click **Deploy**, authorize when prompted, and copy your Web App URL (`https://script.google.com/macros/s/.../exec`).
5. Connect the URL in two places:
   - **Website (`docs/app.js`):** Paste the URL into `TELEMETRY_ENDPOINT` at the top of [`docs/app.js`](../app.js).
   - **Android APK (`local.properties`):** Add this line to your project's `local.properties` and rebuild the Release APK:
     ```properties
     TELEMETRY_WEBHOOK_URL=https://script.google.com/macros/s/YOUR_DEPLOY_ID/exec
     ```

---

## Part 2: 2-Minute Firebase Setup (Official Uninstalls `app_remove` & DAU/MAU Charts)

Because FitVault is distributed outside Play Store, **Firebase Analytics (Free Spark Plan)** gives you Android's official **`app_remove` uninstall event**, **DAU/WAU/MAU graphs**, and retention cohorts automatically:

1. Go to [console.firebase.google.com](https://console.firebase.google.com) → **Create a project** (`FitVault`, keep Google Analytics **Enabled**, **$0 Spark Plan**).
2. Inside the project, click the **Android** icon (`Add app`):
   - **Android package name:** `com.fitvault.app` *(must match exactly)*
   - Click **Register app**, then **Download `google-services.json`**.
3. Copy that downloaded file directly into **`app/google-services.json`**.
4. Rebuild `assembleRelease` — Gradle automatically detects `app/google-services.json` and bundles Firebase Analytics. (Keep `app/google-services.json` locally or decide whether to keep it gitignored.)

*(Until `app/google-services.json` is placed or `TELEMETRY_WEBHOOK_URL` is configured, the app still builds cleanly and stores pending feedback safely on device.)*
