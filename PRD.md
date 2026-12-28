# Tumpuk — Product Requirements Document

> **Document status:** Draft / implementation baseline  
> **Product status:** Pre-development  
> **Last updated:** 2026-12-27  
> **Working name:** Tumpuk (name, trademark, package ID, and store availability still need verification)

## 1. Product summary

**Tumpuk** is a local-first personal inbox for collecting useful things from anywhere: links, text, notes, images, and documents. It gives users one reliable place to save information quickly, then organize and retrieve it later.

**Product promise:** Save now. Organize later. Find anytime.

Tumpuk is not intended to become a full document editor, cloud drive, social network, or project-management suite. Its core job is to reduce the friction and fragmentation involved in keeping useful information.

### 1.1 Product decisions

| Area | Decision |
|---|---|
| Product category | Productivity / personal information organizer |
| Initial release target | Android |
| Cross-platform foundation | Kotlin Multiplatform (KMP) |
| Shared UI | Compose Multiplatform with Material 3 / Material 3 Expressive design direction |
| Future platform | iOS, after the Android experience is stable |
| Architecture | Local-first, repository-based, unidirectional data flow |
| Account requirement | No account required for core functionality |
| Network requirement | Core workflows must work offline |
| Monetization | Not defined; no ads or tracking in the initial product baseline |
| Proposed license | Apache License 2.0, pending confirmation and inclusion of a `LICENSE` file |

## 2. Problem statement

People save useful information across browsers, chat apps, screenshots, download folders, and note-taking tools. Later, they may not remember where something was saved or how to find it. Many capture workflows also ask users to choose folders, tags, or metadata before the item is safely stored.

Tumpuk addresses this by providing:

1. A fast capture path that puts the item somewhere safe first.
2. One inbox for recently saved information.
3. Lightweight organization through tags and collections.
4. Search across saved metadata and supported text content.
5. Local storage and export controls so users retain control of their data.

## 3. Product goals

### 3.1 Goals

- Make saving a supported item fast and predictable.
- Make the inbox a dependable source of truth for local user content.
- Keep core use cases functional without an internet connection.
- Make saved items discoverable through search, filters, tags, and collections.
- Handle shared files safely and avoid broad storage permissions where possible.
- Provide reliable export and restore before the first stable public release.
- Keep domain and data logic reusable across Android and iOS.
- Deliver a distinctive, accessible Material 3 Expressive experience.

### 3.2 Non-goals for the initial release

- Mandatory cloud accounts or cloud synchronization.
- Collaborative workspaces or sharing collections with other users.
- AI-generated summaries, tags, or recommendations.
- A full-featured word processor or rich-text editor.
- A browser, PDF reader, gallery, or general-purpose file manager.
- Public profiles, social feeds, comments, or messaging.
- A server-side backend required for basic operation.
- Desktop and web releases as part of the first public release.

These may be reconsidered through a separate product decision; they are not implied commitments.

## 4. Target users and jobs to be done

### 4.1 Primary audiences

- **Information collectors:** people who frequently save articles, references, and links.
- **Students and learners:** people collecting study materials and learning resources.
- **Developers and makers:** people collecting documentation, snippets, issue links, and ideas.
- **Creators and researchers:** people collecting visual inspiration, references, and source material.
- **Everyday users:** people who want a simple place for things they may need later.

### 4.2 Jobs to be done

- When I see something useful in another app, I want to save it to one inbox without interrupting what I am doing.
- When I have time later, I want to organize saved items without having to remember the folder I chose at capture time.
- When I remember only a word, source, or approximate title, I want to find the item quickly.
- When I change devices or reinstall the app, I want a clear way to export and restore my own data.
- When I am offline, I still want to browse, edit, search, and organize content already stored on my device.

## 5. Product principles

1. **Capture first:** never require tags or a collection before the initial save.
2. **Local-first:** the local database is the source of truth for core functionality.
3. **Privacy by default:** no account, advertising SDK, or analytics collection is required for the core product.
4. **Progressive complexity:** simple capture and browsing first; advanced organization stays optional.
5. **Honest states:** show whether an item is saved, pending, unavailable, or failed. Never silently discard user content.
6. **Platform-aware:** share common business logic and UI where it is sensible, but use native platform APIs for platform-specific capabilities.
7. **Accessible by design:** support system font scaling, screen readers, adequate touch targets, keyboard navigation where applicable, and meaningful contrast.

## 6. Scope and release strategy

