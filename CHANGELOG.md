# Changelog

All notable changes to Second Brain for Android. Newest version first. This same file is bundled into the app for Settings → What's new and works offline.

## 0.4.0 — current

- Meaning search on the phone: find notes by meaning, not only by their words. The bundled embedding model runs on this phone with no key and no download. Search now shows whether it is in Keyword mode or Meaning mode. Keyword search works the same as before.
- Gradual meaning index: the app builds the index in small background batches on this phone. The Search screen says plainly how many notes are indexed and how many are not indexed yet, so a partial index never looks complete.
- Optional on-device model: AI entry (Brain dump) and AI retrieval (Ask your notes) can now work with no key at all. Pick "On this phone (no key)" in AI settings. It splits a brain dump on the phone and answers notes questions by quoting the best matching lines with real note sources. Nothing leaves the phone.
- Honest fallback: if a phone reports low memory and cannot run the on-device model, the app says so plainly and falls back to your own key or the no-key local options. Your own-key provider settings, encrypted key, Test connection and all three provider families stay as they were.
- Review screen: one place to clear the backlog. It groups tasks now due (today or overdue), open loops (open tasks with no due date), stale notes (active notes not changed for 30 days or more) and notes left in the Inbox. Tick a task, file an Inbox note, open a note or archive a stale note.
- What's new: the changelog is bundled into the app and opens from Settings → What's new. It works offline, lists versions newest first back to v0.1.0, and marks the version installed on this phone.
- Room database version 3: adds the private `note_embeddings` table for the meaning index. Existing notes are kept, indexed in the background, and the migration is tested from a real version 2 database.
- Local only, no account, no analytics, no server of ours, no Firebase. Exports and JSON backups stay the same and do not include the meaning index or AI settings.

## 0.3.0

- AI provider settings with your own key: choose OpenAI-compatible, Anthropic Claude or Google Gemini, then enter a base URL, model name and your own API key. No provider is set by default and AI is off until you add a key.
- Your key is encrypted with Android Keystore (AES-256-GCM) and stays only on this phone. It never goes into plain preferences, exports, JSON backups or logs. Test connection says plainly whether the key and model answered or what went wrong.
- Brain dump: paste a messy stream of thought. AI proposes separate notes, tasks with dates, tags and links to existing notes by title. A confirm screen lets you edit, drop or keep every proposal; nothing is saved until you tap Save kept. With no key, save as one plain note or split on this phone with no network.
- Ask your notes: the context pack is built on the phone from local search results inside a token budget. Preview exactly what is sent. Answers must cite your notes and show tappable sources. If your notes do not cover the question, the answer says so. Failed calls never become answers.
- Plain errors for a bad key, wrong base URL, rate limit, no network and model not found.
- P1 and P2 features stay: notes, tags, tasks, search, wiki links, backlinks, share into Inbox, widget, tile, voice memo, exports, restore and the in-app updater.

## 0.2.0

- Wiki links: type `[[` in a note to get title suggestions, open a linked note, or create a note for an unresolved link. Links keep the target note ID, so they still work after a rename.
- Backlinks: each note lists the notes that link to it, and each one opens.
- Share text or a link from another app straight into the Inbox. Shared pages are not fetched.
- Home screen widget and Quick Settings tile for Quick capture.
- On-device Voice memo in the editor: Android's on-device English speech recogniser adds text to the note. No cloud speech fallback.
- Same local Room notes, exports, JSON restore and in-app updater. Database version 2 adds the link table and backfills old `[[links]]`.

## 0.1.0

- First standalone release: a private, phone-first notebook with Quick capture and an Inbox, notes with tags, pin and archive, checklist tasks with due dates, a daily note and full-text search.
- Exports as Markdown zip, plain-text zip or a JSON backup, with a restore preview and a local safety copy.
- Local Room database, no account, no analytics, no server of ours and no Firebase. Android backup and device transfer are off.
- In-app updater against this app's own GitHub Releases: one APK per version, a tag `v<version>`, an `android-latest` catch-up page, and an APK package and signature check before Android's installer opens.
