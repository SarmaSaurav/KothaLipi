# KothaLipi (কথালিপি)

An offline, on-device **Assamese (`as`)** speech-to-text Android app built with **Kotlin + Jetpack Compose (Material 3)** and powered by Telegram's open-source [**TinyASR**](https://github.com/dkaraush/tinyasr) engine ([`TelegramMessenger/TinyASR`](https://huggingface.co/TelegramMessenger/TinyASR) on Hugging Face, Apache 2.0).

## Features (v1.4)

- **100% Offline Assamese Dictation** — No `INTERNET` permission required. The bundled `gu-bn-pa-si-or-as.tzf`, `silero_vad.onnx`, and `tinypar.tpar` models (~39 MiB compressed) are unpacked once on first launch and streamed via `tinyasr_load_file`.
- **Real-Time Streaming + Second-Pass Accuracy** — Live partial words update as you speak and refine automatically on pauses, with `tinypar` paragraph formatting on stop.
- **Voice-Note & Audio File Transcription** — Uses `tinyasr_file_*` + Android `MediaCodec` to decode `.opus`/`.ogg` (WhatsApp voice notes), `.m4a`, `.mp3`, `.wav`, `.flac`, and `.aac` via the in-app picker or Android Share sheet (`ACTION_SEND` / `ACTION_VIEW`).
- **Transcript History & Search** — Local SQLite history store with live search, title/body editing, source badges (`Mic` / `Audio`), Delete with Undo, optional Auto-save, and `.txt` / `.srt` subtitle export.
- **Assamese Script Polish** — Optional toggles to normalize Bengali `র` (U+09B0) → Assamese `ৰ` (U+09F0), clean danda (`।`) and punctuation spacing, and switch numerals (`Keep` / `০–৯` / `0–9`).
- **Bilingual UI (EN | অ)** — Instant English / অসমীয়া interface toggle persisted across launches.
- **Background Recording** — Microphone foreground service (`DictationService`) keeps recording when the screen locks or you switch apps, with a live timer, preview snippet, and notification **Stop** action.
- **One-Tap Entry Points** — Quick Settings tile (`DictationTileService`) and resizable home-screen widget (`DictationWidgetProvider`) showing your latest transcript snippet.
- **Assamese Voice Keyboard (IME)** — Lightweight `InputMethodService` (`KothaLipiImeService`) to dictate Assamese directly into WhatsApp, Notes, Gmail, and other apps with live composing preview, danda (`।`), Backspace, `,`, `?`, Space, Enter, and keyboard switcher — zero extra APK size.
- **Big-Core Thread Pinning & 16 KB Page Alignment** — Native `libtinyasr_jni.so` pins the recognition worker thread to high-capacity CPU cores and links with `-Wl,-z,max-page-size=16384`.

## Building from Source

1. **Fetch the pinned Assamese TinyASR model pack** (SHA-256 verified):
   - Windows: `powershell -NoProfile -ExecutionPolicy Bypass -File scripts\fetch_models.ps1`
   - Linux/macOS: `./scripts/fetch_models.sh`

   | File | SHA-256 |
   | --- | --- |
   | `gu-bn-pa-si-or-as.tzf.gz` | `5199fb8981ed019731d7baa1b078043607814b9c10ee76f0ef741a4583d9c83d` |
   | `silero_vad.onnx.gz` | `4f4fd094f7d05a852d037c5c190c91fd2c0b87047f4f788da63ad7322e7fbc13` |
   | `tinypar.tpar.gz` | `cc84c450dd4e4fd84932e09f1e4154cced22ce2026a2e949d26ceeca072a4d50` |

2. **Clone `dkaraush/tinyasr` at the pinned commit** (`c2e03f26442ab2e4b9e14c3919a85eede2f86d84`):
   ```bash
   git clone --filter=blob:none --no-checkout https://github.com/dkaraush/tinyasr.git native/tinyasr
   git -C native/tinyasr sparse-checkout set --no-cone Cargo.toml LICENSE README.md include src
   git -C native/tinyasr checkout c2e03f26442ab2e4b9e14c3919a85eede2f86d84
   ```

