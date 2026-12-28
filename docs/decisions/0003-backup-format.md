# ADR 0003 — Backup format

**Status:** accepted · **Date:** 2026-12-27

## Context

BAK-001..003 require a versioned export independent of the database implementation, validated before
it touches live data, with an explicit conflict strategy and no silent overwrite. Open decision 7
asked whether exports are encrypted.

## Decision

A ZIP file containing:

```text
manifest.json   format name, format version, app version, exportedAt, counts, dataChecksum
data.json       BackupArchive: items, tags, collections, attachment metadata (kotlinx.serialization DTOs)
attachments/    one entry per attachment, named <attachmentId>-<sanitized fileName>
```

* DTOs (`BackupArchive`, `BackupItem`, …) are plain `@Serializable` data classes, deliberately not
  Room entities — a schema change cannot silently alter the archive format.
* `manifest.dataChecksum` is SHA-256 over a canonical, order-independent text rendering of the data
  (items/tags/collections/attachments sorted by id). Editing any field invalidates the archive.
* Import order: parse → validate manifest/version → validate every item, tag, collection,
  attachment reference and path → verify attachment sizes and SHA-256 → only then write.
* Paths are rejected unless they are normalised relative paths (no leading `/`, no `..`, no drive
  letters), so a hostile archive cannot write outside the app's attachment root.
* Conflict handling is an explicit user choice: **Merge** (skip items whose id already exists) or
  **Replace** (clear content first, then import). Cancelling changes nothing.
* Exports are **not encrypted**. The settings screen says so in plain words; encryption is deferred
  until there is a key-management design and a threat model.

## Consequences

* The same archive can be read by a future desktop companion (plain ZIP + JSON).
* Merging does not resolve conflicts field-by-field: an item with the same id is skipped, not
  updated. That is intentional — silently overwriting user edits would violate BAK-003.
* Attachment filenames inside the archive are sanitised (`safeArchiveName`) so a Windows or macOS
  unzip never fails on illegal characters.
