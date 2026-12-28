# Tumpuk

> **Save now. Organize later. Find anytime.**

Tumpuk is a local-first personal inbox for collecting links, text, notes, images, and documents from across your apps. Capture something quickly, keep it in one place, and organize it when you are ready.

> **Project status: Pre-development / planning**  
> This repository documentation describes the intended product. Features listed as planned are not implemented or available yet.

## What is Tumpuk?

Useful things end up scattered across browser tabs, chat apps, screenshots, downloads, and note-taking tools. Tumpuk aims to give those things one dependable home.

The central idea is simple: **capture first, organize later**. Core features are designed to work offline, without requiring an account or a cloud service.

## Planned features

### Core experience

- **Quick Save** — capture text and links with as few steps as possible.
- **Inbox** — one place for recently saved items.
- **Android Share Target** — save supported content from other apps through the system Sharesheet.
- **Notes** — create and edit personal text notes.
- **Search** — find saved information by title, text, URL, and supported metadata.
- **Favorites, Archive & Trash** — keep the Inbox useful without losing control of older items.

### Organization and reliability

- Tags and user-created collections.
- Filters, sorting, and bulk actions.
- Image and document attachments.
- Export and import with validation.
- Light, dark, and system themes.

### Future possibilities

- Rich link previews, reminders, and home-screen widgets.
- OCR and PDF text extraction.
- Optional encrypted synchronization.
- Desktop companion and browser extension.

Future possibilities are not commitments and will be evaluated separately. Tumpuk's core workflows must remain useful without network access or AI services.

## Product principles

- **Local-first:** local storage is the source of truth for core functionality.
- **Privacy by default:** no account is required for core use; analytics and advertising are not part of the initial product baseline.
- **Fast capture:** saving an item must not require choosing a folder or tag first.
- **Accessible:** support screen readers, font scaling, adequate contrast, and clear interaction states.
- **Multiplatform-minded:** share business logic and UI where it makes sense while keeping native platform integrations isolated.

## Technology direction

| Area | Intended technology |
|---|---|
| Language | Kotlin |
| Multiplatform | Kotlin Multiplatform (KMP) |
| UI | Compose Multiplatform |
| Design system | Material 3 with a Material 3 Expressive direction |
| Initial platform | Android |
| Future platform | iOS |
| Database | Room with KMP support is the preferred candidate, subject to compatibility validation |
| Async | Kotlin Coroutines and Flow |
| Preferences | A verified KMP-compatible preference store |
| Networking | Optional only; core functionality must not depend on it |

Dependency versions will be selected from stable, mutually compatible releases and centralized in the Gradle version catalog. See `PRD.md` for architecture constraints and technology decision criteria.

## Repository documentation

| File | Purpose |
|---|---|
| [`PRD.md`](PRD.md) | Product requirements, scope, acceptance criteria, data model, architecture, and roadmap |
| [`AGENT.md`](AGENT.md) | Instructions and engineering rules for AI coding agents |
| [`docs/`](docs/) | Architecture decisions, privacy notes, and implementation guides (to be added as the project grows) |

## Project status and roadmap

The current focus is the project foundation. The intended delivery sequence is:

1. **Foundation** — KMP project setup, build configuration, design system, persistence foundation, and CI.
2. **Inbox & Capture** — notes, text and link capture, Android share handling, and item lifecycle.
3. **Organization & Search** — tags, collections, filters, and search improvements.
4. **Attachments & Experience** — images, documents, previews, onboarding, and polished states.
5. **Reliability** — export/import, migration tests, accessibility, privacy review, and performance validation.
6. **Public release** — testing, release preparation, and later iOS integration.

Milestones describe sequence, not calendar commitments. See `PRD.md` for detailed requirements and release gates.

## Getting started

### Prerequisites

- JDK 17+ (JDK 21 is what the project is built and tested with).
- Android SDK with platform `android-37.0` (compileSdk 37) and build-tools 36+ (`ANDROID_HOME` or
  `local.properties` → `sdk.dir`).
- No Android Studio needed; the command line is enough.

### Module layout

```text
core/        pure Kotlin: models, use cases, repositories, Room database, backup logic (unit tested on the JVM)
ui/          Compose Multiplatform: design system, screens, view models, navigation, AppContainer
androidApp/  Android host: Application, MainActivity, share-intent intake, DataStore, attachment + backup IO
```

### Build and test

```bash
# Unit tests for the shared core (Room on an in-memory SQLite database)
./gradlew :core:jvmTest

# Debug APK
./gradlew :androidApp:assembleDebug
# → androidApp/build/outputs/apk/debug/androidApp-debug.apk

# Install on a connected device/emulator
adb install -r androidApp/build/outputs/apk/debug/androidApp-debug.apk
```

On a small machine, cap the Gradle daemon: `-Dorg.gradle.jvmargs="-Xmx2560m -Dfile.encoding=UTF-8"`.
A cloud sandbox works too (see `docs/decisions/0001-tech-stack.md` for the toolchain versions).

### What works today

