package com.tumpuk.core.data.repository

import com.tumpuk.core.model.Collection
import kotlinx.coroutines.flow.Flow

interface CollectionRepository {
  fun observeAll(): Flow<List<Collection>>
  suspend fun listAll(): List<Collection>
  suspend fun findById(id: String): Collection?
  fun observeById(id: String): Flow<Collection?>
  suspend fun create(name: String, description: String? = null): Collection
  suspend fun update(id: String, name: String, description: String?)
  suspend fun delete(id: String)
  suspend fun addItem(collectionId: String, itemId: String)
  suspend fun removeItem(collectionId: String, itemId: String)
  suspend fun itemIdsIn(collectionId: String): List<String>
  suspend fun collectionIdsFor(itemId: String): List<String>

  /** Inserts a collection with its original id/timestamps (backup restore only). */
  suspend fun importCollection(collection: Collection)
}
