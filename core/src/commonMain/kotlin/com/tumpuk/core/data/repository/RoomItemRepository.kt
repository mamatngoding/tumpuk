package com.tumpuk.core.data.repository

import com.tumpuk.core.data.database.writeTransaction
import com.tumpuk.core.data.database.AttachmentEntity
import com.tumpuk.core.data.database.CollectionItemEntity
import com.tumpuk.core.data.database.ItemEntity
import com.tumpuk.core.data.database.ItemTagEntity
import com.tumpuk.core.data.database.QueryBuilder
import com.tumpuk.core.data.database.TumpukDatabase
import com.tumpuk.core.data.database.ItemTagRow
import com.tumpuk.core.domain.SearchText
import com.tumpuk.core.model.Attachment
import com.tumpuk.core.model.Item
import com.tumpuk.core.model.ItemQuery
import com.tumpuk.core.model.ItemType
import com.tumpuk.core.model.Tag
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomItemRepository(private val database: TumpukDatabase) : ItemRepository {

  private val itemDao = database.itemDao()
  private val attachmentDao = database.attachmentDao()
  private val tagDao = database.tagDao()
  private val collectionDao = database.collectionDao()

  override fun observe(query: ItemQuery): Flow<List<Item>> =
    itemDao.observeByQuery(QueryBuilder.build(query)).map { rows -> hydrate(rows) }

  override suspend fun list(query: ItemQuery): List<Item> =
    hydrate(itemDao.listByQuery(QueryBuilder.build(query)))

  override fun observeById(id: String): Flow<Item?> =
    itemDao.observeById(id).map { entity -> entity?.let { hydrate(listOf(it)).firstOrNull() } }

  override suspend fun findById(id: String): Item? =
    itemDao.findById(id)?.let { hydrate(listOf(it)).firstOrNull() }

  override suspend fun insert(item: Item): Boolean {
    val entity = item.toEntity()
    val attachments = item.attachments.map { it.toEntity(item.id) }
    val tagLinks = item.tags.map { ItemTagEntity(itemId = item.id, tagId = it.id) }
    val collectionLinks = item.collectionIds.map {
      CollectionItemEntity(collectionId = it, itemId = item.id, addedAt = item.createdAt)
    }
    return database.writeTransaction {
      itemDao.insert(entity)
      if (attachments.isNotEmpty()) attachmentDao.insertAll(attachments)
      if (tagLinks.isNotEmpty()) tagDao.insertItemTags(tagLinks)
      if (collectionLinks.isNotEmpty()) collectionDao.insertItems(collectionLinks)
      true
    }
  }

  override suspend fun update(item: Item): Boolean = database.writeTransaction {
    if (itemDao.findById(item.id) == null) return@writeTransaction false
    itemDao.update(item.toEntity())
    attachmentDao.deleteForItem(item.id)
    if (item.attachments.isNotEmpty()) {
      attachmentDao.insertAll(item.attachments.map { it.toEntity(item.id) })
    }
    true
  }

  override suspend fun deletePermanently(ids: List<String>) {
    if (ids.isEmpty()) return
    database.writeTransaction {
      ids.forEach { itemDao.deleteById(it) }
    }
  }

  override suspend fun findByContentHash(hash: String): Item? =
    itemDao.findByContentHash(hash)?.let { hydrate(listOf(it)).firstOrNull() }

  override suspend fun listTrashed(): List<Item> =
    hydrate(itemDao.listTrashed())

  override suspend fun count(): Int = itemDao.count()

  override suspend fun attachmentsFor(itemId: String): List<Attachment> =
    attachmentDao.forItem(itemId).map { it.toModel() }

  /** Loads tags, collections and attachments for [entities] with three batched queries. */
  private suspend fun hydrate(entities: List<ItemEntity>): List<Item> {
    if (entities.isEmpty()) return emptyList()
    val ids = entities.map { it.id }
    val tagRows: List<ItemTagRow> = tagDao.tagsForItems(ids)
    val tagsByItem = tagRows.groupBy { it.itemId }.mapValues { (_, rows) ->
      rows.map { row ->
        Tag(
          id = row.tagId,
          name = row.tagName,
          color = row.tagColor,
          createdAt = row.tagCreatedAt,
          updatedAt = row.tagUpdatedAt,
        )
      }
    }
    val collectionLinks = collectionDao.linksForItems(ids).groupBy { it.itemId }
    val attachmentRows = attachmentDao.forItems(ids).groupBy { it.itemId }

    return entities.map { entity ->
      Item(
        id = entity.id,
        type = ItemType.fromStorage(entity.type) ?: ItemType.NOTE,
        title = entity.title,
        content = entity.content,
        url = entity.url,
        isFavorite = entity.favorite,
        createdAt = entity.createdAt,
        updatedAt = entity.updatedAt,
        archivedAt = entity.archivedAt,
        deletedAt = entity.deletedAt,
        contentHash = entity.contentHash,
        sourceApp = entity.sourceApp,
        tags = tagsByItem[entity.id].orEmpty().sortedBy { it.name.lowercase() },
        collectionIds = collectionLinks[entity.id].orEmpty().map { it.collectionId },
        attachments = attachmentRows[entity.id].orEmpty().map { it.toModel() },
      )
    }
  }
}

internal fun Item.toEntity(): ItemEntity = ItemEntity(
  id = id,
  type = type.name,
  title = title,
  content = content,
  url = url,
  favorite = isFavorite,
  createdAt = createdAt,
  updatedAt = updatedAt,
  archivedAt = archivedAt,
  deletedAt = deletedAt,
  contentHash = contentHash,
  sourceApp = sourceApp,
  searchText = SearchText.fold(listOf(title, content.orEmpty(), url.orEmpty()).joinToString(" ")),
)

internal fun AttachmentEntity.toModel(): Attachment = Attachment(
  id = id,
  itemId = itemId,
  fileName = fileName,
  mimeType = mimeType,
  localPath = localPath,
  sizeBytes = sizeBytes,
  checksum = checksum,
  createdAt = createdAt,
)

internal fun Attachment.toEntity(itemId: String): AttachmentEntity = AttachmentEntity(
  id = id,
  itemId = itemId,
  fileName = fileName,
  mimeType = mimeType,
  localPath = localPath,
  sizeBytes = sizeBytes,
  checksum = checksum,
  createdAt = createdAt,
)