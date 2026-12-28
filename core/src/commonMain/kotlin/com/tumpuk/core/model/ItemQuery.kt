package com.tumpuk.core.model

enum class SortOrder { NEWEST_FIRST, OLDEST_FIRST, TITLE_ASCENDING, TITLE_DESCENDING }

/** The lifecycle bucket a list or search is scoped to. Trash is opt-in (ORG-004). */
enum class ItemScope { ACTIVE, ARCHIVED, TRASHED, ALL }

/**
 * Declarative query for inbox lists and search. Every filter is optional so the common case —
 * "everything active, newest first" — needs no ceremony.
 */
data class ItemQuery(
  val text: String? = null,
  val scope: ItemScope = ItemScope.ACTIVE,
  val types: Set<ItemType> = emptySet(),
  val favoriteOnly: Boolean = false,
  val tagIds: Set<String> = emptySet(),
  val collectionIds: Set<String> = emptySet(),
  val sort: SortOrder = SortOrder.NEWEST_FIRST,
  val limit: Int? = null,
  val offset: Int = 0,
) {
  val normalizedText: String? get() = text?.trim()?.takeIf { it.isNotEmpty() }
  val hasTextSearch: Boolean get() = normalizedText != null
  val isFiltered: Boolean
    get() = favoriteOnly || types.isNotEmpty() || tagIds.isNotEmpty() || collectionIds.isNotEmpty()

  companion object {
    fun inbox() = ItemQuery()
    fun archived() = ItemQuery(scope = ItemScope.ARCHIVED)
    fun trash() = ItemQuery(scope = ItemScope.TRASHED)
    fun favorites() = ItemQuery(favoriteOnly = true)
  }
}