- Full-screen note editor for title, text, and an optional link — the same screen creates and edits; the stored type (note vs link) is derived from what is filled in, never chosen by the user. Capture never requires a tag or collection first.
- Inbox, Archive, Trash, Favorites views; favorite / archive / trash / restore / permanent delete.
- Item editor with tags, collections, favorite, archive/trash/restore and link opening — reachable by tapping any row.
- Attachments added from the editor (system multi-file picker); files picked before saving are staged and linked on save, removed files are deleted from storage.
- Full-screen image viewer (pinch/double-tap zoom) and file sharing out through a scoped `FileProvider`.
- Opt-in update check from Settings against the public GitHub releases feed; a build with a version suffix follows the pre-release channel.
- Search over title, body and URL (case- and diacritic-insensitive) with type filters.
- Tags and collections management; deleting either never deletes its items.
- Android share target for `text/plain` and single/multiple files (`ACTION_SEND`,
  `ACTION_SEND_MULTIPLE`); shared files are copied into app-private storage while the grant is valid.
- Light / dark / system theme, settings, storage overview, orphan-file cleanup, empty Trash.
- Versioned ZIP export and validated import (merge or replace).
- Onboarding on first launch.

### Not implemented yet

- iOS host (the shared code is target-agnostic; only the Xcode project and iOS source set are missing).
- Link previews (setting exists but is disabled), reminders, widgets, OCR.
- Compose UI tests (behaviour is covered by `core` unit tests and manual emulator runs).
- Database migrations beyond schema v1 (no schema change has shipped yet).

## Releasing

Versions live in git tags (`v*`), never in a file. The release workflow computes the next SemVer,
builds a signed APK, tags the commit, and publishes a GitHub Release with `Tumpuk-<version>.apk`.

### From GitHub (recommended)

1. Actions → **Release** → Run workflow.
2. Pick `patch` / `minor` / `major`, or `custom` with an exact version (`0.2.0`, `0.2.0-rc1`).
3. Tick *Mark as a pre-release* for a release candidate; check *Build and test only* for a dry run.

Pushing a tag does the same:

```bash
git tag -a v0.2.0 -m "Tumpuk 0.2.0" && git push origin v0.2.0   # stable
git tag -a v0.3.0-rc1 -m "Tumpuk 0.3.0-rc1" && git push origin v0.3.0-rc1  # pre-release
```

A tag with a suffix (`-rc1`, `-beta2`) is published as a pre-release automatically and is not marked
"latest", so stable users never get an RC by accident.

### From the laptop

```bash
export TUMPUK_KEYSTORE=~/.tumpuk/tumpuk-release.jks
export TUMPUK_KEYSTORE_PASSWORD=$(cat ~/.tumpuk/keystore-password.txt)
scripts/release.sh minor                 # tests + signed APK in dist/
scripts/release.sh custom 0.2.0-rc1
```

The script refuses to reuse an existing tag and prints the `git tag` command instead of running it.

### Version numbers

`versionCode = major * 1000000 + minor * 1000 + patch`, so `0.2.0` → 2000 and `1.0.0` → 1000000.
A pre-release shares its base number (`0.2.0-rc1` → 2000); publish the final `0.2.0` only after the
RC, since Android cannot reinstall an APK with an equal or lower versionCode.

### Signing

Release builds **fail loudly** without a keystore — never a debug-signed release. The key must stay
the same forever: a different certificate breaks in-place updates. Secrets
(`TUMPUK_KEYSTORE_BASE64`, `TUMPUK_KEYSTORE_PASSWORD`, `TUMPUK_KEY_ALIAS`) are documented in
`androidApp/KEYSTORE.md`. The keystore itself is gitignored; keep an offline copy.

## Privacy

Tumpuk is designed around local storage and user control. The intended core experience does not require an account or remote service. Attachments should be stored in app-private storage, and Android sharing should use the system's scoped URI access rather than broad storage access where possible.

These are product and engineering requirements, not a claim that every protection has already been implemented. Review `PRD.md` and the implementation before relying on any security guarantee. A future cloud-sync feature would require a separate security design and explicit user opt-in.

## Contributing

Contributions will be welcome once the initial project scaffold is available.

Before proposing a change:

1. Read `PRD.md` and `AGENT.md`.
2. Check open issues and existing implementation to avoid duplicate work.
3. Keep changes focused and include tests for behavior and failure cases.
4. Update documentation when product behavior or developer workflows change.
5. Report the exact checks you ran; do not claim unexecuted tests passed.

Issue templates, contribution guidelines, and CI workflows will be added with the repository scaffold.

## License

**Proposed license: Apache License 2.0.** The project is not formally licensed until the repository includes a reviewed `LICENSE` file. Do not assume that source code or future assets are already covered by this license.

## Project links

Project repository, issue tracker, releases, and community links will be added after the canonical public repository is created.

## Acknowledgements

Tumpuk is built on the Kotlin and Compose Multiplatform ecosystem. Useful official documentation:

- [Kotlin Multiplatform](https://kotlinlang.org/docs/multiplatform.html)
- [Compose Multiplatform](https://www.jetbrains.com/compose-multiplatform/)
- [Kotlin Multiplatform project structure](https://kotlinlang.org/docs/multiplatform/multiplatform-project-recommended-structure.html)
- [Android app architecture](https://developer.android.com/topic/architecture)
- [Android offline-first architecture](https://developer.android.com/topic/architecture/data-layer/offline-first)
- [Android receive shared data](https://developer.android.com/training/sharing/receive)