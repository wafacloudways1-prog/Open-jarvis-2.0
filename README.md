# OPEN JARVIS 2.0 (`Open-JARVIS-Next`)

A modular, safety-first Android AI assistant built from scratch with **Kotlin**, **Jetpack Compose**, **Room**, **Android Keystore**, **WorkManager**, **OkHttp**, and **ML Kit On-Device OCR**.

- **Application ID**: `com.openjarvis.next`
- **Minimum Android**: Android 8.0 (API 26)
- **Compile / Target SDK**: API 35 (Android 15/16 compatible permissions & FGS declarations)
- **Initial Test Device**: vivo V2338
- **Target Repo**: `https://github.com/wafacloudways1-prog/Open-jarvis-2.0.git`

## Architecture (`app/src/main/java/com/openjarvis/next/`)

| Package | Responsibility |
| --- | --- |
| `orb/` | Draggable floating electric-blue holographic orb foreground service, Canvas animations, tap quick panel, hold-to-talk, emergency stop |
| `voice/` | Multilingual SpeechRecognizer (English/Hindi/Hinglish), male-preferred TTS, speed/volume controls, interrupt, foreground wake-phrase mode, convenience voice-match |
| `llm/` | Groq API & OpenAI-compatible client (strict JSON `ActionPlan` output) + fast offline NLU |
| `agent/` | Structured action schema, hybrid command router, clarification flow, emergency stop, real timestamped logs |
| `actions/` | Validated Android action execution (allowlist enforcement, confirmations, flashlight, volume, brightness, settings panels, contacts, WhatsApp deep-links, SMS composer, alarms, timers, calendar, clipboard, media, web research) |
| `accessibility/` | Allowlist-guarded Accessibility Service (scroll, tap, global navigation, exposed text, user-approved screenshots) |
| `notifications/` | Notification Listener Service (read permitted notifications aloud & confirmed RemoteInput replies) |
| `vision/` | On-device ML Kit OCR + Groq/offline summarization |
| `automation/` | WorkManager scheduled routines & boot reschedule receiver |
| `memory/` | Privacy-first minimal-context memory manager |
| `permissions/` | Runtime & special settings checker with vivo V2338 notes |
| `data/` | Room DB, DAOs, DataStore settings, Android Keystore AES-256-GCM vault |
| `ui/` | Dark navy/electric-blue/cyan Jetpack Compose theme, holographic orb widget, and all 14 screens |

## 14 Included Screens

1. Main Holographic Orb Dashboard
2. Floating Orb Control Settings
3. Voice Settings
4. AI Provider Settings
5. Approved Applications Manager (defaults: WhatsApp, YouTube, Chrome, Phone, Messages, Instagram, Settings, Camera — all start unapproved until you toggle them on)
6. Permission Manager
7. Action Preview & Confirmation Screen
8. Live Action Log (real Room-persisted timestamped events)
9. Memory Manager
10. Scheduled Routines
11. Custom Voice Commands
12. Advanced Device Controls (+ OCR image picker)
13. Privacy & Security Settings
14. About JARVIS

## Building APK From Your Android Phone (Free)

1. Push this repo to GitHub.
2. Open the **Actions** tab in GitHub on your phone browser.
3. Wait for **Build Android APK** to finish (or tap **Run workflow**).
4. Download the `Open-JARVIS-Next-debug-apk` artifact ZIP, extract `app-debug.apk`, and install it.

## vivo V2338 Setup Tips

1. **Overlay Permission**: Open JARVIS → *Permission Manager* → *Display Over Other Apps* → Enable. If FuntouchOS hides it, also check *App Info → Permissions → Display pop-up windows*.
2. **Battery**: In *Permission Manager* → *Unrestricted Battery* → Allow, so the floating orb and scheduled routines stay reliable.
3. **Accessibility (Android 13–16 sideloaded APKs)**: If Accessibility is greyed out, open *App Info → ⋮ (top right) → Allow restricted settings*, then enable *OPEN JARVIS Approved App Control*.
4. **Groq Free API Key**: Get a free key from console.groq.com and paste it inside *AI Provider Settings*. It is encrypted on-device in Android Keystore and **never** committed to GitHub.

## Honest Android Platform Limitations

- **Wi-Fi / Bluetooth toggles**: Ordinary apps cannot silently toggle Wi-Fi or Bluetooth on Android 10+; JARVIS opens official system panels instead.
- **WhatsApp**: There is no official personal-chat auto-send API. JARVIS prepares messages via official deep-links/share intents after explicit confirmation — you tap Send inside WhatsApp.
- **Background Listening**: Android prohibits silent unlimited background microphone recording. Wake-phrase listening only runs visibly while enabled.
- **Voice-Match**: Convenience acoustic profile only — never biometric security. Sensitive actions always require explicit confirmation.
