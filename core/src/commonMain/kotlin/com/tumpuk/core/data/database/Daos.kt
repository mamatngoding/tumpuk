package com.tumpuk.core.data.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RawQuery
import androidx.room.RoomRawQuery
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ItemDao {

  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insert(item: ItemEntity)

  @Update
  suspend fun update(item: ItemEntity)

  @Query("SELECT * FROM item WHERE id = :id")
  suspend fun findById(id: String): ItemEntity?

  @Query("SELECT * FROM item WHERE id = :id")
  fun observeById(id: String): Flow<ItemEntity?>

  @Query("SELECT * FROM item WHERE contentHash = :hash AND deletedAt IS NULL ORDER BY createdAt ASC LIMIT 1")
  suspend fun findByContentHash(hash: String): ItemEntity?

  @Query("DELETE FROM item WHERE id = :id")
  suspend fun deleteById(id: String)

  @Query("UPDATE item SET deletedAt = :deletedAt, updatedAt = :updatedAt WHERE id IN (:ids)")
  suspend fun setDeletedAt(ids: List<String>, deletedAt: Long?, updatedAt: Long)

  @Query("UPDATE item SET archivedAt = :archivedAt, updatedAt = :updatedAt WHERE id IN (:ids)")
  suspend fun setArchivedAt(ids: List<String>, archivedAt: Long?, updatedAt: Long)

  @Query("UPDATE item SET favorite = :favorite, updatedAt = :updatedAt WHERE id IN (:ids)")
  suspend fun setFavorite(ids: List<String>, favorite: Boolean, updatedAt: Long)

  @Query("SELECT * FROM item WHERE deletedAt IS NOT NULL")
  suspend fun listTrashed(): List<ItemEntity>

  @Query("SELECT * FROM item")
  suspend fun listAll(): List<ItemEntity>

  @Query("SELECT COUNT(*) FROM item")
  suspend fun count(): Int

  @Query("SELECT id FROM item WHERE deletedAt IS NOT NULL AND deletedAt < :cutoff")
  suspend fun idsTrashedBefore(cutoff: Long): List<String>

  @RawQuery(
    observedEntities = [
      ItemEntity::class,
      ItemTagEntity::class,
      TagEntity::class,
      CollectionItemEntity::class,
      CollectionEntity::class,
      AttachmentEntity::class,
    ],
  )
  fun observeByQuery(query: RoomRawQuery): Flow<List<ItemEntity>>

  @RawQuery(observedEntities = [ItemEntity::class, ItemTagEntity::class, CollectionItemEntity::class])
  suspend fun listByQuery(query: RoomRawQuery): List<ItemEntity>
}

@Dao
interface AttachmentDao {

  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insertAll(attachments: List<AttachmentEntity>)

  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insert(attachment: AttachmentEntity)

  @Query("SELECT * FROM attachment WHERE itemId = :itemId ORDER BY createdAt ASC")
  suspend fun forItem(itemId: String): List<AttachmentEntity>

  @Query("SELECT * FROM attachment WHERE itemId IN (:itemIds) ORDER BY createdAt ASC")
  suspend fun forItems(itemIds: List<String>): List<AttachmentEntity>

  @Query("SELECT * FROM attachment WHERE id = :id")
  suspend fun findById(id: String): AttachmentEntity?

  @Query("DELETE FROM attachment WHERE id = :id")
  suspend fun deleteById(id: String)

  @Query("DELETE FROM attachment WHERE itemId = :itemId")
  suspend fun deleteForItem(itemId: String)

  @Query("SELECT * FROM attachment")
  suspend fun listAll(): List<AttachmentEntity>

  @Query("SELECT COALESCE(SUM(sizeBytes), 0) FROM attachment")
  fun observeTotalBytes(): Flow<Long>

  @Query("SELECT COALESCE(SUM(sizeBytes), 0) FROM attachment")
  suspend fun totalBytes(): Long
}

@Dao
interface TagDao {

  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insert(tag: TagEntity)

  @Update
  suspend fun update(tag: TagEntity)

  @Query("SELECT * FROM tag ORDER BY nameNormalized ASC")
  fun observeAll(): Flow<List<TagEntity>>

  @Query("SELECT * FROM tag ORDER BY nameNormalized ASC")
  suspend fun listAll(): List<TagEntity>

  @Query("SELECT * FROM tag WHERE id = :id")
  suspend fun findById(id: String): TagEntity?

  @Query("SELECT * FROM tag WHERE nameNormalized = :normalized")
  suspend fun findByNormalizedName(normalized: String): TagEntity?

