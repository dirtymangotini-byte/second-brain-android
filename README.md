# Second Brain for Android

A private, phone-first notebook. Capture a thought fast, file it later, link notes together, keep tasks inside notes, search everything, and use AI only with your own key. Notes stay in Room on the phone. No account, no cloud sync, no analytics, no server of ours, no Firebase.

This is **P3, version 0.3.0**. It is a separate app from Willow and Story Forge, with its own repo, app ID, database and signing key.

- Repo: <https://github.com/dirtymangotini-byte/second-brain-android>
- Current release (`v0.3.0`): <https://github.com/dirtymangotini-byte/second-brain-android/releases/tag/v0.3.0>
- P2 release (`v0.2.0`): <https://github.com/dirtymangotini-byte/second-brain-android/releases/tag/v0.2.0>
- P1 release (`v0.1.0`): <https://github.com/dirtymangotini-byte/second-brain-android/releases/tag/v0.1.0>
- Catch-up page for older installs (`android-latest`): <https://github.com/dirtymangotini-byte/second-brain-android/releases/tag/android-latest>
- APK name: `second-brain-0.3.0-debug.apk` (versionName `0.3.0`, versionCode `3`)

## What is new in P3

P3 is the AI layer: **bring your own key (BYOK)**. The app has no AI provider of its own, no default provider and no AI key. AI stays off until you add a key and start an action.

- **AI tab:** a new **AI** tab holds **Brain dump** and **Ask your notes**. It also shows whether AI is off, incomplete or on, and which provider and model are saved.
- **Provider settings:** open **AI provider settings** from the AI tab or from Settings. Pick **OpenAI-compatible**, **Anthropic Claude** or **Google Gemini**. Enter the base URL, the exact model name and your own API key. The app does not prefill a provider address. The base URL must start with `https://`; the app does not send a key over plain HTTP.
  - OpenAI-compatible example base URL: `https://api.openai.com/v1` (or any OpenAI-compatible API base, usually ending in `/v1`).
  - Anthropic Claude example base URL: `https://api.anthropic.com`.
  - Google Gemini example base URL: `https://generativelanguage.googleapis.com` (do not add `/v1beta`; the app adds it).
- **Encrypted key:** the API key is encrypted with AES-256-GCM using a key generated inside **Android Keystore**. Only the random IV and ciphertext are written to the app's private `ai_settings` preferences. The key is never stored in plain text, never put in the Room database, JSON backups, Markdown/text exports, Android backup or logs. The key is sent only in a provider request header (`Authorization`, `x-api-key` or `x-goog-api-key`), never in a URL. Redirects are not followed, so credentials are not forwarded to another host.
- **Test connection:** says plainly whether the key and model answered with **"Connection works. The key and model answered."** It uses the form fields and does not save them. If the key field is blank, it uses the saved key. Common failures have plain messages: bad key (`401`/`403`), wrong base URL, rate limit (`429`), no network or timeout, model not found and provider server problems. Raw error bodies and the key are never shown or logged.
- **Brain dump:** paste or type a messy stream of thought. With a saved key, **Split with AI** sends the text and your existing note titles (not other note bodies) to your provider. The assistant proposes separate notes, tasks with due dates, tags and links to existing notes by title. The reply is checked before anything opens: malformed or empty replies show a plain error and save nothing.
- **Confirm screen:** every proposal opens in **Check proposals**. Each card has a Keep switch and editable Title, Note text, Tasks, Tags and Links fields. Turn Keep off to drop a proposal. Nothing is saved until you tap **Save kept**. Kept proposals become Inbox notes. Tasks become plain `- [ ] Task @due(YYYY-MM-DD)` lines. Links become `[[Note title]]` wiki links. Tags are saved on the note.
- **No key in Brain dump:** the screen says plainly that no AI key is set. It offers **Save as one note** (one plain Inbox note, no AI) and **Split on this phone** (no AI, no network). The local splitter uses blank lines to split notes, reads checklist lines as tasks, reads `#tags` and suggests links when an existing note title appears in the text. It uses the same confirm screen, so you can edit, drop or keep every proposal before saving.
- **Ask your notes:** type a question. Second Brain searches active notes (archived notes are not searched) on the phone, ranks the search hits and builds a context pack inside a token budget of about 3000 tokens (estimated as four characters per token). Up to six notes go in. Long notes are cut to fit. The pack holds only note titles, tags and body excerpts plus your question.
- **Context preview:** **Preview what is sent** builds the pack on the phone with no network call. It shows the token estimate, the notes in the pack and the exact system and user text that will be sent. Each answer also has **Preview what was sent**.
- **Grounded answers:** the prompt tells the model to use only the notes in the pack. If the notes do not cover the question, the model replies `NOT_COVERED`; the app shows **"Your notes do not cover this question."** and no sources. If no notes match the search, the app says the same without calling the provider. A normal answer must cite notes with `[S1]`, `[S2]` markers. The app keeps only citations that match real notes in the pack and shows them as **tappable source buttons** that open the note. An answer with no valid citation is rejected and not shown. A failed provider call shows a plain error and never becomes an answer.
- **Fully usable with no key:** quick capture, notes, tags, tasks, search, wiki links, backlinks, share, widget, tile, voice memo, exports, restore and the updater all work with no AI key. Brain dump can save as one note or split on the phone, and retrieval can preview the context pack. Archived notes are excluded from retrieval.

