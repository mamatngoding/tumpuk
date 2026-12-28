# AGENT.md — Instructions for AI Coding Agents

This file defines how an AI coding agent should work in the Tumpuk repository. Follow it together with `PRD.md` and the repository's current implementation.

## 1. Mission

Build **Tumpuk**, a production-minded, local-first personal inbox for saving and organizing links, text, notes, images, and documents.

The initial product target is Android. The project uses Kotlin Multiplatform and Compose Multiplatform so core business logic and, where appropriate, UI can be shared with iOS in a later release.

The product promise is: **Save now. Organize later. Find anytime.**

## 2. Read before changing code

Before implementation or refactoring:

1. Read `PRD.md` for product scope, requirements, acceptance criteria, and open decisions.
2. Read `README.md` for project status and developer setup.
3. Inspect the actual repository, Gradle settings, source sets, CI, and existing conventions. Never assume the repository matches a proposed directory tree exactly.
4. Search for an existing implementation before creating a duplicate.
5. Check current official documentation for libraries, Gradle plugins, platform APIs, and versions when the task depends on current behavior.

If documents conflict with working code or a later approved decision, do not silently choose. Explain the conflict and propose the smallest safe resolution. The PRD is the product baseline; the code and verified build configuration are the source of truth for what currently exists.

## 3. Product invariants

These rules must not be broken without explicit approval:

- Core functionality is local-first and must not require an account or network connection.
- The local database is the source of truth for core user content.
- Saving content must not require the user to assign tags or a collection first.
- Never silently discard, overwrite, or claim to save user content when the operation failed.
- Do not add ads, trackers, telemetry, remote AI, or a backend dependency to core flows without explicit approval and privacy review.
- Do not add mandatory sign-in or cloud sync to the initial product.
- Do not claim encryption, end-to-end encryption, or security guarantees that the code does not actually provide.
- Do not add features outside the agreed scope merely because they are easy to implement.

## 4. Architecture rules

### 4.1 Boundaries

Use clear layers and unidirectional data flow:

```text
Compose UI -> UI state holder / ViewModel -> Use case -> Repository interface
                                                   -> Repository implementation
                                                       -> Database / file storage / platform adapter
```

- UI renders state and emits events; it must not query the database directly.
- Domain code must not depend on Compose, Android framework classes, SQL/Room entities, or platform storage APIs.
- Repository interfaces belong at an appropriate shared boundary; implementations belong in data/platform-specific code as required by the chosen design.
- Keep database entities and serialization/backup DTOs separate from domain models when their lifecycle or compatibility requirements differ.
- Avoid unnecessary abstraction and premature Gradle module proliferation. Prefer feature/core package boundaries first; create Gradle modules when a real build, ownership, or dependency boundary justifies them.

### 4.2 Kotlin Multiplatform boundaries

- Put genuinely shared code in `commonMain`.
- Put Android framework usage, `ContentResolver`, Android `Uri`, `Intent`, `WorkManager`, and Android-only permissions in Android-specific source sets/modules.
- Put iOS-specific APIs and native integration in iOS-specific source sets or the iOS host app.
- Do not import `android.*`, `java.*`, or platform-only libraries into `commonMain`.
- Prefer an existing KMP-compatible library or a small injected interface before introducing `expect`/`actual` declarations.
- Keep `expect`/`actual` narrow and justified. Never create a generic platform abstraction for a single call unless it meaningfully improves testability or portability.
- Follow the generated KMP template and the selected Android Gradle Plugin requirements. Do not force the repository into an outdated single-module layout. Keep app entry points separated when required by the current toolchain.

### 4.3 Concurrency and state

- Use coroutines and Flow for asynchronous work and observable data.
- Never perform disk, database, image, or network I/O on the main thread.
- Respect structured concurrency and cancellation. Avoid detached global scopes.
- Expose immutable UI state; keep mutation inside the state holder or domain operation.
- Model loading, empty, success, and failure states explicitly when relevant.
- Handle exceptions at meaningful boundaries; do not swallow errors or return fake success values.

## 5. Dependency and version policy

