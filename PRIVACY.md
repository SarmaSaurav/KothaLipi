# Privacy Policy — KothaLipi (কথালিপি)

**Effective date:** December 31, 2026

KothaLipi is an open-source, offline Assamese speech-to-text Android application.

## Data Collection & Network Access
- KothaLipi **does not request the `INTERNET` permission** and cannot send data over the network.
- We do **not** collect, transmit, sell, or share any personal information, voice recordings, transcripts, analytics, telemetry, crash reports, or advertising identifiers.

## Microphone & Audio Files
- The microphone (`RECORD_AUDIO`) is accessed **only** when you explicitly start dictation (from the app, the Quick Settings tile, the home-screen widget, or the KothaLipi voice keyboard).
- When you import or share an audio file, KothaLipi decodes and transcribes it strictly on your device.
- Audio is processed in memory and is **not** saved or uploaded anywhere.

## Local Storage
- Saved transcripts, preferences (UI language, decoding mode, Assamese script polish options), and the unpacked TinyASR model files are stored locally inside the app's private storage on your device.
- You can delete individual transcripts inside the **History** tab at any time, or remove all local data by clearing app storage or uninstalling KothaLipi.

## Permissions Used
- `RECORD_AUDIO` — Live Assamese dictation.
- `FOREGROUND_SERVICE` & `FOREGROUND_SERVICE_MICROPHONE` — Continuing dictation when the screen is locked or another app is open, with a visible notification and Stop button.
- `POST_NOTIFICATIONS` — Showing the ongoing dictation notification on Android 13+ (optional).

## Open Source
KothaLipi is licensed under the Apache License 2.0. Source code: https://github.com/SarmaSaurav/KothaLipi