Not in P3: automatic background AI calls, cloud sync, accounts, analytics, a server of ours, Firebase, reminders, weekly review, image or file sharing. Those stay out unless a later phase asks for them.

## P2 features that stay

- **Wiki links:** type `[[` in the Note field. Autocomplete suggests note titles as you type. Pick one to finish the link, for example `[[Alpha target note]]`.
- **Links in the note:** the editor lists every link. A resolved link shows the target note's current title and **Open note**. An unresolved link shows **Create note**. Create note saves the open draft first, makes an empty Inbox note with that name, opens it, and fills in the stored link ID. Existing links keep the target note ID, so renaming the target does not break the link.
- **Backlinks:** each note shows a **Backlinks** panel with every note that links to it. Tap a backlink to open that note. The open draft is saved first.
- **Share into the Inbox:** share text or a link from another app (for example Chrome → Share → Second Brain). The shared text is saved straight into the Inbox with no network fetch and no preview.
- **Home screen widget and Quick Settings tile:** **Quick capture** opens the Inbox with the quick capture box focused and the keyboard up.
- **Voice memo:** in the editor, tap **Voice memo**. Android's on-device English speech recogniser adds recognised text to the editable Note field. There is no cloud speech fallback. The app requests `RECORD_AUDIO` only when you tap Voice memo.

## P1 features that stay

- **Quick capture and Inbox:** write a thought in the Inbox and tap **Save to Inbox**. A title is taken from the first line. **Open editor** starts a longer note. Every new note starts in the Inbox. **File** takes a note out of the Inbox.
- **Notes, tags and archive:** the Notes tab shows active notes, pinned first. The **Archive** chip shows archived notes with **Restore**. Add or remove tags in the editor. Tags are searchable.
- **Tasks:** write plain checklist lines inside a note:

  ```text
  - [ ] Call Sam about boxes @due(2026-12-31)
  - [x] Book the van
  ```

  Open tasks appear in the **Tasks** tab under Overdue, Today, Upcoming or No due date. Tap the checkbox to complete a task. Tap the task text to open its note. Due dates are dates only; there are no reminders.
