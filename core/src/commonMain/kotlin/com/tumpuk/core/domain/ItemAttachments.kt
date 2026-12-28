package com.tumpuk.core.domain

import com.tumpuk.core.data.repository.ItemRepository
import com.tumpuk.core.data.storage.AttachmentDraft
import com.tumpuk.core.data.storage.AttachmentStore
import com.tumpuk.core.model.Attachment
import com.tumpuk.core.model.IdGenerator
import com.tumpuk.core.model.ItemType
import com.tumpuk.core.model.TimeSource

/**
 * Attaching files to an item from inside the app (PRD 6.4 — previously only reachable through the
 * share sheet).
 *
 * Two steps on purpose: [stage] copies picked files into managed storage before an item exists (the
 * editor can add files to a note that has not been saved yet), and [attach] links the staged rows to
 * a saved item and re-derives its type. A failed attach deletes the staged files so nothing is left
 * orphaned.
 */
class ItemAttachments(
  private val items: ItemRepository,
  private val store: AttachmentStore,
  private val ids: IdGenerator,
  private val time: TimeSource,
  private val maxFileBytes: Long = DEFAULT_MAX_FILE_BYTES,
) {

  /** Outcome of staging a batch of picked files. Failures are reported, never silently dropped. */
  data class Staged(
    val attachments: List<Attachment>,
    val rejected: List<RejectedFile>,
  ) {
    val isEmpty: Boolean get() = attachments.isEmpty()
  }

  data class RejectedFile(val fileName: String, val reason: RejectReason)

  enum class RejectReason { TOO_LARGE, UNREADABLE, EMPTY }

  /**
   * Copies each draft into managed storage and returns attachment rows ready to be linked.
   * Files larger than [maxFileBytes] are rejected before the copy is attempted.
   */
  suspend fun stage(drafts: List<AttachmentDraft>): Staged {
    val attachments = mutableListOf<Attachment>()
    val rejected = mutableListOf<RejectedFile>()
    for (draft in drafts) {
      val declaredSize = draft.sizeBytes
      if (declaredSize != null && declaredSize > maxFileBytes) {
        rejected.add(RejectedFile(draft.fileName, RejectReason.TOO_LARGE))
        continue
      }
      val stored = runCatching { store.importFile(draft) }.getOrNull()
      if (stored == null) {
        rejected.add(RejectedFile(draft.fileName, RejectReason.UNREADABLE))
        continue
      }
      if (stored.sizeBytes == 0L) {
        store.delete(stored.relativePath)
        rejected.add(RejectedFile(draft.fileName, RejectReason.EMPTY))
        continue
      }
      if (stored.sizeBytes > maxFileBytes) {
        store.delete(stored.relativePath)
        rejected.add(RejectedFile(draft.fileName, RejectReason.TOO_LARGE))
        continue
      }
      attachments.add(
        Attachment(
          id = ids.newId(),
          // Filled in when the row is saved; staged rows carry a placeholder until then.
          itemId = "",
          fileName = draft.fileName.ifBlank { "attachment" },
          mimeType = draft.mimeType.ifBlank { "application/octet-stream" },
          localPath = stored.relativePath,
          sizeBytes = stored.sizeBytes,
          checksum = stored.checksum,
          createdAt = time.nowMillis(),
        ),
      )
    }
    return Staged(attachments, rejected)
  }

  /**
   * Links staged attachments to [itemId], keeps the item's existing ones, and re-derives the type
   * (an item with an image attachment becomes an IMAGE item). Returns false when the item is
   * missing, in which case the staged files are removed.
   */
  suspend fun attach(itemId: String, staged: List<Attachment>): Boolean {
    if (staged.isEmpty()) return true
    val item = items.findById(itemId)
    if (item == null) {
      staged.forEach { store.delete(it.localPath) }
      return false
    }
    val existingIds = item.attachments.map { it.id }.toSet()
    val merged = item.attachments + staged.filter { it.id !in existingIds }
    val updated = item.copy(
      attachments = merged,
      type = ItemType.derive(item.url, item.content, merged),
      updatedAt = time.nowMillis(),
    )
    val ok = items.update(updated)
    if (!ok) staged.forEach { store.delete(it.localPath) }
    return ok
  }

  /** Detaches one attachment and deletes its file. Never touches the item's other content. */
  suspend fun remove(itemId: String, attachmentId: String): Boolean {
    val item = items.findById(itemId) ?: return false
    val target = item.attachments.firstOrNull { it.id == attachmentId } ?: return false
    val remaining = item.attachments.filterNot { it.id == attachmentId }
    val updated = item.copy(
      attachments = remaining,
      type = ItemType.derive(item.url, item.content, remaining),
      updatedAt = time.nowMillis(),
    )
    val ok = items.update(updated)
    if (ok) store.delete(target.localPath)
    return ok
  }

  /** Deletes the files of staged attachments that never got linked (editor closed without saving). */
  suspend fun discard(staged: List<Attachment>) {
    staged.forEach { store.delete(it.localPath) }
  }

  companion object {
    const val DEFAULT_MAX_FILE_BYTES = 25L * 1024 * 1024
  }
}