The work is divided into milestones. A milestone is a delivery stage, not a promise of a calendar date.

### 6.1 MVP — capture and retrieval foundation

- Create a text item or note.
- Save a URL.
- Receive text and URLs through Android Sharesheet (`ACTION_SEND`).
- Display saved items in the Inbox.
- View and edit supported text content.
- Favorite, archive, restore, and move items to Trash.
- Persist data across process death and device restart.
- Basic search over item title, content, and URL metadata.
- Light, dark, and system theme options.

### 6.2 V1 organization and reliability

- Tags and collections.
- Search filters and sorting.
- Multi-select and bulk actions.
- Image and document attachments through the system picker and share flow.
- Attachment metadata and safe app-private storage.
- Export and import with validation and clear user confirmation.
- Database migrations and recovery/error states.
- Accessibility and performance hardening.

### 6.3 Post-v1 opportunities

- Richer link metadata previews.
- Optional reminders.
- Home-screen widget and quick-capture shortcuts.
- OCR and PDF text extraction.
- Desktop companion and browser extension.
- Optional encrypted synchronization, only after a separate security and product design.
- AI-assisted organization, only as an optional feature with explicit privacy controls.

## 7. Information architecture and navigation

The initial mobile navigation should remain compact:

| Destination | Responsibility |
|---|---|
| Inbox | Recently saved and active items |
| Collections | User-created groups of items |
| Search | Global search and filters |
| Settings | Appearance, storage, backup, privacy, and app information |

Additional screens are opened from these destinations:

- Quick Save / Capture sheet
- Item detail and edit
- Tag management
- Collection detail and edit
- Favorites (can initially be an Inbox filter)
- Archive
- Trash
- Export / Import

### 7.1 Capture flow

1. User selects Tumpuk from the Android Sharesheet or starts Quick Save in Tumpuk.
2. Tumpuk validates the incoming payload and determines the best supported item type.
3. Tumpuk persists the item and any accepted attachment data locally.
4. Tumpuk provides a clear saved or failed confirmation.
5. Optional organization (title, tags, collection) can happen afterward.

For file shares, the app must handle granted `content://` URIs safely and copy accepted content into app-private storage before the temporary grant can expire. Do not assume that an incoming URI maps to a filesystem path.

### 7.2 Item lifecycle

- **Active:** visible in the Inbox and eligible for search.
- **Archived:** removed from the active Inbox but retained and searchable through Archive / global search.
- **Trashed:** soft-deleted and retained until the user restores or permanently deletes it.
- **Permanently deleted:** item metadata and associated managed attachments are removed, subject to safe cleanup and backup semantics.

The UI must communicate destructive actions and provide undo where practical.

## 8. Functional requirements

Priority definitions: **P0** = necessary for the first usable MVP; **P1** = required for V1; **P2** = later opportunity.

### 8.1 Capture and item management

| ID | Priority | Requirement | Acceptance criteria |
|---|---|---|---|
| CAP-001 | P0 | Create a text item | User can enter text, save it, leave the screen, and find the item in Inbox. |
| CAP-002 | P0 | Create a note | User can add a title and body; empty notes are handled intentionally and consistently. |
| CAP-003 | P0 | Save a URL | A valid URL can be saved; title may be edited; URL is preserved exactly in a normalized, documented form. |
| CAP-004 | P0 | Receive shared text and URLs on Android | Tumpuk appears as a share target for supported MIME types and persists the payload. |
| CAP-005 | P0 | Show save result | Success and failure states are visible; a failed operation does not pretend the item was saved. |
| CAP-006 | P0 | Edit an item | Changes persist and update timestamps without creating an unintended duplicate. |
| CAP-007 | P0 | Favorite an item | Favorite state persists and can be filtered. |
| CAP-008 | P0 | Archive and restore | Items can move between active and archived states without losing their content. |
| CAP-009 | P0 | Trash and restore | Trashed items can be restored; permanent deletion requires an explicit action. |
| CAP-010 | P1 | Attach images and documents | Supported files are copied into app-private storage with metadata and recoverable error handling. |
| CAP-011 | P1 | Bulk actions | Users can select multiple items and apply supported actions with clear selection state. |

### 8.2 Organization and discovery

