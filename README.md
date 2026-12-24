# Second Brain for Android

A private, phone-first notebook. Capture a thought fast, file it later, link notes together, keep tasks inside notes, search by word or by meaning, review your backlog, and use AI only with your own key or the optional on-device model. Notes stay in Room on the phone. No account, no cloud sync, no analytics, no server of ours, no Firebase.

This is **P4, version 0.4.0**. It is a separate app from Willow and Story Forge, with its own repo, app ID, database and signing key.

- Repo: <https://github.com/dirtymangotini-byte/second-brain-android>
- Current release (`v0.4.0`): <https://github.com/dirtymangotini-byte/second-brain-android/releases/tag/v0.4.0>
- Changelog: [CHANGELOG.md](CHANGELOG.md) (the same file is bundled into the app for Settings → What's new)
- Catch-up page for older installs (`android-latest`): <https://github.com/dirtymangotini-byte/second-brain-android/releases/tag/android-latest>
- APK name: `second-brain-0.4.0-debug.apk` (versionName `0.4.0`, versionCode `4`)

## What is new in P4

### 1. Meaning search on the phone, with no key

Search now has two modes, shown plainly on the Search screen: **Keyword** and **Meaning**. Keyword search works exactly as before: words in titles, notes and tags, with archived notes hidden unless you tick the box.

Meaning search finds notes with a similar meaning, even when they use different words. For example, a query `gardening` can find a note that says "Buy seeds for the vegetable patch and rake the beds".

- **The model runs on the phone.** Second Brain bundles a small deterministic embedding model (`OnPhoneEmbeddingModel`). It turns text into a 192-number vector using word features, character trigrams and a built-in map of everyday meaning groups (for example garden / seeds / soil / rake, or doctor / clinic / prescription). It needs no download, no key and no network. It is a feature-hashing model, not a neural network. It is fast and private, and its meaning sense comes from the built-in groups.
- **Private local index.** Vectors live in the private Room table `note_embeddings`, with a fingerprint of the model and note text. They are not in exports or JSON backups. The database moves to version 3 with a real migration from version 2.
- **Gradual background build.** The app indexes notes in small background batches on this phone. When the app stops, the next run continues where it left off. Saving a note removes its old vector at once, so an edited note is never matched by its old meaning; the next batch indexes it again.
- **Honest index status.** Meaning mode shows the index state, for example "Meaning index complete: all 12 notes are indexed on this phone." or "Meaning index: 4 of 12 notes indexed. 8 notes are not indexed yet, so meaning search may miss them." When some notes are not indexed, the empty state says so and suggests Keyword search or waiting a moment. Meaning search only looks at indexed notes.
- Saved edits, Inbox, archive, keyword search and all note features work with no key and no network.

### 2. Optional on-device model for AI entry and AI retrieval

AI settings now has an **AI engine** choice: **Your own key** (the P3 BYOK path) or **On this phone (no key)**. The own-key path is unchanged: OpenAI-compatible, Anthropic Claude or Google Gemini, base URL, model name, encrypted key, Test connection and plain errors.

When you pick **On this phone (no key)**:

- **No key, no download, no network.** `BuiltInOnDeviceModel` runs inside the app. It is a small built-in extractive model, not a cloud large language model, and the app says that plainly.
- **AI entry (Brain dump):** **Split with AI** runs on the phone. It splits the text into proposals on blank lines and reads `#tags`, checklist tasks with `@due(...)` dates, and links to existing notes by title. Every proposal opens on the same **Check proposals** screen; nothing is saved until **Save kept**. No network call happens.
- **AI retrieval (Ask your notes):** the context pack is still built on the phone and can be previewed. **Ask notes** answers by quoting the best matching sentences from the pack, with real `[S#]` citations and tappable note sources. If no line in the pack answers the question, it says **"Your notes do not cover this question."** with no sources. It never writes facts that are not in the pack.
- **Test on-device model:** a local check that says "On-device model works on this phone. No network or key is needed."
- **Honest fallback when a phone cannot run it:** at start the app checks available memory (`AndroidOnDeviceCapability`). If Android reports low memory (a low-RAM device or under 1 GB total memory), on-device AI is marked unavailable. AI settings, the AI hub, Brain dump and Ask your notes all say so in plain words. Brain dump falls back to **Save as one note** and **Split on this phone**; Ask your notes falls back to **Preview what is sent** (and your own key if you have one); settings offers **Use your own key instead**. Nothing crashes and no feature is blocked.
- **Preview text:** in on-device mode the preview says the pack is read on this phone and nothing is sent anywhere.

### 3. Review screen: one place to clear the backlog

The Inbox has a **Review** card with a live count and an **Open review** button. The Review screen groups all local backlog in one place:

- **Tasks now due:** open tasks due today or overdue. Tick the checkbox to finish a task, or tap the task to open its note.
- **Open loops:** open tasks with no due date (or an invalid date). Tick to finish, or open the note to set a date.
- **Stale notes:** active notes not changed for 30 days or more. Open one, or archive it.
- **Left in Inbox:** active notes still in the Inbox. Open one, or **File** it out of the Inbox.

It shows a count for each group, a plain "Nothing needs review" state when the backlog is clear, and works fully offline with no AI.

### 4. Changelog and Settings → What's new

- **One source:** `CHANGELOG.md` at the repo root is the only changelog file. The Gradle build copies it into the APK as the asset `changelog.md` before assets are merged. The repo file and the app screen cannot drift apart.
- **What's new:** Settings now has a **What's new** card and button. It opens the bundled changelog, works offline, lists **0.4.0, 0.3.0, 0.2.0, 0.1.0** newest first, and marks the installed version with a **This version** badge. The root file also marks `0.4.0 — current`.
- **Updater marker line unchanged:** release notes still start with `Version <version> · build <number>`, and the updater code is unchanged. The `android-latest` release still keeps exactly one APK asset.

Not in P4: automatic background AI calls, cloud sync, accounts, analytics, a server of ours, Firebase, reminders, weekly review, image or file sharing, neural on-device language generation, or downloading an AI model. The on-device model is bundled and extractive by design.

## Earlier features that stay

- **P3 own-key AI:** encrypted provider settings for OpenAI-compatible, Anthropic Claude and Google Gemini; Test connection; Brain dump with confirm screen; Ask your notes with context pack preview, cited answers, tappable sources and honest not-covered/error states; plain "Save as one note" and "Split on this phone".
- **P2:** wiki links with autocomplete, open/create note, stable link IDs across renames, backlinks, share into Inbox, home screen widget, Quick Settings tile, on-device English Voice memo with no cloud fallback.
- **P1:** Quick capture and Inbox, notes with tags, pin and archive, checklist tasks with due dates, daily note, full-text search, Markdown/plain-text/JSON exports, restore with preview and safety copy, in-app updater.

## Install on the phone

The target test phone is a Samsung SM-S918B on Android 17. The app supports Android 8.0 (API 26) and newer.

1. On the phone, open <https://github.com/dirtymangotini-byte/second-brain-android/releases/tag/v0.4.0>.
2. Download `second-brain-0.4.0-debug.apk`.
3. Open the downloaded file. If Android asks, allow installs from your browser or Files app, then confirm. This installs over P1, P2 or P3 if it used the same debug key and keeps local notes. The database migrates from version 2 to 3 on first open.
4. Open **Second Brain**. With USB debugging, `adb install -r second-brain-0.4.0-debug.apk` does the same thing.

### Using P4 on the phone

**Meaning search**
1. Make a note such as "Buy seeds for the vegetable patch and rake the beds" and another note "Car repair receipts".
2. Open **Search**. It must say **Search mode: Keyword**. Search `gardening`. Keyword mode must find no match (the word is not in the note).
3. Tap **Meaning**. The screen must say **Search mode: Meaning** and show the **Meaning index** line. Wait a moment if it says notes are not indexed yet. The garden note must appear with a **Meaning match** percentage. The car note must not appear.
4. Tap **Keyword**, search `seeds`: the garden note must appear as before.
5. Edit the garden note and save. Meaning search must not match the old meaning; after a moment the index line updates and the note is indexed again. Archive a note: it appears in meaning search only when **Include archived notes** is ticked.
6. Turn on aeroplane mode. Meaning search, keyword search and indexing must still work.

**On-device model, no key**
1. Open **AI → AI settings**. Under **AI engine**, tap **On this phone (no key)**.
2. Read the on-device card. On the SM-S918B it must say **"The on-device model is ready on this phone."** If a phone reports low memory, it must instead say so plainly and offer **Use your own key instead**, with the no-key fallback options still working.
3. Tap **Test on-device model**. It must say **"On-device model works on this phone. No network or key is needed."**
4. Tap **Save settings**. The AI hub must say **"AI is on with the on-device model. No key is used. Nothing leaves this phone."**
5. Turn on aeroplane mode. Open **Brain dump**, paste two paragraphs separated by a blank line with a task, date, `#tag` and an existing note title. Tap **Split with AI**. Check the proposals, edit or drop one, then **Save kept**. Kept notes must land in the Inbox.
6. Open **Ask your notes**. Ask a question one of your notes answers. Tap **Preview what is sent**: it must say the on-device model reads the pack on this phone and nothing is sent. Tap **Ask notes**. The answer must quote your note with a **Sources used** button; tap it to open the note. Ask a question your notes do not cover: it must say **"Your notes do not cover this question."** with no sources.
7. Switch **AI engine** back to **Your own key** and check the P3 settings, encrypted key state and Test connection fields are still there.

**Review**
1. Add a note with `- [ ] Call Sam today @due(2020-01-01)` and `- [ ] Undated loop task`.
2. In the Inbox, tap **Open review**. Check **Tasks now due**, **Open loops**, and **Left in Inbox**.
3. Tick the due task, **File** the Inbox note. The counts must drop. For a stale note (one not changed for 30 days or more), check **Open** and **Archive**.
4. With a clear backlog, the screen must say **"Nothing needs review."**

**What's new**
1. Open **Settings → What's new**. Version 0.4.0 must be first and carry the **This version** badge.
2. Scroll down: 0.3.0, 0.2.0 and 0.1.0 must all be there. Turn on aeroplane mode and reopen it: it still works offline.

**Check the key stays private and AI stays opt-in**
- Export a JSON backup from Settings → Your data and open it. It must not contain AI settings, the key or the meaning index.
- With no AI key and no on-device engine selected, all notes, keyword search, meaning search, Review, What's new, local split and context preview work offline.
- No automatic AI call happens at app start. The only automatic network use is the once-a-day GitHub update check.

## In-app updates

The updater keeps the earlier behaviour:

- Every version has its own GitHub release tagged `v<version>`, with one asset named `second-brain-<version>-debug.apk`. An existing tag is never changed or overwritten. To publish a fix, bump `versionName` and `versionCode`.
- Each release body starts with `Version <version> · build <number>`. The app reads the newest versioned release, compares the version name and then the build number with the installed app, and offers a newer version with its notes.
- The `android-latest` release always points at the newest APK for older installed builds and keeps one APK asset.
- **Update** downloads the APK into the app cache. Before opening Android's installer, the app checks package name, version code and signing certificate against the installed app. Nothing installs silently.
- The start check runs at most once a day and stays quiet on network errors.

### Permissions

- `INTERNET` — used for the GitHub release check and APK download, and for own-key AI calls the user starts with their own key to the provider they entered. **No AI call happens without a tap** on Test connection, Split with AI or Ask notes. Meaning search, the on-device model, Review, What's new and indexing never use the network. No account, analytics, server of ours or Firebase.
- `REQUEST_INSTALL_PACKAGES` — lets Second Brain hand its own downloaded update APK to Android's package installer. Android still asks the user.
- `RECORD_AUDIO` — requested only when the user taps **Voice memo** in the editor. Used only for Android's on-device speech recogniser. No audio is saved or uploaded.
- No storage, location, contacts, notification or health permissions.

### Signing

Debug builds are signed with a fixed debug keystore committed at `app/second-brain-debug.keystore` (alias `androiddebugkey`, store and key password `android`). It is a public debug key for sideloaded builds, not a Play Store or production secret. Using the same key for every build lets each new APK install over the previous one and lets the updater's signature check pass.

The build's run number from GitHub Actions is embedded as `BUILD_NUMBER`; a local build has `BUILD_NUMBER` 0.

## Data and privacy

- Notes, tags, tasks and wiki links live in a Room database in the app's private storage. P4 adds the private `note_embeddings` table and moves the database from version 2 to 3. Existing notes are untouched and indexed in the background.
- The meaning index holds a 192-number vector and a text fingerprint per note. It never leaves the phone and is not in exports or backups. Restoring a backup clears the index and it rebuilds in the background.
- AI provider choice, engine choice, base URL and model name live in private `ai_settings` preferences. The API key is stored only as AES-256-GCM ciphertext, with the key in Android Keystore. AI key material is never logged. Settings are not in exports or backups.
- Brain dump sends only pasted text and existing active note titles when **Your own key** is selected. Ask your notes sends only the context pack shown in the preview and the question. In **On this phone** mode, nothing is sent anywhere.
- Android Auto Backup and device-to-device transfer are turned off for all app data. Only exports the user makes leave the phone.
- The local database is not encrypted at rest. It relies on the phone's own storage protection and screen lock. Use a locked phone.
- There is no delete-note button. Use Archive to hide a note from normal lists.

## Build and test

Requirements: JDK 17 and Android SDK with `compileSdk 36` and build-tools. Use Gradle 8.11.1. The repository has no Gradle wrapper; CI installs Gradle with `gradle/actions/setup-gradle`.

```bash
gradle testDebugUnitTest             # JVM unit tests, including Room, migration and P4 logic
gradle lintDebug                     # Android lint
gradle assembleDebug                 # app/build/outputs/apk/debug/app-debug.apk
gradle connectedDebugAndroidTest     # emulator UI tests, needs a running API 36 emulator
```

The GitHub Actions workflow (`.github/workflows/android.yml`) runs on every pull request and push to `main`:

1. **build:** unit tests, Android lint and debug APK build. P4 unit tests cover the on-phone embedding model (meaning match with no shared words, unrelated text stays low, codec), the gradual indexer (partial batch status, complete status, stale edit, archived notes, cascade delete), the on-device model (local split, quoted answer with sources, not-covered, empty pack), the Review planner (due, overdue, open loops, stale boundary, Inbox), the changelog parser and the root CHANGELOG.md, encrypted settings with an engine choice, and a real **Room migration 2 → 3 test** using the exported P3 schema. **No unit test calls a real provider.**
2. **emulator:** boots an API 36 emulator, installs the built APK, and runs the Compose tests with AndroidX Test Orchestrator, so each test gets clean app data. `AppFlowTest` is P1, `P2FlowTest` and `P2EntryTest` cover P2, `P3JourneyTest` covers P3, and `P4JourneyTest` covers P4: meaning search showing mode and finding a note with no shared query word while keyword still works; the Review screen ticking a due task and filing an Inbox note; picking the on-device model, testing it locally, splitting a brain dump through confirm, and asking a notes question that returns a tappable source; and Settings → What's new with 0.4.0 marked current and 0.1.0 at the bottom. **The emulator tests never tap Test connection in own-key mode, Split with AI with a provider key, or Ask notes with a provider key, so CI never calls a real provider.**
3. **publish:** only on a push to `main`, after both jobs pass. It creates `v<version>` if that tag does not exist, with one APK asset, then updates `android-latest` with the same APK and removes older APK assets from `android-latest` so it keeps one APK. If the version tag already exists, publishing is skipped.

## Project map

- `CHANGELOG.md` — single source for the repo changelog and the bundled What's new screen.
- `app/src/main/java/com/dirtymangotini/secondbrain/domain/search/` — on-phone embedding model, vector codec and search mode.
- `app/src/main/java/com/dirtymangotini/secondbrain/domain/ai/` — pure AI logic: provider models/protocols, brain dump prompt/parser/local splitter, proposal helpers, context pack builder, retrieval engine, and the built-in on-device extractive model.
- `app/src/main/java/com/dirtymangotini/secondbrain/domain/` — search helpers, task parsing, wiki links, backup/export code, Review planner and changelog parser.
- `app/src/main/java/com/dirtymangotini/secondbrain/ai/` — Keystore cipher, encrypted settings store, HTTP provider client, on-device capability check.
- `app/src/main/java/com/dirtymangotini/secondbrain/data/` — Room entities, DAOs, database with migrations 1→2 and 2→3, gradual embedding indexer, repository, update prefs.
- `app/src/main/java/com/dirtymangotini/secondbrain/updates/` — GitHub release parsing, APK download/check/installer hand-off.
- `app/src/main/java/com/dirtymangotini/secondbrain/capture/` and `voice/` — entry points and on-device speech.
- `app/src/main/java/com/dirtymangotini/secondbrain/ui/` — Compose screens including Search modes, AI hub/settings, Brain dump, confirm, Ask your notes, Review and What's new.
- `app/schemas/` — exported Room schemas for the migration test.
- `app/src/test/` — JVM tests for parsers, AI logic with fakes, embedding model/indexer, Review planner, changelog, voice, capture, backup, export, search, updates, encrypted settings and Room including migration.
- `app/src/androidTest/` — emulator UI journeys for P1, P2, P3 and P4.