- **Daily note:** tap **Daily note** in the Inbox. It opens today's note, or creates it in the Inbox the first time. There is one daily note per local date.
- **Search:** full-text search across titles, note text and tags. Results show the matching snippet in context. Archived notes are hidden unless **Include archived notes** is ticked.
- **Exports and restore:** Settings → Your data writes a Markdown zip, a plain-text zip or a JSON backup through Android's file picker. The JSON backup keeps IDs, tags, Inbox/pin/archive state, timestamps, daily-note dates and resolved link target IDs. It does **not** contain AI provider settings or the key. Restore shows a preview first, writes a safety copy of current notes to the app's private `files/safety-backups/` folder, then replaces all local notes.
- **In-app updates:** Settings → App updates shows the installed version and build, checks GitHub Releases, shows the new version, build number and release notes, downloads the APK, checks it, and hands it to Android's installer. A quiet check also runs once a day at app start. If a newer version exists, a slim bar appears above the current screen.

## Install on the phone

The target test phone is a Samsung SM-S918B on Android 17. The app supports Android 8.0 (API 26) and newer.

1. On the phone, open <https://github.com/dirtymangotini-byte/second-brain-android/releases/tag/v0.3.0>.
2. Download `second-brain-0.3.0-debug.apk`.
3. Open the downloaded file. If Android asks, allow installs from your browser or Files app, then confirm. This installs over P1 or P2 if it used the same debug key and keeps local notes.
4. Open **Second Brain**. With USB debugging, `adb install -r second-brain-0.3.0-debug.apk` does the same thing.

### Using P3 on the phone

**Add a key and test the connection**
1. Open the **AI** tab. It must say **No AI key is set** and that AI is off.
2. Tap **Add an AI key in settings** (or Settings → AI provider settings).
3. Pick **OpenAI-compatible**, **Anthropic Claude** or **Google Gemini**.
4. Enter the base URL, the exact model name and your API key. Use the examples on the screen for the base URL. The URL must start with `https://`.
5. Tap **Test connection** before saving. Read the plain result. **"Connection works. The key and model answered."** means the key and model are good. A red message explains a bad key, wrong base URL, rate limit, no network or missing model.
6. Tap **Save settings**. The screen must say the key is encrypted with Android Keystore and that a key is saved safely. The key field clears. The saved key is now kept in Android Keystore.
7. Go back to the **AI** tab. The status must show the provider and model.
8. Optional: tap **Remove saved key** to turn AI off again. The app must show **No AI key is set**.

**Brain dump with AI**
1. Open **AI → Open Brain dump**. Paste a messy stream of thought with a few topics, for example tasks and dates.
2. Read the AI disclosure. Tap **Split with AI**.
3. Check the **Check proposals** screen. Each proposal has editable fields and a Keep switch. Edit a title, change a date in the Tasks field, drop one proposal with its switch, and keep the others.
4. Nothing is saved until you tap **Save kept**. After that, kept notes appear in the Inbox with their tasks, tags and `[[links]]`. Open one and check the Tasks and Notes tabs.
5. Without a key, open **Brain dump** and check that it says no key is set. Type two paragraphs separated by a blank line, tap **Split on this phone**, check the confirm screen, then **Save kept**. Or tap **Save as one note** and check that one plain Inbox note is made.

**Ask your notes**
1. Make a couple of notes in different topics first.
2. Open **AI → Open Ask your notes**. Type a question about one note.
3. Tap **Preview what is sent**. Check the token estimate, the note titles and the exact text. Close the preview. No network call is made for the preview.
4. Tap **Ask notes**. The answer must list **Sources used** as buttons with note titles. Tap one: its note opens. Use the back arrow to return.
5. Ask a question your notes do not cover. The answer must say **"Your notes do not cover this question."** with no sources. It must not guess.
6. With no key, open **Ask your notes**. The screen must say no AI key is set, **Ask notes** must be off, and **Preview what is sent** must still show the local context pack.
7. Put the phone in aeroplane mode and tap **Ask notes** with a key saved. The error must say there is no network connection, and no answer card appears. Turn off Wi-Fi and mobile data to test this.

**Check errors**
1. In AI settings, type a wrong key and tap **Test connection**. It must say the provider rejected the API key.
2. Use a wrong base URL (for example `https://api.openai.com` without `/v1` for an OpenAI-compatible provider) and test. It must say the address was not found or to check the base URL.
3. Use a wrong model name and test. It must say the provider does not have that model.
4. Fast repeated requests may show the rate limit message. Wait a little and try again.

