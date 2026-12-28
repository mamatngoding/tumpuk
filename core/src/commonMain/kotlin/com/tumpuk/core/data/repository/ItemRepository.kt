package com.tumpuk.core.data.repository

import com.tumpuk.core.model.Attachment
import com.tumpuk.core.model.Item
import com.tumpuk.core.model.ItemQuery
import kotlinx.coroutines.flow.Flow

/**
 * The single read/write boundary for saved items (AGENT.md 4.1). Domain code depends on this
 * interface only — never on Room.
 */
interface ItemRepository {
  fun observe(query: ItemQuery): Flow<List<Item>>
  suspend fun list(query: ItemQuery): List<Item>
  fun observeById(id: String): Flow<Item?>
  suspend fun findById(id: String): Item?
  suspend fun insert(item: Item): Boolean
  suspend fun update(item: Item): Boolean
  suspend fun deletePermanently(ids: List<String>)
  suspend fun findByContentHash(hash: String): Item?
  suspend fun listTrashed(): List<Item>
  suspend fun count(): Int
  suspend fun attachmentsFor(itemId: String): List<Attachment>
}
