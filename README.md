# Second Brain for Android

A private, phone-first notebook. Capture a thought fast, file it later, link notes together, keep tasks inside notes, and search everything. Notes stay on the phone. No account, no cloud sync, no analytics, no Firebase.

This is **P2, version 0.2.0**. It is a separate app from Willow and Story Forge, with its own repo, app ID, database and signing key.

- Repo: <https://github.com/dirtymangotini-byte/second-brain-android>
- Current release (`v0.2.0`): <https://github.com/dirtymangotini-byte/second-brain-android/releases/tag/v0.2.0>
- P1 release (`v0.1.0`): <https://github.com/dirtymangotini-byte/second-brain-android/releases/tag/v0.1.0>
- Catch-up page for older installs (`android-latest`): <https://github.com/dirtymangotini-byte/second-brain-android/releases/tag/android-latest>
- APK name: `second-brain-0.2.0-debug.apk` (versionName `0.2.0`, versionCode `2`)

## What is new in P2

- **Wiki links:** type `[[` in the Note field. Autocomplete suggests note titles as you type. Pick one to finish the link, for example `[[Alpha target note]]`.
- **Links in the note:** the editor lists every link in the note. A resolved link shows the target note's current title and an **Open note** button. An unresolved link shows **Create note**. Create note saves the open draft first, makes an empty Inbox note with that name, opens it, and fills in the stored link ID. Existing links keep the target note ID, so renaming the target does not break the link.
- **Backlinks:** each note shows a **Backlinks** panel with every note that links to it. Tap a backlink to open that note. The open draft is saved first.
- **Share into the Inbox:** share text or a link from another app (for example Chrome → Share → Second Brain). The shared text is saved straight into the Inbox with no network fetch and no preview. Nothing else from the sharing app is read.
- **Home screen widget:** add **Quick capture** from the launcher's widgets. One tap opens Second Brain on the Inbox with the quick capture box focused and the keyboard up.
- **Quick Settings tile:** edit the Quick Settings panel and add **Quick capture**. One tap opens the Inbox the same way.
- **Voice memo:** in the editor, tap **Voice memo**. Android's on-device English speech recogniser adds recognised text to the Note field. The text stays editable before you save. There is no cloud speech fallback. If on-device recognition is not available, the phone is older than Android 12, or the English offline language pack is missing, the app says so in plain words and you type instead. The app requests `RECORD_AUDIO` only when you tap Voice memo.
- **P1 features stay:** quick capture, tags, pin, Inbox, Archive, tasks inside notes, one daily note per day, full-text search, Markdown/text/JSON exports, JSON restore with preview, and the in-app updater.

Not in P2: AI, meaning search, weekly review, reminders, sharing images or files, cloud speech. Those stay out unless a later phase asks for them.

## P1 features

- **Quick capture:** write a thought in the Inbox and tap **Save to Inbox**. A title is taken from the first line. **Open editor** starts a longer note.
- **Inbox:** every new note starts here, including daily notes and shared notes. **File** takes a note out of the Inbox. Opening a note lets you change tags, pin it, archive it or put it back in the Inbox.
- **Notes:** the Notes tab shows active notes, pinned first. The **Archive** chip shows archived notes, each with **Restore**.
- **Tags:** add or remove tags in the editor. Tags are searchable.
- **Tasks:** write plain checklist lines inside a note:

  ```text
  - [ ] Call Sam about boxes @due(2026-12-31)
  - [x] Book the van
  ```

  Open tasks appear in the **Tasks** tab under Overdue, Today, Upcoming or No due date. Tap the checkbox to complete a task. Tap the task text to open its note. Due dates are dates only; there are no reminders.
- **Daily note:** tap **Daily note** in the Inbox. It opens today's note, or creates it in the Inbox the first time. There is one daily note per local date.
- **Search:** full-text search across titles, note text and tags. Results show the matching snippet in context. Archived notes are hidden unless **Include archived notes** is ticked.
- **Exports:** Settings → Your data can write a Markdown zip, a plain-text zip or a JSON backup through Android's file picker. Markdown and text exports have one file per note. The JSON backup keeps IDs, tags, Inbox/pin/archive state, timestamps, daily-note dates and resolved link target IDs.
- **Restore:** pick a JSON backup in Settings. A preview shows the note, tag, Inbox, archive and open-task counts before anything changes. Confirming replaces all notes on the phone; a safety copy of the current notes is written first to the app's private `files/safety-backups/` folder. P1 backups without link data still restore; links are rebuilt from the note bodies.
- **In-app updates:** Settings → App updates shows the installed version and build, checks GitHub Releases, shows the new version, build number and release notes, downloads the APK, checks it, and hands it to Android's installer. A quiet check also runs once a day at app start. If a newer version exists, a slim bar appears above the current screen.

