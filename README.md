# Second Brain for Android

A private, phone-first notebook. Capture a thought fast, file it later, keep tasks inside notes, and search everything. Notes stay on the phone. No account, no cloud sync, no analytics, no Firebase.

This is **P1, version 0.1.0**. It is a separate app from Willow and Story Forge, with its own repo, app ID, database and signing key.

- Repo: <https://github.com/dirtymangotini-byte/second-brain-android>
- Current release (`v0.1.0`): <https://github.com/dirtymangotini-byte/second-brain-android/releases/tag/v0.1.0>
- Catch-up page for older installs (`android-latest`): <https://github.com/dirtymangotini-byte/second-brain-android/releases/tag/android-latest>
- APK name: `second-brain-0.1.0-debug.apk` (versionName `0.1.0`, versionCode `1`)

## What you can do in this build

- **Quick capture:** write a thought in the Inbox and tap **Save to Inbox**. A title is taken from the first line. **Open editor** starts a longer note.
- **Inbox:** every new note starts here, including daily notes. **File** takes a note out of the Inbox. Opening a note lets you change tags, pin it, archive it or put it back in the Inbox.
- **Notes:** the Notes tab shows active notes, pinned first. The **Archive** chip shows archived notes, each with **Restore**.
- **Tags:** add or remove tags in the editor. Tags are searchable.
- **Tasks:** write plain checklist lines inside a note:

  ```text
  - [ ] Call Sam about boxes @due(2026-12-31)
  - [x] Book the van
  ```

  Open tasks appear in the **Tasks** tab under Overdue, Today, Upcoming or No due date. Tap the checkbox to complete a task. Tap the task text to open its note. Due dates are dates only; P1 has no reminders.
- **Daily note:** tap **Daily note** in the Inbox. It opens today's note, or creates it in the Inbox the first time. There is one daily note per local date.
- **Search:** full-text search across titles, note text and tags. Results show the matching snippet in context. Archived notes are hidden unless **Include archived notes** is ticked.
- **Exports:** Settings → Your data can write a Markdown zip, a plain-text zip or a JSON backup through Android's file picker. Markdown and text exports have one file per note. The JSON backup keeps IDs, tags, Inbox/pin/archive state, timestamps and daily-note dates.
- **Restore:** pick a JSON backup in Settings. A preview shows the note, tag, Inbox, archive and open-task counts before anything changes. Confirming replaces all notes on the phone; a safety copy of the current notes is written first to the app's private `files/safety-backups/` folder.
- **In-app updates:** Settings → App updates shows the installed version and build, checks GitHub Releases, shows the new version, build number and release notes, downloads the APK, checks it, and hands it to Android's installer. A quiet check also runs once a day at app start. If a newer version exists, a slim bar appears above the current screen.

Not in P1: wiki links and backlinks, share-into-app, widget or quick tile, voice memos, AI, meaning search, weekly review. Those are planned for P2–P4.

## Install on the phone

The target test phone is a Samsung SM-S918B on Android 17. The app supports Android 8.0 (API 26) and newer.

1. On the phone, open <https://github.com/dirtymangotini-byte/second-brain-android/releases/tag/v0.1.0>.
2. Download `second-brain-0.1.0-debug.apk`.
3. Open the downloaded file. If Android asks, allow installs from your browser or Files app, then confirm the install.
4. Open **Second Brain**. If Android asks for permission to install updates from Second Brain later, read the prompt and allow it only if you want the in-app updater to work.

With USB debugging, `adb install -r second-brain-0.1.0-debug.apk` does the same thing.

## In-app updates

The updater follows Willow's behaviour:

- Every version has its own GitHub release tagged `v<version>`, with one asset named `second-brain-<version>-debug.apk`. An existing tag is never changed or overwritten. To publish a fix, bump `versionName` and `versionCode`.
- Each release body starts with `Version <version> · build <number>`. The app reads the newest versioned release, compares the version name and then the build number with the installed app, and offers a newer version with its notes.
- The `android-latest` release always points at the newest APK for older installed builds. The in-app check ignores `android-latest` when a versioned release is available.
- **Update** downloads the APK into the app cache. Before opening Android's installer, the app checks the file's package name, version code and signing certificate against the installed app. It refuses files from another app, older builds, or a different signing key.
- Nothing installs silently. The user taps **Update**, then **Install update**, then confirms in Android's own installer.
- The start check runs at most once a day and stays quiet on network errors. A manual check shows errors in plain words.

