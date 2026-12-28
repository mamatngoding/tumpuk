package com.tumpuk.core.data.repository

import com.tumpuk.core.data.database.writeTransaction
import com.tumpuk.core.data.database.ItemTagEntity
import com.tumpuk.core.data.database.TagEntity
import com.tumpuk.core.data.database.TumpukDatabase
import com.tumpuk.core.domain.SearchText
import com.tumpuk.core.model.IdGenerator
import com.tumpuk.core.model.Tag
import com.tumpuk.core.model.TimeSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomTagRepository(
  private val database: TumpukDatabase,
  private val ids: IdGenerator,
  private val time: TimeSource,
) : TagRepository {

  private val dao = database.tagDao()

  override fun observeAll(): Flow<List<Tag>> = dao.observeAll().map { list -> list.map { it.toModel() } }

  override fun observeCounts(): Flow<Map<String, Int>> =
    dao.observeCounts().map { rows -> rows.associate { it.tagId to it.itemCount } }

  override suspend fun listAll(): List<Tag> = dao.listAll().map { it.toModel() }

  override suspend fun findByName(name: String): Tag? =
    dao.findByNormalizedName(SearchText.fold(name.trim()))?.toModel()

  override suspend fun create(name: String, color: Long?): Tag {
    val clean = name.trim()
    require(clean.isNotEmpty()) { "Tag name must not be blank" }
    val now = time.nowMillis()
    val tag = Tag(id = ids.newId(), name = clean, color = color, createdAt = now, updatedAt = now)
    dao.insert(tag.toEntity())
    return tag
  }

  override suspend fun rename(id: String, name: String) {
    val clean = name.trim()
    require(clean.isNotEmpty()) { "Tag name must not be blank" }
    val existing = dao.findById(id) ?: return
    dao.update(
      existing.copy(
        name = clean,
        nameNormalized = SearchText.fold(clean),
        updatedAt = time.nowMillis(),
      ),
    )
  }

  override suspend fun setColor(id: String, color: Long?) {
    val existing = dao.findById(id) ?: return
    dao.update(existing.copy(color = color, updatedAt = time.nowMillis()))
  }

  override suspend fun delete(id: String) {
    // Removing a tag never removes items: the FK cascade only drops the join rows.
    dao.deleteById(id)
  }

  override suspend fun assign(itemId: String, tagId: String) {
    dao.insertItemTag(ItemTagEntity(itemId = itemId, tagId = tagId))
  }

  override suspend fun unassign(itemId: String, tagId: String) {
    dao.deleteItemTag(itemId, tagId)
  }

  override suspend fun tagsForItem(itemId: String): List<Tag> =
    dao.tagsForItems(listOf(itemId)).map {
      Tag(id = it.tagId, name = it.tagName, color = it.tagColor, createdAt = it.tagCreatedAt, updatedAt = it.tagUpdatedAt)
    }

  override suspend fun setTags(itemId: String, tagIds: Set<String>) {
    database.writeTransaction {
      val current = dao.tagsForItems(listOf(itemId)).map { it.tagId }.toSet()
      (current - tagIds).forEach { dao.deleteItemTag(itemId, it) }
      (tagIds - current).forEach { dao.insertItemTag(ItemTagEntity(itemId, it)) }
    }
  }

  override suspend fun importTag(tag: Tag) {
    dao.insert(tag.toEntity())
  }
}

internal fun Tag.toEntity(): TagEntity = TagEntity(
  id = id,
  name = name,
  nameNormalized = SearchText.fold(name),
  color = color,
  createdAt = createdAt,
  updatedAt = updatedAt,
)

internal fun TagEntity.toModel(): Tag = Tag(
  id = id,
  name = name,
  color = color,
  createdAt = createdAt,
  updatedAt = updatedAt,
)