- Keep dependency and plugin versions centralized in `gradle/libs.versions.toml` unless the repository has an approved alternative.
- Use stable releases for production paths. Do not introduce alpha, beta, release-candidate, snapshot, or unmaintained dependencies without explicit approval and a written reason.
- Verify compatibility among Kotlin, Compose Multiplatform, Compose Compiler/plugin, Android Gradle Plugin, Gradle, database libraries, and target platforms before changing versions.
- Check official release notes and compatibility matrices. Do not guess version numbers or copy versions from old examples.
- Prefer dependencies already in the repository and the Kotlin/Android/JetBrains ecosystem when they meet requirements.
- Before adding a dependency, explain why the standard library, platform API, or current dependencies are insufficient.
- Avoid adding a library only to wrap a trivial function.
- Record major technology choices or rejected alternatives in `docs/decisions/` as ADRs.

### Database guidance

Room with Kotlin Multiplatform support is the preferred candidate in the PRD, not an unconditional mandate. Before committing to it, verify the selected stable release, platform drivers, iOS setup, schema export, migration support, and full-text search needs. If it does not meet requirements, compare SQLDelight and document the decision before implementation.

Never introduce destructive database migration fallbacks in production code. Every schema change must include a migration and a test that demonstrates preservation of existing data.

## 6. Data, files, and privacy

- Treat all shared text, URLs, metadata, imported archives, filenames, MIME types, and file contents as untrusted input.
- Use stable IDs; do not use titles or URLs as database primary keys.
- Store attachment metadata in the database and attachment bytes in app-private storage.
- Keep attachment paths under an app-controlled root. Do not trust an absolute path received from an external app.
- On Android, handle `content://` URIs through `ContentResolver`; never assume a URI is a raw filesystem path.
- Persist a shared attachment while access is valid. Handle revoked grants, missing files, unsupported MIME types, oversized data, and I/O errors explicitly.
- Request permissions only when required for a user-initiated action. Prefer the system photo/file picker and scoped URI access over broad storage permissions.
- Do not log note content, shared text, URLs containing sensitive query parameters, file data, tokens, or personal metadata.
- Do not fetch link previews automatically unless the product behavior has been approved and safe-fetching controls are implemented.
- For any URL fetch, consider private/local IP destinations, redirects, DNS rebinding, timeouts, response size, content type, and credential leakage.
- Ensure permanent item deletion also handles associated attachments safely. Include cleanup for orphan files, but never delete files based on an untrusted path.
- Backup and restore code must validate archive structure, manifest version, paths, sizes, checksums, and schema compatibility before applying changes.
- Do not overwrite live data during restore without a clear user-selected strategy and confirmation.
- Do not claim exported backups are encrypted unless encryption is implemented, tested, and documented.

## 7. UI and design system

Use the Tumpuk Material 3 Expressive design direction defined in `PRD.md`.

- Build reusable, token-driven components in the design-system area.
- Prefer semantic Material components where they fit, then customize them to create Tumpuk's identity.
- Keep color, typography, shape, spacing, and motion decisions centralized rather than scattering literals across screens.
- Support system/light/dark themes.
- Respect system font scaling and avoid fixed-height text containers that clip content.
- Provide semantics and meaningful labels for icon-only controls and content types.
- Do not communicate state by color alone.
- Provide deliberate loading, empty, offline, error, and success states.
- Keep interactions predictable and avoid decorative motion that delays capture or blocks accessibility.
- Use adaptive layouts where practical, without compromising the initial Android phone workflow.
- **One visible workflow per job.** Never make the user pick a storage detail (a "mode", a "type", a
  tag) before they can write; derive it from what they typed. Adding and editing must open the same
  screen, in the same order, with the same fields.
- **Change patterns slowly.** Once a control is where users expect it (add button bottom-right, tap a
  row to open it, save in the app bar), keep it there. New features go inside the existing shape;
  a layout reshuffle that forces relearning needs to be worth the cost. Familiar beats novel — the
  aim is that someone who has used any notes app can use this one without instruction.

## 8. Feature implementation guidance

### Capture

- Capture first; organization is optional and happens after successful persistence.
- Validate incoming payloads and map them to supported item types.
- Support Android `ACTION_SEND` and `ACTION_SEND_MULTIPLE` for explicitly supported MIME types.
- Make repeated intents and multi-item shares deterministic; do not silently create unexpected duplicates.
- Display a truthful save result.

### Search