| ID | Priority | Requirement | Acceptance criteria |
|---|---|---|---|
| ORG-001 | P1 | Create and edit tags | Tags can be created, renamed, and assigned to multiple items. |
| ORG-002 | P1 | Create and edit collections | Collections can be created, renamed, described, and deleted without unintentionally deleting member items. |
| ORG-003 | P1 | Assign items to collections | An item can belong to multiple collections unless a later product decision explicitly changes this rule. |
| ORG-004 | P0 | Search core text fields | Search returns matching active, archived, and optionally trashed items according to the selected scope. |
| ORG-005 | P1 | Filter and sort | Users can filter by type, date, favorite, tag, and collection; sorting is deterministic. |
| ORG-006 | P2 | Duplicate detection | Potential duplicates are identified without automatically deleting or merging user data. |

### 8.3 Backup and settings

| ID | Priority | Requirement | Acceptance criteria |
|---|---|---|---|
| BAK-001 | P1 | Export user data | Export contains a versioned manifest, structured item data, and referenced attachments. |
| BAK-002 | P1 | Import and restore | Import validates archive structure and content before changing the live database. |
| BAK-003 | P1 | Conflict handling | Restore behavior is explicit (replace, merge, or cancel); no silent overwrite. |
| SET-001 | P0 | Theme selection | System, light, and dark modes are available. |
| SET-002 | P1 | Storage information | User can see approximate managed attachment storage and access cleanup controls. |
| SET-003 | P1 | Privacy information | Settings explain what is stored locally and what, if anything, leaves the device. |

## 9. Data model baseline

The following is a conceptual schema. Exact SQL types, indexes, foreign keys, and migration strategy are implementation decisions.

### 9.1 Entities

**Item**

- `id` — stable unique identifier.
- `type` — `LINK`, `NOTE`, `TEXT`, `IMAGE`, or `FILE` (extend deliberately; do not store arbitrary unvalidated strings).
- `title` — user-visible title; may be empty only where the UI supports it.
- `content` — optional text body or extracted text.
- `url` — optional original URL.
- `isFavorite` — boolean.
- `createdAt`, `updatedAt` — timestamps with documented timezone/clock semantics.
- `archivedAt`, `deletedAt` — nullable lifecycle timestamps.
- Optional future metadata must be added with migrations and documented semantics.

**Attachment**

- `id`, `itemId`, `fileName`, `mimeType`, `localPath`, `sizeBytes`, `checksum`, `createdAt`.
- Store files outside the relational database; keep metadata and references in the database.
- `localPath` is an app-managed relative identifier, not an arbitrary absolute path supplied by external content.

**Tag**

- `id`, `name`, optional `color`, `createdAt`, `updatedAt`.

**ItemTag**

- `itemId`, `tagId` composite relationship with appropriate uniqueness and deletion rules.

**Collection**

- `id`, `name`, optional `description`, `createdAt`, `updatedAt`.

**CollectionItem**

- `collectionId`, `itemId`, ordering metadata if manual ordering is implemented.

### 9.2 Data constraints

- Use stable IDs; do not rely on display titles or URLs as primary keys.
- Add indexes for common filters and relationships.
- Use a full-text search index only for fields and platform targets that the selected database implementation supports reliably.
- Keep attachment paths inside the app-controlled storage root.
- Define and test cascade behavior before enabling permanent deletion.
- Every schema change requires a migration and migration test; destructive fallback migrations are not acceptable for production data.

## 10. Technical architecture

### 10.1 Architecture principles

- Layered architecture with clear boundaries and unidirectional data flow.
- UI renders immutable state and emits user events.
- ViewModels or platform-appropriate state holders orchestrate UI state and use cases.
- Domain logic depends on repository interfaces, not database or platform implementations.
- Repositories are the boundary for reading and writing application data.
- Local storage is the source of truth for core workflows.
- Platform integrations are isolated behind interfaces/adapters.
- Avoid premature micro-modules; modularize when ownership, dependency boundaries, or build performance justify it.

### 10.2 Proposed source layout

The exact Gradle module layout must follow the KMP template and Android Gradle Plugin requirements selected when the project is scaffolded. Do not assume a single `composeApp` application module is valid for every plugin generation. A likely initial organization is:

```text
.
├── androidApp/              # Android application entry point and manifest
├── composeApp/              # Shared Compose UI and common application wiring
│   └── src/
│       ├── commonMain/
│       ├── commonTest/
│       ├── androidMain/     # Only if required by the chosen template
│       └── iosMain/
├── iosApp/                  # Xcode project / iOS host
├── gradle/
│   └── libs.versions.toml
├── docs/
├── .github/
├── AGENT.md
├── PRD.md
└── README.md
```

Within shared code, group by feature and core capability, for example:

