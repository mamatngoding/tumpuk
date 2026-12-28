package com.tumpuk.ui.feature.inbox

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tumpuk.core.data.settings.DefaultSort
import com.tumpuk.core.domain.BulkResult
import com.tumpuk.core.domain.ListRequest
import com.tumpuk.core.model.Collection
import com.tumpuk.core.model.Item
import com.tumpuk.core.model.ItemScope
import com.tumpuk.core.model.ItemType
import com.tumpuk.core.model.SortOrder
import com.tumpuk.core.model.Tag
import com.tumpuk.ui.core.AppContainer
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Everything the Inbox screen renders. Loading, empty, error and success are mutually explicit. */
data class InboxUiState(
  val isLoading: Boolean = true,
  val items: List<Item> = emptyList(),
  val request: ListRequest = ListRequest(),
  val tags: List<Tag> = emptyList(),
  val tagCounts: Map<String, Int> = emptyMap(),
  val collections: List<Collection> = emptyList(),
  val selectedIds: Set<String> = emptySet(),
  val message: UiMessage? = null,
  val errorMessage: String? = null,
) {
  val isEmpty: Boolean get() = !isLoading && items.isEmpty() && errorMessage == null
  val isSelectionMode: Boolean get() = selectedIds.isNotEmpty()
  val selectedCount: Int get() = selectedIds.size
}

/** A transient message plus whether it represents a failure. */
data class UiMessage(val text: String, val isError: Boolean = false, val id: Long = 0)

