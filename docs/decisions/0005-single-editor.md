# ADR 0005 — One editor, no user-chosen type

**Status:** accepted · **Date:** 2026-12-27 · supersedes the "Quick Save sheet with three modes" flow

## Context

The first build had a bottom-sheet capture flow with three modes (Text / Link / Note) and a separate
read-only detail screen with its own edit form. Testing it on a device produced three complaints:

1. Opening the sheet asked "Text or Note?" — a storage detail, not a decision the user cares about.
2. The sheet was a small dashboard with three chips, while the edit form for the very same item had
   all fields at once, so the two screens disagreed about what an item is.
3. A fourth "wizard" idea (add → pick type → fill) was considered and rejected: it adds a step
   before the user can write anything.

The product principle behind this: people are lazy about adapting. Controls that already follow the
pattern of every other notes/todo app (add button bottom-right, tap a row to open it, save in the app
bar) should stay exactly there, and new capability should fit inside that shape rather than
reshuffle it.

## Decision

* **One screen, one form, one order: Title → Link (optional) → Text.** It is full screen, opened by
  the add button, and also used to edit an existing item (prefilled). There is no mode selector and
  no separate detail screen.
* **The stored `ItemType` is derived, never chosen.** `ItemType.derive(url, text, attachments)`:
  * attachment image → `IMAGE`, other attachment → `FILE`,
  * link with no text → `LINK`,
  * everything else → `NOTE`.
  Editing an item re-derives the type (a note emptied of text but given a link becomes a `LINK` and
  vice versa); the row id never changes.
* **The link field starts collapsed** behind "Add link (optional)" so a plain note opens as a
  two-field form; once revealed it stays, with "Remove link" to clear it.
* **`ItemType.TEXT` is legacy.** Nothing writes it; rows created before this change still resolve and
  display as notes. No schema migration was needed because the column is a plain string.
* Tags stay behind an optional expander, and collections/lifecycle actions only appear for an
  already-saved item (there is nothing to archive before it exists).
* The old capture sheet, `CaptureMode`, and the separate detail screen were deleted rather than kept
  alongside.

## Consequences

* `CapturePayload.TextCapture` is gone; text shared from another app becomes a
  `NoteCapture(title = subject, body = text)`. A shared blob that is exactly one URL is still
  classified as a link by the share reader.
* Share-intake failures now say "not supported, nothing was saved" instead of fabricating an empty
  capture.
* The editor is the only place that writes user text, so validation (non-empty, valid URL) lives in
  one view model (`NoteEditorViewModel`) plus the use cases underneath.
* Pinned by `SingleEditorCaptureTest` (derivation rules, empty-form rejection, type change on edit).
