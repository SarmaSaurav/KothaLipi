# Publishing KothaLipi on F-Droid (and IzzyOnDroid)

## 1. Before You Submit
1. Confirm the GitHub Release **`v1.4.1`** is green and published:
   https://github.com/SarmaSaurav/KothaLipi/releases/tag/v1.4.1
2. *(Optional but recommended)* Add 2–4 clean phone screenshots to:
   `fastlane/metadata/android/en-US/images/phoneScreenshots/`
   (`1.png`, `2.png`, `3.png` — e.g., Dictate screen, History tab, Settings sheet, Voice Keyboard).
3. Decide whether to keep `com.axomiya.tinyasr` or rename the package ID (e.g., `io.github.sarmasaurav.kothalipi`). **Package IDs cannot be changed after F-Droid publishes your app.**

## 2. Fast Track: IzzyOnDroid (Usually Approved in Days)
IzzyOnDroid distributes your **signed GitHub Release APK** directly with zero rebuild delay:
1. Open an inclusion request at https://gitlab.com/IzzyOnDroid/repo/-/issues/new
2. Link:
   - Repo: `https://github.com/SarmaSaurav/KothaLipi`
   - Release APKs: `https://github.com/SarmaSaurav/KothaLipi/releases`
   - Note that the app has **zero `INTERNET` permission**, Apache 2.0 code & TinyASR model (`gu-bn-pa-si-or-as.tzf.gz`), MIT Silero VAD, and Fastlane metadata in `fastlane/metadata/android/`.

## 3. Official F-Droid Submission (Built From Source)
1. Fork **`https://gitlab.com/fdroid/fdroiddata`** on GitLab.
2. Create a new branch, e.g. `add-kothalipi`.
3. Copy [`fdroid/com.axomiya.tinyasr.yml`](com.axomiya.tinyasr.yml) to:
   `metadata/com.axomiya.tinyasr.yml`
4. Commit and open a Merge Request targeting `fdroid/fdroiddata:master`.
5. Wait for the F-Droid CI pipeline and reviewer feedback.

### Things Reviewers Commonly Ask About
- **Bundled ML model weights (~39 MiB):** Point them to [`TelegramMessenger/TinyASR`](https://huggingface.co/TelegramMessenger/TinyASR) — Apache 2.0 licensed, SHA-256 verified in [`scripts/fetch_models.sh`](../scripts/fetch_models.sh), along with float32 training checkpoints (`checkpoints/float32/gu-bn-pa-si-or-as/`).
- **Upstream `tinyasr` source:** Pinned to exact commit `c2e03f26442ab2e4b9e14c3919a85eede2f86d84` in [`scripts/fetch_tinyasr.sh`](../scripts/fetch_tinyasr.sh) (Apache 2.0, zero Cargo dependencies). If requested, we can convert it to a GitLab/F-Droid `srclibs:` entry or git submodule.
- **No prebuilt binaries / no `INTERNET` permission / `dependenciesInfo` disabled:** All already enforced in the repo and `app/build.gradle.kts`.
