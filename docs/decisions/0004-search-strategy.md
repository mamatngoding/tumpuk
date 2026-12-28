# ADR 0004 — Search strategy

**Status:** accepted · **Date:** 2026-12-27

## Context

ORG-004 requires search over title, text and URL metadata; ORG-005 requires deterministic filtering
and sorting; AGENT.md section 8 forbids "load all rows into memory and filter in Kotlin". The PRD
suggests FTS where the database supports it reliably.

## Decision

An indexed `searchText` column on `item`, filled at write time with the case- and
diacritic-folded concatenation of `title`, `content` and `url` (`SearchText.fold`), queried with
`LIKE '%term%' ESCAPE '\'` against that column. All other filters (type, favorite, tag, collection,
lifecycle scope) and the `ORDER BY` are compiled into the same single SQL statement by
`QueryBuilder`, executed through Room's `@RawQuery`.

Why not FTS5 today:

* Room 2.7's KMP FTS support needs `@Fts4` entities and a separate virtual table + triggers to stay
  in sync; the trigger SQL is not expressible in KMP migrations the same way on every target.
* FTS5 tokenises words, so a prefix/substring search ("kotl" finding "kotlinlang") behaves
  differently from what users expect in a personal inbox; `LIKE` on a folded column matches
  substrings predictably.
* The dataset is a personal inbox (thousands, not millions of rows), and the folded column is
  indexed, so the scan stays cheap.

## Consequences

* Search is accent-insensitive and case-insensitive on every platform without ICU.
* Writes pay a small cost to recompute `searchText` — O(payload), only on insert/update.
* If the inbox grows past what `LIKE` handles comfortably, the migration path is an FTS5 virtual
  table fed by a trigger plus a migration that backfills `searchText`; `QueryBuilder` is the single
  place to change.
* `%` and `_` typed by the user are escaped, so "100%" matches literally (covered by a test).
