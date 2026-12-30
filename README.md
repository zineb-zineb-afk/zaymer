# Alzheimer Reminder — Native Android App (Kotlin)

100% offline Android app (API 26+) built from `Cahier_des_charges_Alzheimer_AR.pdf`.

- **Default Caregiver PIN:** `1234` (changeable in Caregiver Mode)
- **Languages:** Arabic (RTL, default) & French (LTR)
- **Features:** F1–F10 (exact lockscreen alarms, voice + photo + TTS fallback, Done/Later, 3×5 min repeat, temporal orientation home, PIN caregiver CRUD, journal, auto-SMS on missed, SOS GPS+Call, Kiosk toggle, CSV export).

## How to Generate the `.apk` File (2 Free Options)

### Option A — Free GitHub Actions (No Android Studio Needed)
1. Create a new free repository on **GitHub**.
2. Upload/extract all files from this folder to the repository root (make sure `.github/workflows/build-apk.yml` is included).
3. Go to the **Actions** tab → open the running **Build Android APK** workflow.
4. When green (~3 min), download **`AlzheimerReminder-debug-apk`** and unzip it to get **`app-debug.apk`**.

### Option B — Android Studio (Local)
1. Open this folder in **Android Studio**.
2. Wait for Gradle Sync.
3. Click **Build → Build Bundle(s) / APK(s) → Build APK(s)**.
4. Find the file at `app/build/outputs/apk/debug/app-debug.apk`.