**Check the key stays private**
- In Settings → Your data, export a JSON backup and open it. It must not contain your provider settings or key.
- Turn off Wi-Fi and mobile data. All notes, tasks, links, exports and local split still work with no key and no network.
- No automatic AI call happens at app start. The only automatic network use is the once-a-day update check to GitHub.

## In-app updates

The updater keeps the P1 behaviour:

- Every version has its own GitHub release tagged `v<version>`, with one asset named `second-brain-<version>-debug.apk`. An existing tag is never changed or overwritten. To publish a fix, bump `versionName` and `versionCode`.
- Each release body starts with `Version <version> · build <number>`. The app reads the newest versioned release, compares the version name and then the build number with the installed app, and offers a newer version with its notes.
- The `android-latest` release always points at the newest APK for older installed builds and keeps one APK asset. The in-app check ignores `android-latest` when a versioned release is available.
- **Update** downloads the APK into the app cache. Before opening Android's installer, the app checks the file's package name, version code and signing certificate against the installed app. It refuses files from another app, older builds, or a different signing key.
- Nothing installs silently. The user taps **Update**, then **Install update**, then confirms in Android's own installer.
- The start check runs at most once a day and stays quiet on network errors. A manual check shows errors in plain words.

### Permissions

- `INTERNET` — used for the GitHub release check and APK download, and for AI calls the user starts with their own key to the provider they entered. **No AI call happens without a tap** on Test connection, Split with AI or Ask notes. With no key, no AI network call is possible. No account, analytics, server of ours or Firebase.
- `REQUEST_INSTALL_PACKAGES` — lets Second Brain hand its own downloaded update APK to Android's package installer. Android still asks the user to allow installs from Second Brain and shows its own install screen.
- `RECORD_AUDIO` — requested only when the user taps **Voice memo** in the editor. Used only for Android's on-device speech recogniser. No audio is saved or uploaded.
- No storage permission is needed. Exports, restores and incoming shares use Android's system intents/file picker.
- No location, contacts, notification or health permissions.

### Signing

Debug builds are signed with a fixed debug keystore committed at `app/second-brain-debug.keystore` (alias `androiddebugkey`, store and key password `android`). It is a public debug key for sideloaded builds, not a Play Store or production secret. Using the same key for every build lets each new APK install over the previous one and lets the updater's signature check pass.

The build's run number from GitHub Actions is embedded as `BUILD_NUMBER`; a local build has `BUILD_NUMBER` 0. The release notes carry the same version and build values so the app can tell which build is newer.

## Data and privacy

- Notes, tags, tasks and wiki links live in a Room database in the app's private storage. The database version stays at 2; P3 adds no tables and does not change notes.
- Each link stores the source note, the target note ID (when resolved) and the typed label. The label stays in the note body. A target rename changes the title shown in the Links and Backlinks panels, not the stored ID.
- AI provider choice, base URL and model name live in private `ai_settings` preferences. The API key is stored there only as AES-256-GCM ciphertext. The encryption key lives in Android Keystore and never leaves it. Settings are not in exports or backups. **AI key material is never logged.**
- Brain dump sends only the text the user pasted and the titles of existing active notes, not note bodies. Ask your notes sends only the context pack shown in the preview and the question. The provider's answer is read for citations and is never stored as a note automatically.
- Shared text is saved directly as an Inbox note. Shared pages are not opened, fetched or previewed.
- Voice uses `SpeechRecognizer.createOnDeviceSpeechRecognizer` on Android 12 and newer. It never creates a network recogniser and does not retry in the cloud.
- Android Auto Backup and device-to-device transfer are turned off for all app data (`allowBackup=false` plus explicit extraction rules excluding preferences, files and databases). Only exports the user makes leave the phone.
- The local database is not encrypted at rest. It relies on the phone's own storage protection and screen lock. Use a locked phone.
- Settings → Privacy and permissions states the same permission use in plain words.
- There is no delete-note button. Use Archive to hide a note from normal lists.

