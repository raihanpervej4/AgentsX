# APK Build Guide — RAIHAN AI AGENT

## Option 1: Android Studio (Recommended)
1. Open `raihan-ai-agent/android-app` in **Android Studio Hedgehog / Ladybug or newer**.
2. Wait for Gradle Sync (JDK 17, Android SDK 34).
3. *(Optional)* Copy your real `google-services.json` into `android-app/app/`.
4. Click **Build → Build Bundle(s) / APK(s) → Build APK(s)**.
5. Output APK: `android-app/app/build/outputs/apk/debug/app-debug.apk`.

## Option 2: Command Line (Gradle)
```bash
cd raihan-ai-agent/android-app
gradle assembleDebug --no-daemon
```

## Option 3: Cloud Linux Build Server (Docker)
```bash
cd raihan-ai-agent/cloud-build
docker compose up --build -d
```
Then enter your server URL in the app under **Settings → Cloud Build & Secure Backend**.

## সংক্ষিপ্ত বাংলা নির্দেশনা
1. `raihan-ai-agent/android-app` ফোল্ডারটি Android Studio-তে খুলুন।
2. Gradle Sync শেষ হলে **Build → Build APK(s)** ক্লিক করুন।
3. অ্যাপ ইনস্টল করে **Settings → Gemini API Settings**-এ আপনার নিজস্ব Gemini API Key বসান এবং **Test API** চাপুন।
4. Cloud APK Build, Isolated Terminal এবং GitHub OAuth চালাতে `backend/.env` কনফিগার করে Node.js ব্যাকএন্ড চালু করুন।
