# RAIHAN AI AGENT — Ultimate Edition

A real, production-oriented **autonomous AI coding platform** built from scratch with **Kotlin**, **Jetpack Compose**, **Material 3**, **MVVM**, **Google Gemini API**, **Room**, **Node.js/TypeScript backend**, **Docker cloud Android builder**, **Firebase rules**, and **GitHub OAuth**.

> Existing `Jarvis-2-Source-v2.4/` was left completely untouched.

## What's Included

- **`android-app/`** — Complete native Android Studio project (`com.raihan.aiagent`):
  - **Liquid Glass + RGB Glow UI** (Dark & Light themes, animated JARVIS thinking orb, syntax highlighter)
  - **Gemini AI Brain**: streaming chat (English / বাংলা / हिन्दी), multi-model selector, API key add/update/delete in AES-256 Keystore encrypted storage, connection test, real error reporting
  - **Autonomous AI Agent Mode**: real Gemini function-calling loop (`list_files`, `inspect_project`, `read_file`, `write_file`, `edit_file`, `create_directory`, `delete_file`, `search_code`, `run_terminal`) with explicit approval prompt for destructive actions
  - **Project Templates & Workspace**: Android (Kotlin + Compose + Gradle), Website (HTML/CSS/JS), React + Tailwind + TS, 2D HTML5 Canvas Game, Unity C# scaffold, Blank
  - **Integrated Code Editor**: file explorer, multi-tabs, syntax highlight preview, editable code buffer, search & replace, create/delete/save files
  - **Live Web Preview**: WebView preview for HTML/CSS/JS & HTML5 games
  - **AI Terminal & Cloud Build Console**: wired directly to the real Node.js backend (honestly shows unconfigured status until you connect your server — never fakes success)
  - **ZIP Export & Share**: exports any workspace via Android `FileProvider`
  - **Voice Input & Optional TTS**: Android `SpeechRecognizer` (`en-US`, `bn-BD`, `hi-IN`) + silent-by-default `TextToSpeech`
  - **Chat History, Search & User-Controlled Memory**: Room SQLite persistence
  - **Firebase Auth REST & GitHub OAuth** integration
- **`backend/`** — Real Express + TypeScript backend (secure Gemini proxy, allowlisted sandboxed terminal runner, Android Gradle APK/AAB build pipeline with ZIP-slip protection, GitHub OAuth & repo push API)
- **`cloud-build/`** — `Dockerfile.android-builder`, `docker-compose.yml`, and `build-android.sh`
- **`firebase/`** — Strict per-user `firestore.rules`, `storage.rules`, `firestore.indexes.json`, `firebase.json`
- **`docs/`** — [ARCHITECTURE.md](docs/ARCHITECTURE.md) and [APK_BUILD_GUIDE.md](docs/APK_BUILD_GUIDE.md)

## Required External Credentials (Never Hardcoded)
- **Gemini API Key**: added inside the app (**Settings → Gemini API Settings**), or set `GEMINI_API_KEY` on the backend proxy.
- **Backend Server URL & Token**: set `BACKEND_API_TOKEN` in `backend/.env` and enter the URL in **Settings → Cloud Build & Secure Backend**.
- **Firebase Auth**: add your Firebase Web API Key in Settings (and optionally `google-services.json` in `android-app/app/`).
- **GitHub OAuth**: set `GITHUB_CLIENT_ID` and `GITHUB_CLIENT_SECRET` in `backend/.env` (callback URL: `raihanai://oauth/github`).

## Quick Start (Backend)
```bash
cd backend
cp .env.example .env
pnpm install
pnpm build
pnpm start
```

## Quick Start (Android)
See [docs/APK_BUILD_GUIDE.md](docs/APK_BUILD_GUIDE.md).