@OptIn(ExperimentalCoroutinesApi::class)
class InboxViewModel(
  private val container: AppContainer,
  initialScope: ItemScope = ItemScope.ACTIVE,
) : ViewModel() {

  private val request = MutableStateFlow(ListRequest(scope = initialScope))
  private val selection = MutableStateFlow<Set<String>>(emptySet())
  private val message = MutableStateFlow<UiMessage?>(null)
  private val errorMessage = MutableStateFlow<String?>(null)
  private var messageCounter = 0L

  private val itemFlow = request
    .flatMapLatest { container.itemLists.observe(it) }
    .catch { error ->
      errorMessage.value = "Could not load items. Pull to refresh or reopen the app."
      emit(emptyList())
    }

  private val taxonomyFlow = combine(
    container.tags.observeAll(),
    container.tags.observeCounts(),
    container.collections.observeAll(),
  ) { tags, counts, collections -> Triple(tags, counts, collections) }

  /** Intermediate bundle for the combine chain; a typed holder avoids unchecked casts. */
  private data class InboxInputs(
    val items: List<Item>,
    val request: ListRequest,
    val tags: List<Tag>,
    val tagCounts: Map<String, Int>,
    val collections: List<Collection>,
    val selectedIds: Set<String>,
    val message: UiMessage?,
    val errorMessage: String?,
  )

  private val contentFlow = combine(itemFlow, request) { items, listRequest -> items to listRequest }
  private val selectionFlow = combine(taxonomyFlow, selection) { taxonomy, selected ->
    Triple(taxonomy.first, taxonomy.second, taxonomy.third) to selected
  }
  private val statusFlow = combine(message, errorMessage) { msg, error -> msg to error }

  private val inputs: Flow<InboxInputs> = combine(
    combine(contentFlow, selectionFlow) { itemsAndRequest, taxonomyAndSelection ->
      val (items, listRequest) = itemsAndRequest
      val (taxonomy, selected) = taxonomyAndSelection
      InboxInputs(
        items = items,
        request = listRequest,
        tags = taxonomy.first,
        tagCounts = taxonomy.second,
        collections = taxonomy.third,
        selectedIds = selected,
        message = null,
        errorMessage = null,
      )
    },
    statusFlow,
  ) { partial, status ->
    partial.copy(message = status.first, errorMessage = status.second)
  }

  val state: StateFlow<InboxUiState> = inputs
    .map { input ->
      InboxUiState(
        isLoading = false,
        items = input.items,
        request = input.request,
        tags = input.tags,
        tagCounts = input.tagCounts,
        collections = input.collections,
        selectedIds = input.selectedIds,
        message = input.message,
        errorMessage = input.errorMessage,
      )
    }
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), InboxUiState())

  init {
    viewModelScope.launch {
      container.settings.settings.collect { settings ->
        val sort = settings.defaultSort.toSortOrder()
        request.update { current ->
          if (current.sort == SortOrder.NEWEST_FIRST) current.copy(sort = sort) else current
        }
      }
    }
  }

  fun setScope(scope: ItemScope) = updateRequest { it.copy(scope = scope) }

  fun setSearchText(text: String) = updateRequest { it.copy(searchText = text) }

  fun toggleType(type: ItemType) = updateRequest {
    val types = it.types.toMutableSet()
    if (!types.add(type)) types.remove(type)
    it.copy(types = types)
  }

  fun toggleFavoriteOnly() = updateRequest { it.copy(favoriteOnly = !it.favoriteOnly) }

  fun toggleTag(tagId: String) = updateRequest {
    val ids = it.tagIds.toMutableSet()
    if (!ids.add(tagId)) ids.remove(tagId)
    it.copy(tagIds = ids)
  }

  fun toggleCollection(collectionId: String) = updateRequest {
    val ids = it.collectionIds.toMutableSet()
    if (!ids.add(collectionId)) ids.remove(collectionId)
    it.copy(collectionIds = ids)
  }

  fun setSort(sort: SortOrder) = updateRequest { it.copy(sort = sort) }

  fun clearFilters() = updateRequest {
    it.copy(favoriteOnly = false, types = emptySet(), tagIds = emptySet(), collectionIds = emptySet())
  }

  fun toggleFavorite(id: String) {
    val current = state.value.items.firstOrNull { it.id == id } ?: return
    viewModelScope.launch {
      val ok = container.itemActions.setFavorite(id, !current.isFavorite)
      notify(if (ok) (if (current.isFavorite) "Removed from Favorites" else "Added to Favorites") else FAILED_FAVORITE, !ok)
    }
  }

  fun archive(id: String) = act(id, "Moved to Archive", "Could not archive") { container.itemActions.archive(it) }

  fun unarchive(id: String) = act(id, "Restored to Inbox", "Could not unarchive") { container.itemActions.unarchive(it) }

  fun trash(id: String) = act(id, "Moved to Trash", "Could not move to Trash") { container.itemActions.trash(it) }

  fun restore(id: String) = act(id, "Restored", "Could not restore", withAttachments = false) { container.itemActions.restore(it) }

  /** Deletes an item and, only after the row is gone, its managed attachment files. */
  fun permanentlyDelete(id: String) {
    viewModelScope.launch {
      val item = container.items.findById(id)
      if (item == null) {
        notify("Item no longer exists", isError = true)
        return@launch
      }
      container.items.deletePermanently(listOf(id))
      val stillThere = container.items.findById(id) != null
      if (stillThere) {
        notify("Could not delete item", isError = true)
        return@launch
      }
      item.attachments.forEach { container.store.delete(it.localPath) }
      notify("Deleted permanently")
    }
  }

  fun toggleSelection(id: String) = selection.update {
    val selected = it.toMutableSet()
    if (!selected.add(id)) selected.remove(id)
    selected
  }

  fun clearSelection() { selection.value = emptySet() }

  fun selectAllVisible() { selection.value = state.value.items.map { it.id }.toSet() }

  fun bulkFavorite(favorite: Boolean) = runBulk(if (favorite) "added to Favorites" else "removed from Favorites") {
    container.bulkActions.setFavorite(it, favorite)
  }

  fun bulkArchive() = runBulk("archived") { container.bulkActions.archive(it) }

  fun bulkTrash() = runBulk("moved to Trash") { container.bulkActions.trash(it) }

  fun bulkRestore() = runBulk("restored") { container.bulkActions.restore(it) }

  fun bulkAddTag(tagId: String) = runBulk("tagged") { container.bulkActions.addTag(it, tagId) }

  fun dismissMessage() { message.value = null }

  fun dismissError() { errorMessage.value = null }

  private fun act(
    id: String,
    successMessage: String,
    failureMessage: String,
    withAttachments: Boolean = false,
    action: suspend (String) -> Boolean,
  ) {
    viewModelScope.launch {
      val ok = action(id)
      notify(if (ok) successMessage else failureMessage, isError = !ok)
    }
  }

  private fun runBulk(verb: String, action: suspend (List<String>) -> BulkResult) {
    val ids = selection.value.toList()
    if (ids.isEmpty()) return
    viewModelScope.launch {
      val result = action(ids)
      selection.value = emptySet()
      if (result.isFullSuccess) {
        notify("${result.succeeded.size} item(s) $verb")
      } else {
        notify("${result.succeeded.size} $verb, ${result.failed.size} failed", isError = true)
      }
    }
  }

  private fun notify(text: String, isError: Boolean = false) {
    messageCounter += 1
    message.value = UiMessage(text = text, isError = isError, id = messageCounter)
  }

  private fun updateRequest(transform: (ListRequest) -> ListRequest) {
    request.update(transform)
  }

  private companion object {
    const val FAILED_FAVORITE = "Could not update favorite"
  }
}

internal fun DefaultSort.toSortOrder(): SortOrder = when (this) {
  DefaultSort.NEWEST_FIRST -> SortOrder.NEWEST_FIRST
  DefaultSort.OLDEST_FIRST -> SortOrder.OLDEST_FIRST
  DefaultSort.TITLE_ASCENDING -> SortOrder.TITLE_ASCENDING
  DefaultSort.TITLE_DESCENDING -> SortOrder.TITLE_DESCENDING
}