### Permissions

- `INTERNET` — **only** for the update check against `api.github.com` and downloading the update APK from the release. No note, task, tag, search or export data is sent over the internet. P1 has no AI and no analytics.
- `REQUEST_INSTALL_PACKAGES` — lets Second Brain hand its own downloaded update APK to Android's package installer. Android still asks the user to allow installs from Second Brain and shows its own install screen.
- No storage permission is needed. Exports and restores use Android's system file picker.
- No microphone, location, contacts, notification or health permissions.

### Signing

Debug builds are signed with a fixed debug keystore committed at `app/second-brain-debug.keystore` (alias `androiddebugkey`, store and key password `android`). It is a public debug key for sideloaded builds, not a Play Store or production secret. Using the same key for every build lets each new APK install over the previous one and lets the updater's signature check pass. Use the same pattern as Willow.

The build's run number from GitHub Actions is embedded as `BUILD_NUMBER`; a local build has `BUILD_NUMBER` 0. The release notes carry the same version and build values so the app can tell which build is newer.

## Data and privacy

- Notes, tags and tasks live in a Room database in the app's private storage.
- Android Auto Backup and device-to-device transfer are turned off for all app data (`allowBackup=false` plus explicit extraction rules). Only exports the user makes leave the phone.
- The local database is not encrypted at rest. It relies on the phone's own storage protection and screen lock. Use a locked phone.
- Settings → Privacy and permissions states the same narrow internet use in plain words.
- There is no delete-note button in P1. Use Archive to hide a note from normal lists.

## Build and test

Requirements: JDK 17 and Android SDK with `compileSdk 36` and build-tools. The SDK installs build-tools 35 automatically if needed.

Use Gradle 8.11.1 with JDK 17. The repository has no Gradle wrapper; CI installs Gradle with `gradle/actions/setup-gradle`.

```bash
gradle testDebugUnitTest             # JVM unit tests, including Room + FTS with Robolectric
gradle lintDebug                     # Android lint
gradle assembleDebug                 # app/build/outputs/apk/debug/app-debug.apk
gradle connectedDebugAndroidTest     # emulator UI journey, needs a running API 36 emulator
```

The GitHub Actions workflow (`.github/workflows/android.yml`) runs on every pull request and push to `main`:

1. **build:** unit tests, Android lint and debug APK build.
2. **emulator:** boots an API 36 emulator, installs the built APK, and runs `AppFlowTest` (`.github/scripts/emulator-test.sh`). The journey covers quick capture, editor tags and pin, a task with a due date, filing, Tasks, search, archive and restore, today's daily note, and the Settings export/restore and update entry points.
3. **publish:** only on a push to `main`, after both jobs pass. It creates `v<version>` if that tag does not exist, with one APK asset, then updates `android-latest` with the same APK. If the version tag already exists, publishing is skipped so the tag and its release are never overwritten.

## Project map

- `app/src/main/java/com/dirtymangotini/secondbrain/data/` — Room entities, DAOs, database, DataStore update prefs, repository.
- `app/src/main/java/com/dirtymangotini/secondbrain/domain/` — plain-Kotlin task parsing, search helpers, JSON backup and zip export code.
- `app/src/main/java/com/dirtymangotini/secondbrain/updates/` — GitHub release parsing and version comparison, APK download/check/installer hand-off (adapted from Willow).
- `app/src/main/java/com/dirtymangotini/secondbrain/ui/` — Compose screens for Inbox, Notes, editor, Tasks, Search and Settings.
- `app/src/test/` — JVM tests for parsers, backup, export, search, update logic and the Room database.
- `app/src/androidTest/` — emulator UI journey.
