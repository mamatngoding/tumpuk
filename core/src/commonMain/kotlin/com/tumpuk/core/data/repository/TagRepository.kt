package com.tumpuk.core.data.repository

import com.tumpuk.core.model.Tag
import kotlinx.coroutines.flow.Flow

interface TagRepository {
  fun observeAll(): Flow<List<Tag>>
  fun observeCounts(): Flow<Map<String, Int>>
  suspend fun listAll(): List<Tag>
  suspend fun findByName(name: String): Tag?
  suspend fun create(name: String, color: Long? = null): Tag
  suspend fun rename(id: String, name: String)
  suspend fun setColor(id: String, color: Long?)
  suspend fun delete(id: String)
  suspend fun assign(itemId: String, tagId: String)
  suspend fun unassign(itemId: String, tagId: String)
  suspend fun tagsForItem(itemId: String): List<Tag>
  suspend fun setTags(itemId: String, tagIds: Set<String>)

  /** Inserts a tag with its original id/timestamps (backup restore only). */
  suspend fun importTag(tag: Tag)
}
