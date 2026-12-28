package com.tumpuk.core.model

/** Supported item kinds. Unknown persisted values are rejected rather than silently coerced. */
enum class ItemType {
  NOTE,
  LINK,
  IMAGE,
  FILE,

  /**
   * Legacy value for text captured from another app before notes gained a link field.
   * Nothing writes it any more; it is kept so old rows still resolve.
   */
  TEXT,
  ;

  val isFileBacked: Boolean get() = this == IMAGE || this == FILE

  companion object {
    fun fromStorage(value: String): ItemType? = entries.firstOrNull { it.name == value }

    /**
     * Derives the display kind from what the item actually holds, so the user never picks a type.
     * Text (or a link) wins over attachments: a note with a screenshot is still a note. Only an
     * item whose entire content is one or more attachments counts as an image/file item.
     */
    fun derive(url: String?, text: String?, attachments: List<Attachment>): ItemType = when {
      !text.isNullOrBlank() || !url.isNullOrBlank() -> if (url != null && text.isNullOrBlank() && attachments.isEmpty()) LINK else NOTE
      attachments.any { it.mimeType.startsWith("image/") } -> IMAGE
      attachments.isNotEmpty() -> FILE
      else -> NOTE
    }
  }
}

/** Where an item sits in its lifecycle. Derived from timestamps so it cannot drift out of sync. */
enum class ItemLifecycle { ACTIVE, ARCHIVED, TRASHED }

/**
 * A saved thing. [content] is a note body or captured text; [url] is the original link.
 * Timestamps are epoch milliseconds (UTC); formatting happens in the UI layer.
 */
data class Item(
  val id: String,
  val type: ItemType,
  val title: String,
  val content: String? = null,
  val url: String? = null,
  val isFavorite: Boolean = false,
  val createdAt: Long,
  val updatedAt: Long,
  val archivedAt: Long? = null,
  val deletedAt: Long? = null,
  val contentHash: String? = null,
  val sourceApp: String? = null,
  val tags: List<Tag> = emptyList(),
  val collectionIds: List<String> = emptyList(),
  val attachments: List<Attachment> = emptyList(),
) {
  val lifecycle: ItemLifecycle
    get() = when {
      deletedAt != null -> ItemLifecycle.TRASHED
      archivedAt != null -> ItemLifecycle.ARCHIVED
      else -> ItemLifecycle.ACTIVE
    }

  val isTrashed: Boolean get() = deletedAt != null

  /** True when there is nothing worth showing: no title, body, url, or attachment. */
  val isEmpty: Boolean
    get() = title.isBlank() && content.isNullOrBlank() && url.isNullOrBlank() && attachments.isEmpty()

  val primaryAttachment: Attachment? get() = attachments.firstOrNull()
}

/** A file kept outside the database, under the app-controlled attachment root. */
data class Attachment(
  val id: String,
  val itemId: String,
  val fileName: String,
  val mimeType: String,
  /** App-relative identifier like `attachments/<itemId>/<attachmentId>.jpg`. Never an absolute path. */
  val localPath: String,
  val sizeBytes: Long,
  val checksum: String,
  val createdAt: Long,
) {
  val isImage: Boolean get() = mimeType.startsWith("image/")
}

data class Tag(
  val id: String,
  val name: String,
  val color: Long? = null,
  val createdAt: Long,
  val updatedAt: Long,
)

data class Collection(
  val id: String,
  val name: String,
  val description: String? = null,
  val createdAt: Long,
  val updatedAt: Long,
  val itemCount: Int = 0,
)
