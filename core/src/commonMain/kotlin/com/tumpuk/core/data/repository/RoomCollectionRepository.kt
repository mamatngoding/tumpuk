package com.tumpuk.core.data.repository

import com.tumpuk.core.data.database.CollectionEntity
import com.tumpuk.core.data.database.CollectionItemEntity
import com.tumpuk.core.data.database.TumpukDatabase
import com.tumpuk.core.model.Collection
import com.tumpuk.core.model.IdGenerator
import com.tumpuk.core.model.TimeSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

class RoomCollectionRepository(
  private val database: TumpukDatabase,
  private val ids: IdGenerator,
  private val time: TimeSource,
) : CollectionRepository {

  private val dao = database.collectionDao()

  override fun observeAll(): Flow<List<Collection>> =
    combine(dao.observeAll(), dao.observeCounts()) { collections, counts ->
      val countByCollection = counts.associate { it.collectionId to it.itemCount }
      collections.map { it.toModel(countByCollection[it.id] ?: 0) }
    }

  override suspend fun listAll(): List<Collection> {
    val counts = dao.snapshotCounts()
    return dao.listAll().map { it.toModel(counts[it.id] ?: 0) }
  }

  override suspend fun findById(id: String): Collection? = dao.findById(id)?.toModel(0)

  override fun observeById(id: String): Flow<Collection?> =
    dao.observeById(id).map { it?.toModel(0) }

  override suspend fun create(name: String, description: String?): Collection {
    val clean = name.trim()
    require(clean.isNotEmpty()) { "Collection name must not be blank" }
    val now = time.nowMillis()
    val collection = Collection(
      id = ids.newId(),
      name = clean,
      description = description?.trim()?.takeIf { it.isNotEmpty() },
      createdAt = now,
      updatedAt = now,
    )
    dao.insert(collection.toEntity())
    return collection
  }

  override suspend fun update(id: String, name: String, description: String?) {
    val clean = name.trim()
    require(clean.isNotEmpty()) { "Collection name must not be blank" }
    val existing = dao.findById(id) ?: return
    dao.update(
      existing.copy(
        name = clean,
        description = description?.trim()?.takeIf { it.isNotEmpty() },
        updatedAt = time.nowMillis(),
      ),
    )
  }

  override suspend fun delete(id: String) {
    // Items survive: only the join rows cascade away.
    dao.deleteById(id)
  }

  override suspend fun addItem(collectionId: String, itemId: String) {
    dao.insertItem(CollectionItemEntity(collectionId = collectionId, itemId = itemId, addedAt = time.nowMillis()))
  }

  override suspend fun removeItem(collectionId: String, itemId: String) {
    dao.deleteItem(collectionId, itemId)
  }

  override suspend fun itemIdsIn(collectionId: String): List<String> =
    dao.itemsIn(collectionId).map { it.itemId }

  override suspend fun collectionIdsFor(itemId: String): List<String> =
    dao.collectionsForItem(itemId).map { it.collectionId }

  override suspend fun importCollection(collection: Collection) {
    dao.insert(collection.toEntity())
  }
}

internal suspend fun com.tumpuk.core.data.database.CollectionDao.snapshotCounts(): Map<String, Int> =
  countsSnapshot().associate { it.collectionId to it.itemCount }

internal fun Collection.toEntity(): CollectionEntity = CollectionEntity(
  id = id,
  name = name,
  description = description,
  createdAt = createdAt,
  updatedAt = updatedAt,
)

internal fun CollectionEntity.toModel(itemCount: Int): Collection = Collection(
  id = id,
  name = name,
  description = description,
  createdAt = createdAt,
  updatedAt = updatedAt,
  itemCount = itemCount,
)