- Search should use appropriate database indexes or full-text search rather than loading all rows into memory.
- Search active and archived items according to the documented scope.
- Keep filtering and sorting deterministic and test null/empty values.

### Organization

- Tags and collections organize items; deleting a tag or collection must not accidentally delete its items.
- An item may belong to multiple collections unless a later approved product decision changes that rule.
- Bulk operations must clearly show selected item count and handle partial failure safely.

### Backup

- Use a versioned export format independent of database implementation details.
- Include a manifest, data version, and attachment references/checksums.
- Validate before import and test malformed/corrupted input.
- Keep export/import operations cancellable and show progress where useful.

## 9. Testing requirements

Add tests at the same time as production behavior. Do not postpone all tests to a final milestone.

- **Common unit tests:** use cases, validation, item lifecycle, search/filter rules, backup mapping.
- **Repository tests:** persistence, sorting, filtering, errors, and consistency.
- **Database tests:** constraints, indexes where testable, migrations, and relationship behavior.
- **Platform tests:** Android share intents, URI permissions, file copying, and picker integration.
- **Compose UI tests:** important user journeys, semantics, empty/error states, and navigation.
- **Regression tests:** add a test for every fixed bug when practical.

Test the unhappy paths, not only the happy path: invalid payloads, empty input, duplicate share, unavailable file, revoked URI permission, storage full, database failure, cancellation, corrupt backup, and migration failure.

## 10. Build and verification workflow

Do not assume a task name or Gradle module path. First inspect the actual build:

```bash
./gradlew tasks --all
```

Then run the narrowest relevant checks and the full relevant verification where feasible. Typical checks may include Kotlin compilation, common tests, Android unit tests, lint, Android debug assembly, and iOS compilation on macOS. Confirm exact task names from the repository.

Before finishing a code task:

1. Run formatting or lint checks configured by the repository.
2. Run relevant tests.
3. Run the appropriate build task(s).
4. Review the diff for accidental generated files, secrets, debug code, and unrelated changes.
5. Update documentation when commands, architecture, behavior, or supported features change.
6. Report exactly what was run and what could not be run. Never claim a build or test passed if it was not executed successfully.

If the environment cannot build iOS (for example, a non-macOS host), state that limitation and still run the available common/Android checks.

## 11. Code quality conventions

- Use descriptive names and small, cohesive functions.
- Prefer immutable data classes and explicit types at public boundaries.
- Avoid `!!`; handle nullable data deliberately.
- Avoid broad catch blocks that conceal failure.
- Keep business rules out of composables.
- Keep composables focused on rendering and event forwarding.
- Do not add unexplained magic values; use named constants or design tokens.
- Add comments for rationale and non-obvious constraints, not for obvious syntax.
- Keep public APIs minimal and stable.
- Avoid premature optimization, but profile before making performance claims.
- Do not introduce TODOs as a substitute for required behavior. A justified TODO must include context and a trackable follow-up.

## 12. Git and change management

- Make the smallest coherent change that satisfies the task.
- Do not reformat or rewrite unrelated files.
- Do not modify Gradle wrapper, dependency versions, package IDs, signing configuration, or release workflows without a clear task requirement and compatibility verification.
- Never commit secrets, signing keys, local properties, private certificates, or personal data.
- Do not create commits, push branches, open pull requests, or publish releases unless the user explicitly asks.
- For architectural changes, add or update an ADR.
- For user-facing behavior changes, update `PRD.md`, `README.md`, and/or `docs/` as appropriate.

## 13. Definition of done

A task is done only when all applicable conditions are true:

- The implementation matches the product requirement and does not violate product invariants.
- Shared/platform boundaries are respected.
- Errors and edge cases are handled honestly.
- Tests cover the behavior and important failure cases.
- Relevant builds and checks have been run, with results reported accurately.
- Accessibility and privacy implications have been considered.
- Documentation is updated where necessary.
- The diff contains no unrelated changes, secrets, or accidental artifacts.

## 14. Required final response format

When reporting completed work, include:

1. **Implemented:** concise list of behavior and files changed.
2. **Verification:** exact commands run and pass/fail results.
3. **Limitations:** checks not run, platform constraints, or unresolved issues.
4. **Next step:** one concrete next action.

Be factual. Do not imply production readiness merely because code compiles.
