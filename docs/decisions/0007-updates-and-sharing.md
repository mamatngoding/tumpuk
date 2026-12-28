# ADR 0007 — Update check, image viewer, and file sharing

**Status:** accepted · **Date:** 2026-12-28

## Context

Three gaps were left after the attachments work: an installed build had no way to learn that a newer
release exists, an image attachment could not be viewed beyond a 48 dp thumbnail, and a file could
come into Tumpuk but never leave it. All three touch the outside world, which conflicts with the
app's "on-device only" promise (PRD 1, 8.6): Tumpuk has no account and no analytics, so nothing may
happen in the background.

## Decisions

### Update check

* **Opt-in only.** The Settings row is the single trigger; there is no periodic or startup check.
  `INTERNET` is declared because of this one call, and the Privacy card still says so honestly.
* **The list endpoint, not `/releases/latest`.** GitHub's "latest" *excludes pre-releases*, so a
  repository whose newest release is an RC answers `404`. The first implementation used `/latest`
  and a device test looked like a network failure. The app now fetches
  `/releases?per_page=10` and the parser filters drafts and pre-releases itself.
* **Channel by version string.** A build whose version contains a suffix (`0.1.0-rc1`) is on the
  pre-release channel and may be told about RCs; a plain install (`0.1.0`) is not, so stable users
  are never nagged about a candidate.
* **Pure parser.** `UpdateCheckParser` maps JSON to `UpdateCheck` (Available / UpToDate / Failed)
  with no I/O, so the rules are unit-tested. Anything unparsable is `Failed` or `UpToDate` — never a
  crash and never a phantom update. `0.1.0-debug` parses as `0.1.0`, so a local dev build outranks an
  RC of the same version.
* The UI only reports and links out ("Open release" / "Download APK"). It does not download or
  install: an unattended self-update needs `REQUEST_INSTALL_PACKAGES` and a signed handoff, which is
  not worth the permission for a personal app.

### Image viewer

* A full-screen route (`Routes.VIEWER`) opened by tapping a thumbnail. Pinch/double-tap zoom and pan,
  with chrome that can be hidden by tapping.
* The bitmap comes from the same `PlatformActions.loadImagePreview` used for thumbnails (~512 px
  downsample). A dedicated full-resolution decode would risk OOM on low-end devices for a preview
  that already answers "did it save correctly".
* Route arguments are base64url-encoded, because an app-relative path contains `/` and a file name
  may contain `?`, `&` or non-ASCII.

### Sharing files out

* `FileProvider` with a single exposed path (`attachments/`), `exported=false`, and a temporary
  read grant per intent. No storage permission, no `file://` URI, and the database/preferences stay
  unreachable from other apps.
* The viewer exposes both `Share` (`ACTION_SEND`) and `Open` (`ACTION_VIEW`); failures to find a
  handler are swallowed rather than crashing (there is nothing useful to tell the user).

## Consequences

* `PlatformActions` grew three members (`fetchLatestRelease`, `shareFile`, `openFile`), all with
  no-op defaults so other hosts and tests keep compiling.
* Live network behaviour is covered by `LiveReleaseFeedTest`, which only runs with
  `-Dtumpuk.live=true` (wired through `core/build.gradle.kts`); CI stays offline-safe.
* Debug builds use `applicationIdSuffix = ".debug"`, so a debug install is `com.tumpuk.app.debug`
  and can coexist with a release. Testing scripts must use that id.
* Still missing: in-app download/install, link previews (the toggle is labelled a future feature),
  and any sync.
