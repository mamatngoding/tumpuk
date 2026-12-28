package com.tumpuk.ui.feature.editor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tumpuk.core.domain.ItemAttachments
import com.tumpuk.core.domain.SearchText
import com.tumpuk.core.model.Attachment
import com.tumpuk.core.model.CapturePayload
import com.tumpuk.core.model.CaptureRejection
import com.tumpuk.core.model.CaptureResult
import com.tumpuk.core.model.Item
import com.tumpuk.core.model.Tag
import com.tumpuk.core.model.UrlNormalizer
import com.tumpuk.ui.core.AppContainer
import com.tumpuk.ui.feature.settings.PlatformActions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** A tag chip in the editor, with its checked state. */
data class TagChoice(val tag: Tag, val selected: Boolean)

/**
 * State for the single note editor.
 *
 * There is one form — title, optional link, text — for both "new item" and "edit item". The type
 * badge only *describes* what will be stored; it is never a control the user has to operate.
 */
data class NoteEditorUiState(
  val isNew: Boolean = true,
  val isLoading: Boolean = false,
  val itemId: String? = null,
  val title: String = "",
  val url: String = "",
  val text: String = "",
  val showLinkField: Boolean = false,
  val allTags: List<Tag> = emptyList(),
  val selectedTagIds: Set<String> = emptySet(),
  val tagQuery: String = "",
  val isSaving: Boolean = false,
  val closesAfterSave: Boolean = false,
  val savedItemId: String? = null,
  val message: String? = null,
  val validationError: String? = null,
  val notFound: Boolean = false,
  // Organization and lifecycle are only shown when editing an existing item.
  val allCollections: List<com.tumpuk.core.model.Collection> = emptyList(),
  val collectionIds: Set<String> = emptySet(),
  val isFavorite: Boolean = false,
  val isArchived: Boolean = false,
  val isTrashed: Boolean = false,
  /** Saved attachments plus files staged in this editor session, in display order. */
  val attachments: List<Attachment> = emptyList(),
  /** Files picked but not yet linked because the item is still unsaved. */
  val stagedAttachments: List<Attachment> = emptyList(),
  val isPicking: Boolean = false,
  val attachmentNotice: String? = null,
  val attachmentNoticeIsError: Boolean = false,
  /** Values the form was loaded with; used to detect edits that would be lost on close. */
  val baselineTitle: String = "",
  val baselineUrl: String = "",
  val baselineText: String = "",
  /** True while the "discard changes?" dialog is showing. */
  val confirmingDiscard: Boolean = false,
  /** Decoded inline previews keyed by attachment local path; null means "not decodable". */
  val previews: Map<String, androidx.compose.ui.graphics.ImageBitmap?> = emptyMap(),
) {
  /** True when closing now would throw away something the user typed or picked. */
  val hasUnsavedChanges: Boolean
    get() = if (isNew) {
      hasAnyContent
    } else {
      title != baselineTitle || url != baselineUrl || text != baselineText || stagedAttachments.isNotEmpty()
    }

  val hasAnyContent: Boolean
    get() = title.isNotBlank() || url.isNotBlank() || text.isNotBlank() || attachments.isNotEmpty()

  val canSave: Boolean get() = !isSaving && !isLoading && hasAnyContent
  val dirty: Boolean get() = isNew && hasAnyContent

  val allAttachments: List<Attachment> get() = attachments + stagedAttachments

  /** Mirrors [com.tumpuk.core.model.ItemType.derive]: text or a link wins over attachments. */
  val derivedTypeLabel: String
    get() = when {
      text.isNotBlank() -> "note"
      url.isNotBlank() && allAttachments.isEmpty() -> "link"
      allAttachments.any { it.mimeType.startsWith("image/") } -> "image"
      allAttachments.isNotEmpty() -> "file"
      else -> "note"
    }

  /** Sentence-case label with the right article, for the "Saved as …" hint. */
  val derivedTypeHint: String
    get() = when (derivedTypeLabel) {
      "image" -> "Saved as an image"
      else -> "Saved as a ${derivedTypeLabel}"
    }

  val tagChoices: List<TagChoice>
    get() {
      val query = SearchText.fold(tagQuery)
      return allTags
        .filter { query.isEmpty() || SearchText.fold(it.name).contains(query) }
        .map { TagChoice(it, it.id in selectedTagIds) }
    }

  val canCreateTag: Boolean
    get() {
      val clean = tagQuery.trim()
      if (clean.isEmpty()) return false
      val folded = SearchText.fold(clean)
      return allTags.none { SearchText.fold(it.name) == folded }
    }
}