  @Query("DELETE FROM tag WHERE id = :id")
  suspend fun deleteById(id: String)

  @Query("SELECT tagId, COUNT(*) AS itemCount FROM item_tag GROUP BY tagId")
  fun observeCounts(): Flow<List<TagCountRow>>

  @Insert(onConflict = OnConflictStrategy.IGNORE)
  suspend fun insertItemTag(link: ItemTagEntity)

  @Insert(onConflict = OnConflictStrategy.IGNORE)
  suspend fun insertItemTags(links: List<ItemTagEntity>)

  @Query("DELETE FROM item_tag WHERE itemId = :itemId AND tagId = :tagId")
  suspend fun deleteItemTag(itemId: String, tagId: String)

  @Query("DELETE FROM item_tag WHERE tagId = :tagId")
  suspend fun deleteLinksForTag(tagId: String)

  @Query("SELECT * FROM item_tag")
  suspend fun listAllLinks(): List<ItemTagEntity>

  @Query(
    "SELECT it.itemId AS itemId, t.id AS tagId, t.name AS tagName, t.color AS tagColor, " +
      "t.createdAt AS tagCreatedAt, t.updatedAt AS tagUpdatedAt " +
      "FROM item_tag it INNER JOIN tag t ON t.id = it.tagId WHERE it.itemId IN (:itemIds)"
  )
  suspend fun tagsForItems(itemIds: List<String>): List<ItemTagRow>
}

@Dao
interface CollectionDao {

  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insert(collection: CollectionEntity)

  @Update
  suspend fun update(collection: CollectionEntity)

  @Query("SELECT * FROM collection ORDER BY name ASC")
  fun observeAll(): Flow<List<CollectionEntity>>

  @Query("SELECT * FROM collection ORDER BY name ASC")
  suspend fun listAll(): List<CollectionEntity>

  @Query("SELECT * FROM collection WHERE id = :id")
  suspend fun findById(id: String): CollectionEntity?

  @Query("SELECT * FROM collection WHERE id = :id")
  fun observeById(id: String): Flow<CollectionEntity?>

  @Query("DELETE FROM collection WHERE id = :id")
  suspend fun deleteById(id: String)

  @Insert(onConflict = OnConflictStrategy.IGNORE)
  suspend fun insertItem(link: CollectionItemEntity)

  @Insert(onConflict = OnConflictStrategy.IGNORE)
  suspend fun insertItems(links: List<CollectionItemEntity>)

  @Query("DELETE FROM collection_item WHERE collectionId = :collectionId AND itemId = :itemId")
  suspend fun deleteItem(collectionId: String, itemId: String)

  @Query("DELETE FROM collection_item WHERE collectionId = :collectionId")
  suspend fun deleteLinksForCollection(collectionId: String)

  @Query("SELECT collectionId, COUNT(*) AS itemCount FROM collection_item GROUP BY collectionId")
  fun observeCounts(): Flow<List<CollectionCountRow>>

  @Query("SELECT collectionId, COUNT(*) AS itemCount FROM collection_item GROUP BY collectionId")
  suspend fun countsSnapshot(): List<CollectionCountRow>

  @Query("SELECT * FROM collection_item WHERE collectionId = :collectionId")
  suspend fun itemsIn(collectionId: String): List<CollectionItemEntity>

  @Query("SELECT * FROM collection_item WHERE itemId = :itemId")
  suspend fun collectionsForItem(itemId: String): List<CollectionItemEntity>

  @Query("SELECT collectionId, itemId FROM collection_item WHERE itemId IN (:itemIds)")
  suspend fun linksForItems(itemIds: List<String>): List<ItemCollectionRow>
}

@Dao
interface MaintenanceDao {

  @Query("DELETE FROM attachment")
  suspend fun deleteAllAttachments()

  @Query("DELETE FROM item_tag")
  suspend fun deleteAllItemTags()

  @Query("DELETE FROM collection_item")
  suspend fun deleteAllCollectionItems()

  @Query("DELETE FROM tag")
  suspend fun deleteAllTags()

  @Query("DELETE FROM collection")
  suspend fun deleteAllCollections()

  @Query("DELETE FROM item")
  suspend fun deleteAllItems()

  @Transaction
  suspend fun clearContent() {
    deleteAllAttachments()
    deleteAllItemTags()
    deleteAllCollectionItems()
    deleteAllTags()
    deleteAllCollections()
    deleteAllItems()
  }
}