```text
commonMain/kotlin/<verified-package>/
├── app/
├── core/
│   ├── database/
│   ├── data/
│   ├── domain/
│   ├── model/
│   ├── storage/
│   ├── settings/
│   └── designsystem/
└── feature/
    ├── inbox/
    ├── capture/
    ├── search/
    ├── collections/
    ├── itemdetail/
    └── settings/
```

### 10.3 Technology choices

| Concern | Preferred direction | Guardrail |
|---|---|---|
| Language | Kotlin | Use the Kotlin version compatible with the selected KMP and Compose plugins. |
| Shared UI | Compose Multiplatform | Android and iOS are the intended UI targets; verify platform support for every API used. |
| Design | Material 3 with an expressive custom system | Do not treat default component styling as the complete product design. |
| Database | Room with KMP support is the preferred candidate | Verify the selected stable release, platform drivers, migration behavior, and FTS support before adoption. If unsuitable, document an ADR comparing SQLDelight. |
| Preferences | DataStore or another verified KMP-compatible preference store | Keep settings separate from relational content data. |
| Async | Kotlin Coroutines and Flow | Respect cancellation and lifecycle; no blocking I/O on the main thread. |
| Navigation | A currently supported Compose Multiplatform-compatible navigation library | Verify API stability and compatibility before pinning. |
| Serialization | Kotlinx Serialization | Use explicit, versioned backup DTOs; do not serialize database entities as a long-term public format. |
| Networking | Ktor only for explicitly networked optional metadata | Core flows must not depend on network access. |
| Images | A maintained KMP-compatible image library, such as Coil 3 where supported | Confirm target and version compatibility. |
| Android background work | WorkManager for tasks that require durable Android background execution | Keep Android-specific scheduling out of common code. |
| Testing | Kotlin test, database tests, Compose UI tests, Android instrumented tests | Test common behavior and platform-specific integrations separately. |

Dependency versions are intentionally not hard-coded in this PRD. The implementation must use stable, mutually compatible releases, centralize versions in `gradle/libs.versions.toml`, and record meaningful version decisions in an ADR or project documentation.

## 11. Non-functional requirements

### 11.1 Reliability

- Saved content must survive normal app restarts and process death.
- Save operations must be atomic from the user's perspective.
- Database migrations must preserve existing user data.
- File/database consistency must be handled, including cleanup of orphaned attachment files.
- Failures must be visible and recoverable where possible.

### 11.2 Performance

- Scrolling and typing must not be blocked by database, file, or network operations.
- Use pagination or lazy loading for large lists where appropriate.
- Search must use indexes and avoid loading all attachments into memory.
- Image thumbnails should be generated or loaded without blocking the main thread.
- Establish measurable performance budgets during implementation profiling rather than inventing unsupported numbers in advance.

### 11.3 Offline behavior

The following must work without network access: create, edit, browse, search, favorite, tag, organize, archive, trash, restore, and view locally available attachments. Optional link previews may be unavailable offline and must not prevent saving or opening the original URL.

### 11.4 Accessibility and localization

- Support system font scaling without clipping core actions.
- Provide semantics and meaningful labels for interactive controls and item types.
- Ensure touch targets and contrast meet relevant platform guidance.
- Do not communicate state through color alone.
- Keep user-visible strings ready for localization; English may be the initial source language.

### 11.5 Compatibility

- Initial development and release focus: Android.
- Keep common code compatible with intended iOS targets.
- Minimum Android API level and supported iOS deployment target must be selected and documented during project setup after checking dependency and device support.
- Platform-specific functionality must have a documented implementation or an explicit unsupported state on each target.

## 12. Privacy and security requirements

- No account is required for local core functionality.
- Do not add analytics, ads, trackers, or crash-reporting SDKs without explicit product approval and clear disclosure.
- Request only permissions needed for a specific user action; prefer system pickers and URI grants over broad storage access.
- Validate imported archives, filenames, MIME types, sizes, and checksums.
- Treat incoming content, URLs, metadata, and file names as untrusted input.
- Keep managed attachments in app-private storage.
- Do not automatically fetch remote URLs when receiving shared content unless the user has opted in or a clearly documented product behavior allows it.
- Link-preview fetching must consider redirect limits, private/local network destinations, oversized responses, timeouts, and unsafe content.
- Never log note bodies, file contents, authentication tokens, or other user content.
- Explain backup contents and destination before export.
- Restore must validate the backup before modifying live data.
- A future encryption feature requires a separate threat model and key-management design; do not claim end-to-end encryption until it is implemented and independently reviewed.