3. **Build native JNI libraries** (requires Rust `aarch64-linux-android` + `x86_64-linux-android` targets and Android NDK `28.2.13676358`):
   ```powershell
   powershell -NoProfile -ExecutionPolicy Bypass -File native\build_android.ps1
   ```

4. **Build the APK** (JDK 21 + Gradle 8.11.1 / AGP 8.7.3):
   ```powershell
   .\gradlew.bat assembleDebug
   ```

## Project Structure

```
├── app/src/main/java/com/axomiya/tinyasr/
│   ├── MainActivity.kt                  # Edge-to-edge host, permissions, share/export intents
│   ├── asr/
│   │   ├── TinyAsrNative.kt             # JNI bindings (live + file APIs)
│   │   ├── ModelExtractor.kt            # First-launch model unpacking (aapt2-stripped .gz)
│   │   ├── TranscriptAssembler.kt       # JSON event -> Assamese text assembler
│   │   ├── AssameseTextPolisher.kt      # Orthography, danda & numeral polish
│   │   ├── SubtitleExporter.kt          # Word timestamps -> .srt / .vtt
│   │   ├── AudioFileDecoder.kt          # MediaCodec -> 16 kHz mono float32
│   │   └── AssameseSpeechEngine.kt      # Live mic & file transcription coordinator
│   ├── data/TranscriptStore.kt          # Local SQLite history & search
│   ├── i18n/AppStrings.kt               # English & Assamese UI strings
│   └── ui/
│       ├── DictationScreen.kt           # Dictate screen, tabs, settings sheet
│       ├── HistoryView.kt               # Searchable history & detail editor
│       └── theme/Theme.kt               # Material 3 Assam-inspired theme
├── native/
│   ├── jni/tinyasr_jni.c                # Zero-dependency C JNI bridge
│   └── build_android.ps1                # NDK + Cargo build script
└── scripts/
    ├── fetch_models.ps1                 # Download & SHA-256 verify models (Windows)
    └── fetch_models.sh                  # Download & SHA-256 verify models (Unix)
```

## Releases, Signing & F-Droid

- **Privacy Policy:** [PRIVACY.md](PRIVACY.md)
- **Per-ABI APKs:** `assembleRelease` outputs `arm64-v8a`, `x86_64`, and `universal` APKs with `dependenciesInfo` disabled for reproducible builds.
- **Signing:** Copy `keystore.properties.example` to `keystore.properties` (gitignored) or set `KEYSTORE_PATH`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`. When unset, APKs remain cleanly unsigned for F-Droid.
- **GitHub Releases:** Push a tag (`git tag v1.4.1 && git push origin v1.4.1`) to trigger [`.github/workflows/release.yml`](.github/workflows/release.yml) and attach signed APKs + `SHA256SUMS.txt`.
- **F-Droid Prep:** Store metadata lives in `fastlane/metadata/android/` and a source-build recipe template is at [`fdroid/com.axomiya.tinyasr.yml`](fdroid/com.axomiya.tinyasr.yml).

## Planned Roadmap

- **v2.0:** Accessibility & companion tools (on-device TTS read-back, optional offline translation)

## Credits & License

- Speech recognition engine & Assamese model pack: [TelegramMessenger/TinyASR](https://huggingface.co/TelegramMessenger/TinyASR) & [dkaraush/tinyasr](https://github.com/dkaraush/tinyasr) (Apache 2.0).
- Voice activity detection: Silero VAD (included in TinyASR model bundle).
- Offline Assamese spell-check dictionary: [`chaipau/Assamese-Spellchecker`](https://github.com/chaipau/Assamese-Spellchecker) (`app/src/main/assets/dict/as_IN.dic`, 18,347 words, MPL/LGPL/GPL; original wordlist contributors Amitakhya Phukan & Navanath Saharia).
- Optional English pack & spoken language ID (`tinylid`): offline user-importable from [`TelegramMessenger/TinyASR`](https://huggingface.co/TelegramMessenger/TinyASR) (`en-ru-uk.tzf.gz`, `tinylid.bin.gz`, Apache 2.0) — zero `INTERNET` permission required.
- App source code licensed under the [Apache License 2.0](LICENSE).