/**
 * One editor for every item: new items start blank, existing items load their current values.
 *
 * Saving a new item runs the capture use case (which derives the stored type from the fields);
 * saving an existing one updates the row in place.
 */
class NoteEditorViewModel(
  private val container: AppContainer,
  private val itemId: String? = null,
) : ViewModel() {

  private val internal = MutableStateFlow(
    NoteEditorUiState(
      isNew = itemId == null,
      isLoading = itemId != null,
      itemId = itemId,
      // New items show the link field only once asked for, so the form opens calm.
      showLinkField = false,
    ),
  )
  val state: StateFlow<NoteEditorUiState> = internal.asStateFlow()

  private var loadedOnce = false
  private var lastSavedItemId: String? = null

  init {
    viewModelScope.launch {
      container.tags.observeAll().collect { tags ->
        internal.update { it.copy(allTags = tags) }
      }
    }
    if (itemId != null) {
      viewModelScope.launch {
        container.items.observeById(itemId).collect { item ->
          if (item == null) {
            internal.update { it.copy(isLoading = false, notFound = true) }
            return@collect
          }
          val shouldHydrate = !loadedOnce || internal.value.savedItemId != null || item.updatedAt > 0
          if (!shouldHydrate) return@collect
          loadedOnce = true
          internal.update {
            it.copy(
              isLoading = false,
              notFound = false,
              title = item.title,
              url = item.url.orEmpty(),
              text = item.content.orEmpty(),
              showLinkField = !item.url.isNullOrBlank(),
              selectedTagIds = item.tags.map { tag -> tag.id }.toSet(),
              collectionIds = item.collectionIds.toSet(),
              isFavorite = item.isFavorite,
              isArchived = item.archivedAt != null,
              isTrashed = item.trashed(),
              attachments = item.attachments,
              baselineTitle = item.title,
              baselineUrl = item.url.orEmpty(),
              baselineText = item.content.orEmpty(),
            )
          }
        }
      }
      viewModelScope.launch {
        container.collections.observeAll().collect { collections ->
          internal.update { it.copy(allCollections = collections) }
        }
      }
    }
  }

  fun setTitle(value: String) = internal.update { it.copy(title = value, validationError = null) }

  fun setText(value: String) = internal.update { it.copy(text = value, validationError = null) }

  fun setUrl(value: String) = internal.update { it.copy(url = value, validationError = null) }

  /** Reveals the optional link field; the field stays visible once opened. */
  fun showLinkField() = internal.update { it.copy(showLinkField = true) }

  fun clearLink() = internal.update { it.copy(url = "", showLinkField = false, validationError = null) }

  fun setTagQuery(query: String) = internal.update { it.copy(tagQuery = query) }

  fun toggleTag(tagId: String) = internal.update {
    val ids = it.selectedTagIds.toMutableSet()
    if (!ids.add(tagId)) ids.remove(tagId)
    it.copy(selectedTagIds = ids)
  }

  fun createAndSelectTag() {
    val current = internal.value
    if (!current.canCreateTag) return
    viewModelScope.launch {
      val tag = runCatching { container.tags.create(current.tagQuery) }.getOrNull() ?: return@launch
      internal.update { it.copy(selectedTagIds = it.selectedTagIds + tag.id, tagQuery = "") }
    }
  }

  fun toggleFavorite() = internal.update { it.copy(isFavorite = !it.isFavorite) }

  fun toggleCollection(collectionId: String) = internal.update {
    val ids = it.collectionIds.toMutableSet()
    if (!ids.add(collectionId)) ids.remove(collectionId)
    it.copy(collectionIds = ids)
  }

  /**
   * Saves the form. For a new item this creates it through [com.tumpuk.core.domain.CaptureItem] so
   * dedupe and type derivation stay in one place; for an existing item it updates in place.
   */
  fun save() {
    val current = internal.value
    if (!current.canSave) return

    val rawUrl = current.url.trim()
    if (rawUrl.isNotEmpty() && UrlNormalizer.normalizeOrNull(rawUrl) == null) {
      internal.update { it.copy(validationError = "That does not look like a web address") }
      return
    }

    internal.update { it.copy(isSaving = true, validationError = null) }
    viewModelScope.launch {
      if (current.isNew) {
        val payload = CapturePayload.NoteCapture(
          title = current.title,
          body = current.text,
          url = rawUrl.ifEmpty { null },
        )
        when (val result = runCatching { container.capture.invoke(payload, current.selectedTagIds) }
          .getOrElse { CaptureResult.Rejected(CaptureRejection.UNKNOWN) }) {
          is CaptureResult.Saved -> {
            lastSavedItemId = result.item.id
            // Tags were already applied by the capture use case; collections are not part of capture.
            current.collectionIds.forEach { container.collections.addItem(it, result.item.id) }
            // Files picked before the item existed are linked now that it has an id.
            if (current.stagedAttachments.isNotEmpty()) {
              container.itemAttachments.attach(result.item.id, current.stagedAttachments)
            }
            internal.update {
              it.copy(
                isSaving = false,
                savedItemId = result.item.id,
                itemId = result.item.id,
                isNew = false,
                stagedAttachments = emptyList(),
                message = if (result.deduplicated) "Already saved a moment ago" else "Saved",
              )
            }
          }
          is CaptureResult.Rejected -> internal.update {
            it.copy(isSaving = false, validationError = result.reason.explain())
          }
        }
      } else {
        val id = current.itemId ?: return@launch
        val ok = container.itemActions.updateContent(
          id = id,
          title = current.title,
          content = current.text,
          url = rawUrl.ifEmpty { null },
        )
        if (!ok) {
          internal.update { it.copy(isSaving = false, validationError = "Could not save changes") }
          return@launch
        }
        container.tags.setTags(id, current.selectedTagIds)
        syncCollections(id, current.collectionIds)
        internal.update {
          it.copy(
            isSaving = false,
            message = "Changes saved",
            closesAfterSave = true,
            baselineTitle = it.title.trim(),
            baselineUrl = rawUrl,
            baselineText = it.text.trim(),
          )
        }
      }
    }
  }

  private suspend fun syncCollections(itemId: String, desired: Set<String>) {
    val current = container.collections.collectionIdsFor(itemId).toSet()
    (desired - current).forEach { container.collections.addItem(it, itemId) }
    (current - desired).forEach { container.collections.removeItem(it, itemId) }
  }

  fun consumeSaved() = internal.update { it.copy(savedItemId = null) }

  /** Asks for confirmation before throwing away edits. Returns false when there is nothing to lose. */
  fun requestClose(): Boolean {
    if (!internal.value.hasUnsavedChanges) return false
    internal.update { it.copy(confirmingDiscard = true) }
    return true
  }

  fun cancelDiscard() = internal.update { it.copy(confirmingDiscard = false) }

  /**
   * Opens the system picker, copies the chosen files into managed storage, and either links them to
   * the saved item or holds them as staged rows until the item is saved.
   */
  fun pickAttachments(platform: PlatformActions) {
    if (internal.value.isPicking) return
    internal.update { it.copy(isPicking = true, attachmentNotice = null, attachmentNoticeIsError = false) }
    viewModelScope.launch {
      val drafts = runCatching { platform.pickFiles() }.getOrElse { emptyList() }
      if (drafts.isEmpty()) {
        internal.update { it.copy(isPicking = false) }
        return@launch
      }
      val staged = container.itemAttachments.stage(drafts)
      val notice = rejectionNotice(staged.rejected)
      val savedId = internal.value.itemId
      if (savedId != null && staged.attachments.isNotEmpty()) {
        val ok = container.itemAttachments.attach(savedId, staged.attachments)
        if (!ok) {
          internal.update {
            it.copy(
              isPicking = false,
              attachmentNotice = "Could not attach the file. Nothing was kept.",
              attachmentNoticeIsError = true,
            )
          }
          return@launch
        }
        internal.update {
          it.copy(
            isPicking = false,
            stagedAttachments = emptyList(),
            attachmentNotice = notice ?: attachedMessage(staged.attachments.size),
            attachmentNoticeIsError = notice != null,
          )
        }
      } else {
        internal.update {
          it.copy(
            isPicking = false,
            stagedAttachments = it.stagedAttachments + staged.attachments,
            attachmentNotice = notice ?: attachedMessage(staged.attachments.size),
            attachmentNoticeIsError = notice != null,
          )
        }
      }
    }
  }

  fun removeAttachment(attachment: Attachment) {
    val current = internal.value
    if (attachment in current.stagedAttachments) {
      viewModelScope.launch {
        container.itemAttachments.discard(listOf(attachment))
        internal.update { it.copy(stagedAttachments = it.stagedAttachments - attachment) }
      }
      return
    }
    val id = current.itemId ?: return
    viewModelScope.launch {
      val ok = container.itemAttachments.remove(id, attachment.id)
      internal.update {
        it.copy(
          attachmentNotice = if (ok) "File removed" else "Could not remove the file",
          attachmentNoticeIsError = !ok,
        )
      }
    }
  }

  /**
   * Decodes image attachments for inline display. Runs off the main thread through the platform
   * hook, which is required to downsample; failures are cached as null so we never retry in a loop.
   */
  fun loadPreviews(platform: PlatformActions) {
    val missing = internal.value.allAttachments
      .filter { it.mimeType.startsWith("image/") }
      .map { it.localPath }
      .filterNot { internal.value.previews.containsKey(it) }
    if (missing.isEmpty()) return
    viewModelScope.launch {
      val decoded = withContext(Dispatchers.Default) {
        missing.associateWith { path -> runCatching { platform.loadImagePreview(path) }.getOrNull() }
      }
      internal.update { it.copy(previews = it.previews + decoded) }
    }
  }

  fun dismissAttachmentNotice() =
    internal.update { it.copy(attachmentNotice = null, attachmentNoticeIsError = false) }

  private fun attachedMessage(count: Int): String =
    if (count == 1) "1 file attached" else "$count files attached"

  /**
   * Deletes files staged for a note that was never saved, so the editor leaves nothing behind.
   * Runs on a NonCancellable job because the caller pops the back stack right after, which cancels
   * `viewModelScope` — a plain launch here would be cancelled before the files are removed.
   */
  fun discardStagedAttachments() {
    val staged = internal.value.stagedAttachments
    if (staged.isEmpty()) return
    viewModelScope.launch(NonCancellable) {
      container.itemAttachments.discard(staged)
    }
    internal.update { it.copy(stagedAttachments = emptyList()) }
  }

  private fun rejectionNotice(rejected: List<ItemAttachments.RejectedFile>): String? {
    if (rejected.isEmpty()) return null
    val first = rejected.first()
    val reason = when (first.reason) {
      ItemAttachments.RejectReason.TOO_LARGE -> "is larger than the size limit"
      ItemAttachments.RejectReason.EMPTY -> "is empty"
      ItemAttachments.RejectReason.UNREADABLE -> "could not be read"
    }
    return if (rejected.size == 1) {
      "${first.fileName} $reason"
    } else {
      "${rejected.size} files were skipped: ${first.fileName} $reason"
    }
  }

  fun dismissMessage() = internal.update { it.copy(message = null) }

  fun archive() = mutateLifecycle { container.itemActions.archive(it) }

  fun unarchive() = mutateLifecycle { container.itemActions.unarchive(it) }

  fun trash() = mutateLifecycle { container.itemActions.trash(it) }

  fun restore() = mutateLifecycle { container.itemActions.restore(it) }

  private fun mutateLifecycle(action: suspend (String) -> Boolean) {
    val id = internal.value.itemId ?: return
    viewModelScope.launch {
      val ok = action(id)
      internal.update { it.copy(message = if (ok) null else "Could not change this item") }
    }
  }

  /** Only available for an existing item; new unsaved items simply get discarded. */
  val savedItemIdOrNull: String? get() = lastSavedItemId
}

private fun Item.trashed(): Boolean = deletedAt != null

internal fun CaptureRejection.explain(): String = when (this) {
  CaptureRejection.EMPTY_PAYLOAD -> "Write something first."
  CaptureRejection.UNSUPPORTED_TYPE -> "This kind of content is not supported yet."
  CaptureRejection.INVALID_URL -> "That does not look like a web address."
  CaptureRejection.FILE_UNAVAILABLE -> "The file is no longer available. Try sharing it again."
  CaptureRejection.FILE_TOO_LARGE -> "That file is too large to keep in Tumpuk."
  CaptureRejection.STORAGE_UNAVAILABLE -> "Could not save to storage. Free up space and try again."
  CaptureRejection.UNKNOWN -> "Could not save. Nothing was stored."
}