## Install on the phone

The target test phone is a Samsung SM-S918B on Android 17. The app supports Android 8.0 (API 26) and newer.

1. On the phone, open <https://github.com/dirtymangotini-byte/second-brain-android/releases/tag/v0.2.0>.
2. Download `second-brain-0.2.0-debug.apk`.
3. Open the downloaded file. If Android asks, allow installs from your browser or Files app, then confirm the install. This installs over P1 if it used the same debug key.
4. Open **Second Brain**. If Android asks for permission to install updates from Second Brain later, read the prompt and allow it only if you want the in-app updater to work.

With USB debugging, `adb install -r second-brain-0.2.0-debug.apk` does the same thing.

### Using the P2 features on the phone

- **Share from Chrome:** open a page in Chrome → menu → **Share** → **Second Brain**. The app opens on the Inbox and the shared text or link is already a note there. Chrome's title or URL text is stored as plain text. Turn off Wi-Fi and data and share again if you want to see that nothing is fetched.
- **Home screen widget:** long-press an empty spot on the home screen → **Widgets** → find **Second Brain** → drag **Quick capture** to the home screen. Tap it. The Inbox opens, the quick capture box has focus, and the keyboard is up. Type and tap **Save to Inbox**.
- **Quick Settings tile:** swipe down twice to open Quick Settings → tap the edit (pencil) button → find **Quick capture** under Second Brain → drag it into the active tiles → **Done**. Tap the tile. The Inbox opens with the quick capture box focused and the keyboard up.
- **Wiki link and backlink:** in the Inbox, tap **Open editor**, type a title such as `Project notes` and body text `See [[Garden plans]]`, then **Save**. Open the note again, scroll to **Links in this note**, and tap **Create note** next to `[[Garden plans]]`. The new note opens. Type some text in it, then scroll to **Backlinks**: it lists `Project notes`. Tap the backlink to return. Rename `Garden plans` to `Garden plans 2027`, save, open `Project notes`, and tap **Open note** next to the old label. It still opens the renamed note. For autocomplete, make at least one note first, then type `[[` and the first letters of its title in another note.
- **Voice memo:** open any note, scroll to the **Voice memo** button, and tap it. Allow the microphone when Android asks. Say a short sentence in English. The text appears in the Note field and you can edit it. Tap **Stop voice** to stop listening. The screen states plainly that speech runs on-device only and that you type instead if it is unavailable.

## In-app updates

The updater follows the P1 behaviour:

- Every version has its own GitHub release tagged `v<version>`, with one asset named `second-brain-<version>-debug.apk`. An existing tag is never changed or overwritten. To publish a fix, bump `versionName` and `versionCode`.
- Each release body starts with `Version <version> · build <number>`. The app reads the newest versioned release, compares the version name and then the build number with the installed app, and offers a newer version with its notes.
- The `android-latest` release always points at the newest APK for older installed builds and keeps one APK asset. The in-app check ignores `android-latest` when a versioned release is available.
- **Update** downloads the APK into the app cache. Before opening Android's installer, the app checks the file's package name, version code and signing certificate against the installed app. It refuses files from another app, older builds, or a different signing key.
- Nothing installs silently. The user taps **Update**, then **Install update**, then confirms in Android's own installer.
- The start check runs at most once a day and stays quiet on network errors. A manual check shows errors in plain words.

### Permissions

- `INTERNET` — **only** for the update check against `api.github.com` and downloading the update APK from the release. No note, task, tag, search, share, voice or export data is sent over the internet. There is no AI, no analytics and no server.
- `REQUEST_INSTALL_PACKAGES` — lets Second Brain hand its own downloaded update APK to Android's package installer. Android still asks the user to allow installs from Second Brain and shows its own install screen.
- `RECORD_AUDIO` — requested only when the user taps **Voice memo** in the editor. Used only for Android's on-device speech recogniser. No audio is saved or uploaded.
- No storage permission is needed. Exports, restores and incoming shares use Android's system intents/file picker.
- No location, contacts, notification or health permissions.

### Signing

