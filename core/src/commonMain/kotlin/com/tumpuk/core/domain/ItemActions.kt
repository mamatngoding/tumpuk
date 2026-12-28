package com.tumpuk.core.domain

import com.tumpuk.core.data.repository.ItemRepository
import com.tumpuk.core.model.Item
import com.tumpuk.core.model.ItemType
import com.tumpuk.core.model.TimeSource
import com.tumpuk.core.model.UrlNormalizer

/**
 * Item lifecycle operations (CAP-006…CAP-009). Every mutation goes through the repository and
 * bumps `updatedAt`; nothing here can drop content silently.
 */
class ItemActions(
  private val items: ItemRepository,
  private val time: TimeSource,
) {

  suspend fun setFavorite(id: String, favorite: Boolean): Boolean =
    mutate(id) { it.copy(isFavorite = favorite) }

  suspend fun archive(id: String): Boolean =
    mutate(id) { it.copy(archivedAt = time.nowMillis(), deletedAt = null) }

  suspend fun unarchive(id: String): Boolean =
    mutate(id) { it.copy(archivedAt = null) }

  /** Moves an item to Trash. Content and attachments are retained until permanent deletion. */
  suspend fun trash(id: String): Boolean =
    mutate(id) { it.copy(deletedAt = time.nowMillis()) }

  suspend fun restore(id: String): Boolean =
    mutate(id) { it.copy(deletedAt = null, archivedAt = null) }

  suspend fun updateContent(id: String, title: String, content: String?, url: String?): Boolean {
    val normalizedUrl = url?.trim()?.takeIf { it.isNotEmpty() }?.let {
      UrlNormalizer.normalizeOrNull(it) ?: return false
    }
    val cleanTitle = title.trim()
    val cleanContent = content?.trim()?.takeIf { value -> value.isNotEmpty() }
    if (cleanTitle.isEmpty() && cleanContent == null && normalizedUrl == null) return false
    return mutate(id) { current ->
      // Keep the same row id and type family: only an item that is *only* a link becomes LINK.
      val derived = when {
        current.attachments.isNotEmpty() -> current.type
        normalizedUrl != null && cleanContent == null -> ItemType.LINK
        else -> ItemType.NOTE
      }
      current.copy(
        type = derived,
        title = cleanTitle.ifEmpty { normalizedUrl.orEmpty() },
        content = cleanContent,
        url = normalizedUrl,
      )
    }
  }

  private suspend fun mutate(id: String, transform: (Item) -> Item): Boolean {
    val current = items.findById(id) ?: return false
    val updated = transform(current).copy(updatedAt = time.nowMillis())
    return items.update(updated)
  }
}