## Build and test

Requirements: JDK 17 and Android SDK with `compileSdk 36` and build-tools. The SDK installs build-tools 35 automatically if needed.

Use Gradle 8.11.1 with JDK 17. The repository has no Gradle wrapper; CI installs Gradle with `gradle/actions/setup-gradle`.

```bash
gradle testDebugUnitTest             # JVM unit tests, including Room and the AI pure logic
gradle lintDebug                     # Android lint
gradle assembleDebug                 # app/build/outputs/apk/debug/app-debug.apk
gradle connectedDebugAndroidTest     # emulator UI tests, needs a running API 36 emulator
```

The GitHub Actions workflow (`.github/workflows/android.yml`) runs on every pull request and push to `main`:

1. **build:** unit tests, Android lint and debug APK build. P3 unit tests cover brain dump JSON parsing (tasks, dates, tags, existing-title links), local split, proposal text round trips, the context pack builder and token budget, retrieval with a **fake `AiClient`** (cited sources, not-covered, uncited rejection, provider error, empty pack), request/response/error mapping for all three provider families, and encrypted settings storage with a fake cipher and plaintext leak checks. **No unit test calls a real provider.**
2. **emulator:** boots an API 36 emulator, installs the built APK, and runs the Compose tests with AndroidX Test Orchestrator, so each test gets clean app data. `AppFlowTest` is the P1 journey. `P2FlowTest` and `P2EntryTest` cover P2. `P3JourneyTest` covers the Settings and AI provider settings screens (saving a fake key to the real Android Keystore without tapping Test connection), the no-key Brain dump plain-save path, the confirm screen (edit title, drop one proposal, keep one, save to Inbox), and the no-key retrieval notice with local context preview. **The emulator tests never tap Test connection, Split with AI or Ask notes with a key, so CI never calls a real provider.**
3. **publish:** only on a push to `main`, after both jobs pass. It creates `v<version>` if that tag does not exist, with one APK asset, then updates `android-latest` with the same APK and removes older APK assets from `android-latest` so it keeps one APK. If the version tag already exists, publishing is skipped so the tag and its release are never overwritten.

## Project map

- `app/src/main/java/com/dirtymangotini/secondbrain/domain/ai/` — pure AI logic: provider models and protocol builders/response parsers/error mapping, brain dump prompt/parser/local splitter, proposal text helpers, context pack builder, retrieval engine and answer citation parser.
- `app/src/main/java/com/dirtymangotini/secondbrain/ai/` — Android pieces: Keystore AES-GCM secret cipher, encrypted private settings store, HTTP provider client.
- `app/src/main/java/com/dirtymangotini/secondbrain/data/` — Room entities, DAOs, database with v1→v2 migration and link backfill, DataStore update prefs, repository (including proposal save and local search-driven context pack).
- `app/src/main/java/com/dirtymangotini/secondbrain/domain/` — plain-Kotlin wiki-link parsing, voice text helpers, task parsing, search helpers, JSON backup and zip export code.
- `app/src/main/java/com/dirtymangotini/secondbrain/capture/` — quick capture intent, home screen widget provider, Quick Settings tile service.
- `app/src/main/java/com/dirtymangotini/secondbrain/voice/` — on-device speech recogniser controller; no cloud fallback.
- `app/src/main/java/com/dirtymangotini/secondbrain/updates/` — GitHub release parsing and version comparison, APK download/check/installer hand-off.
- `app/src/main/java/com/dirtymangotini/secondbrain/ui/` — Compose screens for Inbox, Notes, editor with links/backlinks/voice, Tasks, Search, Settings, AI hub, AI provider settings, Brain dump, proposal confirm and Ask your notes chat.
- `app/src/test/` — JVM tests for parsers, AI logic with fakes, encrypted settings with a fake cipher, voice text, capture entry, backup, export, search, update logic and the Room database.
- `app/src/androidTest/` — emulator UI journeys for P1, P2 and P3.