## 13. UX and design requirements

### 13.1 Visual direction

- Material 3 Expressive-inspired hierarchy, shapes, motion, and adaptive layouts.
- A recognizable Tumpuk identity rather than unmodified default Material screens.
- Warm neutral surfaces with a distinctive primary color; exact palette and typography are established in the design system.
- Rounded cards and clear content grouping, without excessive containers or visual noise.
- Distinct, readable visual treatment for links, notes, text, images, and files.
- Light, dark, and system theme support.

### 13.2 Interaction requirements

- Capture actions must be easy to reach.
- The user must be able to complete a basic save with minimal required fields.
- Use undo or confirmation for destructive operations as appropriate.
- Empty states should teach the next useful action, not merely show an empty illustration.
- Loading, error, offline, empty, and success states must be designed intentionally.
- Respect platform navigation and back gestures.

## 14. Success measures

Because the initial product is privacy-first, success should not depend on collecting personal content or invasive analytics.

Initial validation can use opt-in testing and anonymized, aggregate feedback. Useful measures include:

- Percentage of test participants who can save a shared link without assistance.
- Percentage who can find a previously saved item using search.
- Successful export and restore test rate.
- Crash-free test sessions during opt-in testing.
- Qualitative reports of capture speed, clarity, and trust.
- Number and severity of data-loss or attachment-handling defects (target: zero known critical defects at release).

Any telemetry proposal must be separately reviewed for necessity, consent, minimization, retention, and documentation.

## 15. Release acceptance checklist

A public V1 release is not ready until:

- [ ] All P0 and committed P1 requirements are implemented and tested.
- [ ] Core flows work offline.
- [ ] Android share handling is tested with text, URL, single file, multiple files where supported, malformed input, and revoked/unavailable URI grants.
- [ ] Data persists across restart and process death.
- [ ] Database migrations are tested from previous released schemas.
- [ ] Export and restore are tested with empty, typical, large, malformed, and partially corrupted archives.
- [ ] Attachment deletion and orphan cleanup are verified.
- [ ] TalkBack, font scaling, contrast, and touch targets are reviewed.
- [ ] No known critical or high-severity data-loss/security defect remains open.
- [ ] Privacy, backup, and permissions documentation is accurate.
- [ ] Release build and CI checks pass on supported environments.
- [ ] Store listing, app identity, package ID, license, and third-party notices are confirmed.

## 16. Open decisions

The following decisions must be confirmed during implementation. Do not silently invent answers:

1. Final Android `applicationId` / namespace and iOS bundle identifier.
2. Minimum supported Android API level and iOS deployment target.
3. Final app name availability, icon, brand palette, and typography.
4. Exact stable versions of Kotlin, Gradle, Android Gradle Plugin, Compose Multiplatform, Material 3, database, and supporting libraries.
5. Whether Room KMP is the best fit after validating stable releases and required platform behavior, or whether SQLDelight is preferable.
6. Maximum accepted attachment size and supported MIME types for V1.
7. Whether exported backups are encrypted by default, optional-password encrypted, or unencrypted with explicit warning.
8. Whether Trash has a retention period or remains until manually emptied.
9. Whether link previews are automatic, manual, or disabled by default.
10. Final license choice and whether any assets or fonts require separate licensing.

Any decision that affects user data, privacy, compatibility, architecture, or public APIs should be recorded in `docs/decisions/` as an Architecture Decision Record (ADR).

## 17. Reference documentation

- [Kotlin Multiplatform project structure](https://kotlinlang.org/docs/multiplatform/multiplatform-project-recommended-structure.html)
- [Kotlin Multiplatform source sets](https://kotlinlang.org/docs/multiplatform/multiplatform-discover-project.html)
- [Compose Multiplatform FAQ and platform stability](https://kotlinlang.org/docs/multiplatform/faq.html)
- [Compose Multiplatform navigation](https://kotlinlang.org/docs/multiplatform/compose-navigation.html)
- [Android Developers — Kotlin Multiplatform setup](https://developer.android.com/kotlin/multiplatform/setup)
- [Android Developers — App architecture](https://developer.android.com/topic/architecture)
- [Android Developers — Offline-first architecture](https://developer.android.com/topic/architecture/data-layer/offline-first)
- [Android Developers — Receive simple data from other apps](https://developer.android.com/training/sharing/receive)
- [Android Developers — Room](https://developer.android.com/training/data-storage/room)
