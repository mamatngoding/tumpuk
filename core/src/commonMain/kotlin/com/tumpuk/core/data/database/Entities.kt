package com.tumpuk.core.data.database

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
  tableName = "item",
  indices = [
    Index(value = ["deletedAt", "archivedAt", "createdAt"]),
    Index(value = ["favorite"]),
    Index(value = ["type"]),
    Index(value = ["contentHash"]),
    Index(value = ["searchText"]),
  ],
)
data class ItemEntity(
  @PrimaryKey val id: String,
  val type: String,
  val title: String = "",
  val content: String? = null,
  val url: String? = null,
  @ColumnInfo(name = "favorite") val favorite: Boolean = false,
  @ColumnInfo(name = "createdAt") val createdAt: Long,
  @ColumnInfo(name = "updatedAt") val updatedAt: Long,
  @ColumnInfo(name = "archivedAt") val archivedAt: Long? = null,
  @ColumnInfo(name = "deletedAt") val deletedAt: Long? = null,
  @ColumnInfo(name = "contentHash") val contentHash: String? = null,
  @ColumnInfo(name = "sourceApp") val sourceApp: String? = null,
  /** Case/diacritic-folded concatenation of title, content and url. Search runs against this. */
  @ColumnInfo(name = "searchText") val searchText: String = "",
)

@Entity(
  tableName = "attachment",
  foreignKeys = [
    ForeignKey(
      entity = ItemEntity::class,
      parentColumns = ["id"],
      childColumns = ["itemId"],
      onDelete = ForeignKey.CASCADE,
    ),
  ],
  indices = [Index(value = ["itemId"])],
)
data class AttachmentEntity(
  @PrimaryKey val id: String,
  val itemId: String,
  val fileName: String,
  val mimeType: String,
  val localPath: String,
  val sizeBytes: Long,
  val checksum: String,
  val createdAt: Long,
)

@Entity(
  tableName = "tag",
  indices = [Index(value = ["nameNormalized"], unique = true)],
)
data class TagEntity(
  @PrimaryKey val id: String,
  val name: String,
  val nameNormalized: String,
  val color: Long? = null,
  val createdAt: Long,
  val updatedAt: Long,
)

@Entity(
  tableName = "item_tag",
  primaryKeys = ["itemId", "tagId"],
  foreignKeys = [
    ForeignKey(
      entity = ItemEntity::class,
      parentColumns = ["id"],
      childColumns = ["itemId"],
      onDelete = ForeignKey.CASCADE,
    ),
    ForeignKey(
      entity = TagEntity::class,
      parentColumns = ["id"],
      childColumns = ["tagId"],
      onDelete = ForeignKey.CASCADE,
    ),
  ],
  indices = [Index(value = ["tagId"])],
)
data class ItemTagEntity(
  val itemId: String,
  val tagId: String,
)

@Entity(tableName = "collection")
data class CollectionEntity(
  @PrimaryKey val id: String,
  val name: String,
  val description: String? = null,
  val createdAt: Long,
  val updatedAt: Long,
)

@Entity(
  tableName = "collection_item",
  primaryKeys = ["collectionId", "itemId"],
  foreignKeys = [
    ForeignKey(
      entity = CollectionEntity::class,
      parentColumns = ["id"],
      childColumns = ["collectionId"],
      onDelete = ForeignKey.CASCADE,
    ),
    ForeignKey(
      entity = ItemEntity::class,
      parentColumns = ["id"],
      childColumns = ["itemId"],
      onDelete = ForeignKey.CASCADE,
    ),
  ],
  indices = [Index(value = ["itemId"])],
)
data class CollectionItemEntity(
  val collectionId: String,
  val itemId: String,
  val addedAt: Long,
)

/** One row per item id with the tag ids assigned to it, used to hydrate lists in a single query. */
data class ItemTagRow(
  val itemId: String,
  val tagId: String,
  val tagName: String,
  val tagColor: Long?,
  val tagCreatedAt: Long,
  val tagUpdatedAt: Long,
)

data class ItemCollectionRow(
  val itemId: String,
  val collectionId: String,
)

data class ItemIdRow(val id: String)

data class TagCountRow(val tagId: String, val itemCount: Int)

data class CollectionCountRow(val collectionId: String, val itemCount: Int)

data class CountRow(val value: Int)

data class SumRow(val value: Long?)
