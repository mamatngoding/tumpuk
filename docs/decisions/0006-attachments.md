# ADR 0006 — Attachments from inside the app

**Status:** accepted · **Date:** 2026-12-28

## Context

Until now a file could only reach Tumpuk through the Android share sheet (`ACTION_SEND` with
`EXTRA_STREAM`). PRD 6.4 also wants files added to an item from inside the app, and the editor had
no way to do it. Two constraints shaped the design:

* the editor can hold files **before the item exists** (a new note is not saved yet),
* a file that is picked but never attached must not stay in managed storage as an orphan.

## Decision

* `ItemAttachments` (core) owns the workflow in two steps:
  * `stage(drafts)` — copies each picked file into managed storage, rejects empty/oversized/unreadable
    files with a reason (never silently), and returns `Attachment` rows that carry a placeholder
    `itemId`.
  * `attach(itemId, staged)` — links those rows to a saved item (keeping existing attachments),
    re-derives the item type, and deletes the staged files if the item is gone or the write fails.
  * `remove(itemId, attachmentId)` — detaches and deletes the file.
  * `discard(staged)` — deletes files staged by an editor session that was closed without saving.
* The editor (`NoteEditorViewModel`) keeps `attachments` (already saved) and `stagedAttachments`
  (picked, not linked yet) separately. On save of a new note the staged rows are attached right
  after the capture use case returns the new id. Closing the editor — X button **or** system back,
  via `BackHandler` — discards staged files.
* Platform picking is a `PlatformActions.pickFiles()` hook. Android implements it with
  `ActivityResultContracts.OpenMultipleDocuments()`, reads `DISPLAY_NAME`/`SIZE` from the provider,
  and returns `AttachmentDraft`s carrying the `content://` URI; the domain copies while the grant is
  valid.
* Size limit is enforced twice: before the copy when the provider reports a size, and after the copy
  against the real byte count (25 MB default, shared with `AppContainer.maxAttachmentBytes`).
* Attachments do **not** change what an item is when it already has text or a link: a note with a
  screenshot stays a `NOTE`. Only an item whose whole content is attachments becomes `IMAGE`/`FILE`.

## Consequences

* `ItemType.derive` now ranks content: text or url → NOTE/LINK, otherwise attachments → IMAGE/FILE.
  `SingleEditorCaptureTest` and `ItemAttachmentsTest` pin this.
* Removing the last attachment deletes the file and leaves the item as a plain note (never deletes
  the item).
* Staged files live under `attachments/staging/` with the same canonical naming as saved ones
  (`AndroidAttachmentStore.importFile` produces `staged-<ts>.<ext>`; the row stores the real path).
* No new permission: the picker grants per-URI read access only.
* Not covered yet: previewing an image inline (the editor lists name, MIME type and size only), and
  sharing an attachment back out.
