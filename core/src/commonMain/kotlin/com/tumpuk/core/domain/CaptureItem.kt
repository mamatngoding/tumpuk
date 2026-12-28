package com.tumpuk.core.domain

import com.tumpuk.core.data.repository.ItemRepository
import com.tumpuk.core.data.repository.TagRepository
import com.tumpuk.core.data.storage.AttachmentStore
import com.tumpuk.core.model.CapturePayload
import com.tumpuk.core.model.CaptureRejection
import com.tumpuk.core.model.CaptureResult
import com.tumpuk.core.model.IdGenerator
import com.tumpuk.core.model.Item
import com.tumpuk.core.model.ItemType
import com.tumpuk.core.model.TimeSource
import com.tumpuk.core.model.UrlNormalizer

/**
 * Turns a validated [CapturePayload] into a persisted item.
 *
 * Ordering rules (AGENT.md section 8, Capture):
 *  * the item is written before any organization data exists,
 *  * repeats within [dedupeWindowMillis] collapse into the existing item instead of duplicating,
 *  * a partially failed attachment never reports success.
 */
class CaptureItem(
  private val items: ItemRepository,
  private val tags: TagRepository,
  private val store: AttachmentStore,
  private val ids: IdGenerator,
  private val time: TimeSource,
  private val dedupeWindowMillis: Long = DEFAULT_DEDUPE_WINDOW_MS,
) {

  suspend fun invoke(payload: CapturePayload, tagIds: Set<String> = emptySet()): CaptureResult {
    val now = time.nowMillis()
    return when (payload) {
      is CapturePayload.NoteCapture -> saveNote(payload, tagIds, now)
      is CapturePayload.LinkCapture -> saveLink(payload, tagIds, now)
      is CapturePayload.FileCapture -> saveFile(payload, tagIds, now)
    }
  }

  /**
   * The single editor form: title, optional link, text. The stored type is derived, so the same
   * screen serves "add a note", "add a bookmark" and "paste something".
   */
  private suspend fun saveNote(payload: CapturePayload.NoteCapture, tagIds: Set<String>, now: Long): CaptureResult {
    val title = payload.title.trim()
    val body = payload.body.trim()
    val rawUrl = payload.url?.trim()?.takeIf { it.isNotEmpty() }
    if (title.isEmpty() && body.isEmpty() && rawUrl == null) {
      return CaptureResult.Rejected(CaptureRejection.EMPTY_PAYLOAD)
    }
    val url = rawUrl?.let { UrlNormalizer.normalizeOrNull(it) }
      ?: if (rawUrl != null) return CaptureResult.Rejected(CaptureRejection.INVALID_URL) else null

    val effectiveTitle = title.ifEmpty { url ?: titleFromText(body) }
    val type = ItemType.derive(url, body, emptyList())
    val hash = dedupeHash(type, effectiveTitle, body.takeIf { it.isNotEmpty() }, url, null)
    return persist(
      type = type,
      title = effectiveTitle,
      content = body.takeIf { it.isNotEmpty() },
      url = url,
      hash = hash,
      sourceApp = payload.sourceApp,
      attachments = emptyList(),
      tagIds = tagIds,
      now = now,
    )
  }

  private suspend fun saveLink(payload: CapturePayload.LinkCapture, tagIds: Set<String>, now: Long): CaptureResult {
    val url = UrlNormalizer.normalizeOrNull(payload.url)
      ?: return CaptureResult.Rejected(CaptureRejection.INVALID_URL)
    val title = payload.subject?.trim()?.takeIf { it.isNotEmpty() } ?: url
    val body = payload.text?.trim()?.takeIf { it.isNotEmpty() && it != url }
    val type = ItemType.derive(url, body, emptyList())
    val hash = dedupeHash(type, title, body, url, null)
    return persist(type, title, body, url, hash, payload.sourceApp, emptyList(), tagIds, now)
  }

  private suspend fun saveFile(payload: CapturePayload.FileCapture, tagIds: Set<String>, now: Long): CaptureResult {
    val staged = payload.stagedFile
    if (staged.sizeBytes < 0) return CaptureResult.Rejected(CaptureRejection.FILE_UNAVAILABLE)
    val type = if (staged.mimeType.startsWith("image/")) ItemType.IMAGE else ItemType.FILE
    val title = payload.subject?.trim()?.takeIf { it.isNotEmpty() } ?: staged.fileName
    val body = payload.text?.trim()?.takeIf { it.isNotEmpty() }
    val hash = dedupeHash(type, title, body, null, staged.checksum)

    val itemId = ids.newId()
    val item = Item(
      id = itemId,
      type = type,
      title = title,
      content = body,
      url = null,
      isFavorite = false,
      createdAt = now,
      updatedAt = now,
      contentHash = hash,
      sourceApp = payload.sourceApp,
    )
    val existing = recentDuplicate(hash, now)
    if (existing != null) {
      store.delete(staged.relativePath)
      return CaptureResult.Saved(existing, deduplicated = true)
    }
    val attachment = com.tumpuk.core.model.Attachment(
      id = ids.newId(),
      itemId = itemId,
      fileName = staged.fileName,
      mimeType = staged.mimeType,
      localPath = staged.relativePath,
      sizeBytes = staged.sizeBytes,
      checksum = staged.checksum,
      createdAt = now,
    )
    val saved = items.insert(item.copy(attachments = listOf(attachment)))
    if (!saved) {
      store.delete(staged.relativePath)
      return CaptureResult.Rejected(CaptureRejection.STORAGE_UNAVAILABLE)
    }
    tagIds.forEach { tags.assign(itemId, it) }
    val reloaded = items.findById(itemId) ?: item.copy(attachments = listOf(attachment))
    return CaptureResult.Saved(reloaded)
  }

  private suspend fun persist(
    type: ItemType,
    title: String,
    content: String?,
    url: String?,
    hash: String,
    sourceApp: String?,
    attachments: List<com.tumpuk.core.model.Attachment>,
    tagIds: Set<String>,
    now: Long,
  ): CaptureResult {
    val existing = recentDuplicate(hash, now)
    if (existing != null) return CaptureResult.Saved(existing, deduplicated = true)

    val item = Item(
      id = ids.newId(),
      type = type,
      title = title,
      content = content,
      url = url,
      createdAt = now,
      updatedAt = now,
      contentHash = hash,
      sourceApp = sourceApp,
      attachments = attachments,
    )
    if (!items.insert(item)) return CaptureResult.Rejected(CaptureRejection.STORAGE_UNAVAILABLE)
    tagIds.forEach { tags.assign(item.id, it) }
    val saved = items.findById(item.id) ?: item
    return CaptureResult.Saved(saved)
  }

  private suspend fun recentDuplicate(hash: String, now: Long): Item? {
    val match = items.findByContentHash(hash) ?: return null
    val withinWindow = now - match.createdAt <= dedupeWindowMillis
    return if (withinWindow && !match.isTrashed) match else null
  }

  private fun dedupeHash(type: ItemType, title: String, content: String?, url: String?, fileChecksum: String?): String {
    val payload = buildString {
      append(type.name).append('\u0000')
      append(SearchText.fold(title)).append('\u0000')
      append(SearchText.fold(content.orEmpty())).append('\u0000')
      append(url.orEmpty()).append('\u0000')
      append(fileChecksum.orEmpty())
    }
    return Sha256.hashHex(payload)
  }

  private fun titleFromText(raw: String): String {
    val firstLine = raw.lineSequence().firstOrNull()?.trim().orEmpty()
    if (firstLine.isEmpty()) return ""
    val clipped = if (firstLine.length > MAX_DERIVED_TITLE) {
      val cut = firstLine.codePointSafeSubstring(MAX_DERIVED_TITLE)
      cut.trimEnd() + "\u2026"
    } else {
      firstLine
    }
    return clipped
  }

  /** Cuts at a code point boundary so emoji and surrogate pairs are never split. */
  private fun String.codePointSafeSubstring(maxCodePoints: Int): String {
    var index = 0
    var codePoints = 0
    while (index < length && codePoints < maxCodePoints) {
      val char = this[index]
      index += if (char.isHighSurrogate() && index + 1 < length) 2 else 1
      codePoints++
    }
    return substring(0, index)
  }

  companion object {
    /** Repeated share of the same payload inside this window is treated as one save. */
    const val DEFAULT_DEDUPE_WINDOW_MS = 5 * 60 * 1000L
    private const val MAX_DERIVED_TITLE = 80
  }
}
