# DailyTap — Fast Daily Money Tracker (Android APK)

A tiny, **100% offline**, zero-ad Android expense tracker with a **home screen widget** so you can log everyday payments in one tap.

## What's Included
- **Home screen widget:** Shows **Today's Total** + **Month Total**, with 4 instant quick-add buttons (`+₹10`, `+₹20`, `+₹50`, `+₹100`) and a `+` custom amount popup.
- **Automatic midnight reset:** Every payment is stored offline with its exact local date (`yyyy-MM-dd`). At midnight, **Today** resets to `₹0` automatically while yesterday's records stay safely saved in **History** — even if your phone was off overnight.
- **Monthly totals & breakdown:** Switch months, see **Total Spent**, **Daily Average**, **Days Logged**, and **Highest Day**, tap any day to inspect/edit/delete individual entries, and **Export CSV** or **Share Summary**.
- **Customizable settings:** Change currency symbol, set an optional daily budget (turns the widget total amber/red as you approach or pass it), and customize the 4 quick-add buttons.
- **No internet permission, no login, no ads.**

---

## 1. Test Instantly on Your PC (Right Now)
Open `preview/index.html` in Chrome/Edge.
- Tap `+₹10`, `+₹20`, `+₹50`, `+₹100`, or `+` on the live widget mockup.
- Click **Simulate Midnight (Next Day)** to verify the reset-and-store flow.

---

## 2. Build the Real `.apk` for **\$0** (No Android Studio Needed!)
This project includes a ready-to-use GitHub Actions workflow at `.github/workflows/build-apk.yml`.

1. Create a free repository on GitHub (e.g. `DailyTap`).
2. Push this folder from PowerShell:
   ```powershell
   git init
   git add .
   git commit -m "Initial DailyTap app"
   git branch -M main
   git remote add origin https://github.com/<your-username>/DailyTap.git
   git push -u origin main
   ```
3. Open your GitHub repo → **Actions** tab → wait ~2–3 minutes for **Build DailyTap APK** to turn green.
4. Click the workflow run → scroll to **Artifacts** → download **`DailyTap-APK`** (unzip it to get `DailyTap-v1.0.apk`).

*(Optional local build: if you install **Android Studio**, open this folder and run **Build → Build Bundle(s)/APK(s) → Build APK(s)**, or plug in your Android phone via USB and click Run.)*

---

## 3. Install & Share With Friends
- Send the `.apk` file over **Telegram**, **Quick Share**, **Google Drive**, **GitHub Releases**, or **WhatsApp (as a Document / zip)**.
- On the Android phone: tap the `.apk` → enable **Install unknown apps** once → if Play Protect asks, tap **More details → Install anyway**.
- Install the widget: long-press your home screen → **Widgets** → **DailyTap** (or tap **Add Widget** inside the app).

---

## Project Layout
```
DailyTap/
├── .github/workflows/build-apk.yml   # Free cloud APK builder
├── preview/index.html                # Instant interactive PC browser preview
└── app/src/main/
    ├── AndroidManifest.xml
    ├── java/com/dailytap/app/
    │   ├── data/                     # Models, Prefs, Formatters, SQLite DB
    │   ├── receiver/                 # Midnight reset & boot/date scheduler
    │   ├── ui/                       # MainActivity, QuickAddActivity, Adapters
    │   └── widget/                   # DailyTapWidgetProvider (home screen widget)
    └── res/                          # Layouts, drawables, themes, PNG icons
```