Debug builds are signed with a fixed debug keystore committed at `app/second-brain-debug.keystore` (alias `androiddebugkey`, store and key password `android`). It is a public debug key for sideloaded builds, not a Play Store or production secret. Using the same key for every build lets each new APK install over the previous one and lets the updater's signature check pass.

The build's run number from GitHub Actions is embedded as `BUILD_NUMBER`; a local build has `BUILD_NUMBER` 0. The release notes carry the same version and build values so the app can tell which build is newer.

## Data and privacy

- Notes, tags, tasks and wiki links live in a Room database in the app's private storage. The P2 database version 2 adds the `note_links` table and migrates P1 notes in place; links in old note bodies are filled in when the database opens.
- Each link stores the source note, the target note ID (when resolved) and the typed label. The label stays in the note body. A target rename changes the title shown in the Links and Backlinks panels, not the stored ID.
- Shared text is saved directly as an Inbox note. Shared pages are not opened, fetched or previewed. The app has no network code for share, widget, tile or voice.
- Voice uses `SpeechRecognizer.createOnDeviceSpeechRecognizer` on Android 12 and newer. It never creates a network recogniser and does not retry in the cloud. Recognised text is inserted into the editable Note field; raw audio is not kept by Second Brain.
- Android Auto Backup and device-to-device transfer are turned off for all app data (`allowBackup=false` plus explicit extraction rules). Only exports the user makes leave the phone.
- The local database is not encrypted at rest. It relies on the phone's own storage protection and screen lock. Use a locked phone.
- Settings → Privacy and permissions states the same narrow permission use in plain words.
- There is no delete-note button. Use Archive to hide a note from normal lists.

## Build and test

Requirements: JDK 17 and Android SDK with `compileSdk 36` and build-tools. The SDK installs build-tools 35 automatically if needed.

Use Gradle 8.11.1 with JDK 17. The repository has no Gradle wrapper; CI installs Gradle with `gradle/actions/setup-gradle`.

```bash
gradle testDebugUnitTest             # JVM unit tests, including Room, migration/backfill and links with Robolectric
gradle lintDebug                     # Android lint
gradle assembleDebug                 # app/build/outputs/apk/debug/app-debug.apk
gradle connectedDebugAndroidTest     # emulator UI tests, needs a running API 36 emulator
```

The GitHub Actions workflow (`.github/workflows/android.yml`) runs on every pull request and push to `main`:

1. **build:** unit tests, Android lint and debug APK build. Unit tests now cover wiki-link parsing, autocomplete, link create/rename/restore and backfill, voice text insertion and error messages, and capture entry intents, in addition to all P1 tests.
2. **emulator:** boots an API 36 emulator, installs the built APK, and runs the Compose tests with AndroidX Test Orchestrator, so each test gets clean app data. `AppFlowTest` is the P1 journey. `P2FlowTest` covers link autocomplete, create note for an unresolved link, backlinks, and a link that still opens its target after a rename. `P2EntryTest` covers the `ACTION_SEND` `text/plain` share into the Inbox, widget and tile registration, and the quick capture action focusing the field.
3. **publish:** only on a push to `main`, after both jobs pass. It creates `v<version>` if that tag does not exist, with one APK asset, then updates `android-latest` with the same APK and removes older APK assets from `android-latest` so it keeps one APK. If the version tag already exists, publishing is skipped so the tag and its release are never overwritten.

## Project map

- `app/src/main/java/com/dirtymangotini/secondbrain/data/` — Room entities, DAOs, database with v1→v2 migration and link backfill, DataStore update prefs, repository.
- `app/src/main/java/com/dirtymangotini/secondbrain/domain/` — plain-Kotlin wiki-link parsing/autocomplete, voice text helpers, task parsing, search helpers, JSON backup and zip export code.
- `app/src/main/java/com/dirtymangotini/secondbrain/capture/` — quick capture intent, home screen widget provider, Quick Settings tile service.
- `app/src/main/java/com/dirtymangotini/secondbrain/voice/` — on-device speech recogniser controller; no cloud fallback.
- `app/src/main/java/com/dirtymangotini/secondbrain/updates/` — GitHub release parsing and version comparison, APK download/check/installer hand-off.
- `app/src/main/java/com/dirtymangotini/secondbrain/ui/` — Compose screens for Inbox, Notes, editor with links/backlinks/voice, Tasks, Search and Settings.
- `app/src/test/` — JVM tests for parsers, voice text, capture entry, backup, export, search, update logic and the Room database.
- `app/src/androidTest/` — emulator UI journeys for P1 and P2.
