package com.tumpuk.core.domain

import com.tumpuk.core.data.repository.ItemRepository
import com.tumpuk.core.data.repository.TagRepository
import com.tumpuk.core.model.TimeSource

/**
 * Multi-select operations (CAP-011). Each action reports how many items it could not change so the
 * UI can show an honest partial-failure message instead of claiming everything worked.
 */
data class BulkResult(val succeeded: List<String>, val failed: List<String>) {
  val isFullSuccess: Boolean get() = failed.isEmpty()
  val total: Int get() = succeeded.size + failed.size
}

class BulkActions(
  private val items: ItemRepository,
  private val tags: TagRepository,
  private val time: TimeSource,
) {

  suspend fun setFavorite(ids: List<String>, favorite: Boolean): BulkResult =
    applyToEach(ids) { id ->
      val item = items.findById(id) ?: return@applyToEach false
      items.update(item.copy(isFavorite = favorite, updatedAt = time.nowMillis()))
    }

  suspend fun archive(ids: List<String>): BulkResult = applyToEach(ids) { id ->
    val item = items.findById(id) ?: return@applyToEach false
    items.update(item.copy(archivedAt = time.nowMillis(), updatedAt = time.nowMillis()))
  }

  suspend fun trash(ids: List<String>): BulkResult = applyToEach(ids) { id ->
    val item = items.findById(id) ?: return@applyToEach false
    items.update(item.copy(deletedAt = time.nowMillis(), updatedAt = time.nowMillis()))
  }

  suspend fun restore(ids: List<String>): BulkResult = applyToEach(ids) { id ->
    val item = items.findById(id) ?: return@applyToEach false
    items.update(item.copy(deletedAt = null, archivedAt = null, updatedAt = time.nowMillis()))
  }

  suspend fun addTag(ids: List<String>, tagId: String): BulkResult = applyToEach(ids) { id ->
    if (items.findById(id) == null) return@applyToEach false
    tags.assign(id, tagId)
    true
  }

  private suspend fun applyToEach(ids: List<String>, block: suspend (String) -> Boolean): BulkResult {
    val succeeded = mutableListOf<String>()
    val failed = mutableListOf<String>()
    for (id in ids.distinct()) {
      val ok = runCatching { block(id) }.getOrDefault(false)
      if (ok) succeeded.add(id) else failed.add(id)
    }
    return BulkResult(succeeded = succeeded, failed = failed)
  }
}
