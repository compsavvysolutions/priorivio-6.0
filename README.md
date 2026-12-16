# ComPrioZ — Speak. Prioritize. Achieve.

AI-assisted personal and business task manager for Android, by **Compsavvy Solutions**.
Native Kotlin · Jetpack Compose · Material 3 · Room · DataStore · AlarmManager · BiometricPrompt.
Package: `com.compsavvy.comprioz` · Version 1.0.0 · Android 8.0+ (API 26)

## Get the APK (no Android Studio needed)
1. Create a new GitHub repository and push this folder to the `main` branch.
2. Open the **Actions** tab → *Build ComPrioZ APK* → wait for the green tick.
3. Download the **ComPrioZ-debug-apk** artifact, unzip, and install the APK on your phone
   (allow "install unknown apps" for your browser/file manager once).

Signed release APK (optional): add repository secrets `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`,
`KEY_ALIAS`, `KEY_PASSWORD`. Create a keystore once with
`keytool -genkeypair -v -keystore release.keystore -alias comprioz -keyalg RSA -keysize 2048 -validity 10000`
and `base64 -w0 release.keystore`. **Keep the same keystore for every future update** so users keep their data.
Never commit the keystore.

## Build locally
Open the folder in Android Studio (Koala or newer, JDK 17) and press Run, or `./gradlew assembleDebug`.

## What is included
- Splash with Compsavvy logo, registration form with validation, onboarding
- App lock: **PIN, pattern, fingerprint and face** (face/fingerprint use Android BiometricPrompt, so they work only where the phone enrols biometrics for apps), 5-attempt cooldown, re-lock after 1 minute in background
- Voice task creation (system speech recogniser, 18 selectable languages), offline rule-based parser for English, Hindi and Marathi (dates, times, priority, category), multi-task voice input
- Brain dump, share-sheet import (WhatsApp, email, notes → *Share → ComPrioZ*), CSV export
- P1–P5 priorities, Eisenhower matrix, smart scoring, Top 3, Next Best Task with energy level, Plan My Day, Tomorrow Ready, Deadline Radar, overdue and overload warnings
- Reminders by priority (P1: 24h/1h/15m/at deadline …) with Complete and Snooze actions, restored after reboot and app update
- XP, 8 levels, streaks, badges (XP awarded once per task), weekly report share, recycle bin with restore
- Light/dark theme, adaptive icon, offline-first Room database, no ads, no tracking

## Not in 1.0.0 (roadmap)
Home-screen widgets, OCR/screenshot import, Excel/PDF export, calendar sync, cloud sync, encrypted backups,
Pomodoro/focus mode, spoken briefings, recurring tasks ("every Monday"), habit tracker, custom rewards.

## Privacy
All data stays on the device (`allowBackup=false`). PINs/patterns are stored only as salted SHA-256 hashes.
Voice is handled by the phone's speech service (Google's, on most phones), not by ComPrioZ.
