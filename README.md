<p align="center">
  <img src="fastlane/metadata/android/en-US/images/featureGraphic.png" alt="KothaLipi — Offline Assamese Speech-to-Text" width="820" />
</p>

<p align="center">
  <strong>Offline Assamese speech-to-text dictation, voice-note transcriber, and voice keyboard for Android.</strong>
</p>

<p align="center">
  <a href="https://github.com/SarmaSaurav/KothaLipi/releases/latest">
    <img src="https://img.shields.io/github/v/release/SarmaSaurav/KothaLipi?style=flat-square&color=1E5B45&label=Release" alt="Latest release" />
  </a>
  <a href="LICENSE">
    <img src="https://img.shields.io/badge/License-Apache%202.0-5E554A?style=flat-square" alt="Apache 2.0 License" />
  </a>
  <img src="https://img.shields.io/badge/Android-8.0%2B-5E554A?style=flat-square" alt="Android 8.0+" />
  <img src="https://img.shields.io/badge/Internet%20Permission-None-1E5B45?style=flat-square" alt="No INTERNET permission" />
</p>

---

**KothaLipi (কথালিপি)** turns spoken **Assamese (`as`)** into clean, punctuated text entirely on your phone — no cloud servers, no accounts, no trackers, and no `INTERNET` permission. Built with **Kotlin + Jetpack Compose (Material 3)** on top of Telegram's open-source [**TinyASR**](https://github.com/dkaraush/tinyasr) engine.

## Screenshots

<p align="center">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/2.png" alt="KothaLipi Dictate screen" width="250" />
  &nbsp;&nbsp;&nbsp;
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1.png" alt="Live Assamese transcript with dari punctuation" width="250" />
</p>

<p align="center">
  <sub>Captured on a realme RMX2161 (Android 12, arm64-v8a) — 100% offline inference.</sub>
</p>

## Download & Install

Grab the latest signed APK from [**GitHub Releases**](https://github.com/SarmaSaurav/KothaLipi/releases/latest):

| File | Best for |
| --- | --- |
| `app-arm64-v8a-release.apk` | Most modern Android phones *(smallest download, ~46 MiB)* |
| `app-x86_64-release.apk` | Emulators and x86_64 tablets / Chromebooks |
| `app-universal-release.apk` | Works on both `arm64-v8a` and `x86_64` devices |

Verify integrity against `SHA256SUMS.txt` attached to each release. F-Droid and IzzyOnDroid submission files live under [`fdroid/`](fdroid/SUBMISSION_GUIDE.md).

## Features

- **Live Assamese Dictation** — Streaming speech-to-text with real-time partial previews, pause refinement, `tinypar` paragraph breaks, live elapsed timer, and a signal-driven 5-bar waveform.
- **Voice-Note & Audio File Transcription** — Decode WhatsApp voice notes (`.opus`, `.ogg`), `.m4a`, `.mp3`, `.wav`, `.flac`, and `.aac` directly via Android `MediaCodec` using the in-app picker or the **Share** sheet (`ACTION_SEND` / `ACTION_VIEW`).
- **Assamese Voice Keyboard (IME)** — Dictate straight into WhatsApp, Notes, Gmail, or browsers with live composing text, `।` (dari), `,`, `?`, Backspace, Space, Enter, and a keyboard switcher — zero extra APK size.
- **Background Recording & One-Tap Entry** — Microphone foreground service keeps recording when the screen locks (with timer, live snippet, and notification **Stop** button), plus a **Quick Settings tile** and resizable **home-screen widget**.
- **Transcript History & Export** — Local SQLite history with search, editing, source badges (`Mic` / `Audio`), Delete with Undo, optional Auto-save, and **`.txt` / `.srt` subtitle** export.
- **Assamese Script Polish** — Automatic Bengali `র` (U+09B0) → Assamese `ৰ` (U+09F0), pause `.` / `। .` → **dari (`।`, U+0964)** preserving decimals (`৩.৫`) and ellipses (`...`), clean punctuation spacing, and numeral switching (`Keep` / `০–৯` / `0–9`).
- **Tiny Offline Spell & Grammar Check** — Pure-Kotlin checker powered by an 89 KiB compressed Assamese wordlist (`18,347` words), phonetic-confusable indexing (`স/শ/ষ`, `ণ/ন`, `ি/ী`, `ু/ূ`, `ব/ৱ`), suffix stripping, and duplicate-word detection.
- **Optional English + Auto-Detect (`tinylid`)** — Import an optional English TinyASR pack (`~32 MiB`) and `tinylid` (`~3.7 MiB`) offline from your device storage to switch between **Assamese**, **English**, and **Auto** detection — without adding any `INTERNET` permission.
- **Bilingual UI (EN | অ)** — Switch cleanly between English and অসমীয়া across the app, keyboard, tile, and widget.
- **Fast On-Device Performance** — Native Rust + C JNI bridge pins worker threads to high-capacity CPU cores, with **Accurate** (`beam=4`) and **Fast** (`beam=1`) modes and 16 KB ELF page alignment.

## Quick Guides

### Enable the Assamese Voice Keyboard
1. Open **KothaLipi → Settings** (gear icon).
2. Tap **Enable keyboard** and toggle **KothaLipi** on.
3. In any text field, switch keyboards (or tap **Switch keyboard** in Settings). Tap the **Globe** key anytime to return to your regular keyboard.

### Add Optional English + Auto-Detect (`tinylid`)
1. Open **KothaLipi → Settings → Language packs**.
2. Tap **Get file** to open the official Apache 2.0 download in your browser:
   - English pack: `en-ru-uk.tzf.gz` (~32 MiB) — any English TinyASR pack works
   - Language detector: `tinylid.bin.gz` (~3.7 MiB)
3. Tap **Import** and select each downloaded file. KothaLipi validates it locally and unlocks the **AS / EN / Auto** switcher.

## Permissions

KothaLipi intentionally omits the `INTERNET` permission. See [PRIVACY.md](PRIVACY.md) for the full policy.

| Permission | Purpose |
| --- | --- |
| `RECORD_AUDIO` | Capture microphone audio only while you explicitly dictate |
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_MICROPHONE` | Keep recording alive during screen locks or app switching |
| `POST_NOTIFICATIONS` | Show the ongoing recording notification with a **Stop** button *(optional on Android 13+)* |

## Building from Source

### Prerequisites
- JDK 21, Android SDK (`platforms;android-35`, `build-tools;35.0.0`), Android NDK `28.2.13676358`
- Rust with `aarch64-linux-android` and `x86_64-linux-android` targets

### 1. Fetch pinned model files (SHA-256 verified)
```bash
# Linux / macOS
bash scripts/fetch_models.sh

# Windows PowerShell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts\fetch_models.ps1
```

| File | Size | SHA-256 |
| --- | --- | --- |
| `gu-bn-pa-si-or-as.tzf.gz` | 36.5 MiB | `5199fb8981ed019731d7baa1b078043607814b9c10ee76f0ef741a4583d9c83d` |
| `silero_vad.onnx.gz` | 1.9 MiB | `4f4fd094f7d05a852d037c5c190c91fd2c0b87047f4f788da63ad7322e7fbc13` |
| `tinypar.tpar.gz` | 0.7 MiB | `cc84c450dd4e4fd84932e09f1e4154cced22ce2026a2e949d26ceeca072a4d50` |

### 2. Fetch `dkaraush/tinyasr` at the pinned commit
```bash
bash scripts/fetch_tinyasr.sh   # pins c2e03f26442ab2e4b9e14c3919a85eede2f86d84
```

### 3. Build native JNI libraries (16 KB page aligned)
```bash
# Linux / macOS
ANDROID_NDK_HOME=/path/to/ndk/28.2.13676358 bash native/build_android.sh

# Windows PowerShell
powershell -NoProfile -ExecutionPolicy Bypass -File native\build_android.ps1
```

### 4. Build the APK
```bash
# Debug
./gradlew assembleDebug

# Release (unsigned unless keystore.properties or env vars are set)
./gradlew assembleRelease
```

Copy [`keystore.properties.example`](keystore.properties.example) to `keystore.properties` (gitignored) to sign release builds locally. Pushing a `v*` tag triggers [`.github/workflows/release.yml`](.github/workflows/release.yml) to build from source, sign, compute `SHA256SUMS.txt`, and publish a GitHub Release.

## Project Structure

```text
├── app/src/main/java/com/axomiya/tinyasr/
│   ├── KothaLipiApp.kt                # Shared engine, packs, store & auto-save
│   ├── MainActivity.kt                # Edge-to-edge host, pickers & share intents
│   ├── asr/                           # TinyASR/tinylid JNI, decoder, polish & spell check
│   ├── data/TranscriptStore.kt        # Local SQLite history & search
│   ├── i18n/AppStrings.kt             # English & Assamese UI strings
│   ├── ime/KothaLipiImeService.kt     # Assamese voice keyboard (IME)
│   ├── service/                       # Foreground recording service & QS tile
│   ├── widget/DictationWidgetProvider.kt
│   └── ui/                            # Material 3 Dictate, History & theme
├── assets/brand/                      # Master SVGs (Four-Bar Sound Dari + ক)
├── native/                            # C JNI bridge & Cargo/NDK build scripts
├── scripts/                           # SHA-256 verified model & engine fetchers
├── fastlane/metadata/android/         # F-Droid / IzzyOnDroid store metadata & art
└── fdroid/                            # F-Droid recipe & submission guide
```

## Roadmap

- **v2.0** — Accessibility & companion tools: on-device TTS read-back, TalkBack/font-scale polish, and optional offline Assamese ↔ English translation.

## Credits & License

- **Speech Engine & Models:** [TelegramMessenger/TinyASR](https://huggingface.co/TelegramMessenger/TinyASR) & [dkaraush/tinyasr](https://github.com/dkaraush/tinyasr) (Apache 2.0), plus Silero VAD (MIT).
- **Offline Assamese Dictionary:** [`chaipau/Assamese-Spellchecker`](https://github.com/chaipau/Assamese-Spellchecker) (`app/src/main/assets/dict/as_IN.dic`, 18,347 words, MPL/LGPL/GPL; contributors Amitakhya Phukan & Navanath Saharia).
- **Icon Glyph (`ক`):** Extracted from [Noto Sans Bengali](https://github.com/notofonts/bengali) (SIL Open Font License 1.1).
- **Application Source:** [Apache License 2.0](LICENSE) · Copyright © 2026–2027 Saurav Sarma.
