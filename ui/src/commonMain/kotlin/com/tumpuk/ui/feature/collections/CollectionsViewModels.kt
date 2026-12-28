package com.tumpuk.ui.feature.collections

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tumpuk.core.data.repository.CollectionRepository
import com.tumpuk.core.model.Collection
import com.tumpuk.core.domain.ListRequest
import com.tumpuk.core.model.Item
import com.tumpuk.core.model.ItemScope
import com.tumpuk.ui.core.AppContainer
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CollectionsUiState(
  val isLoading: Boolean = true,
  val collections: List<Collection> = emptyList(),
  val editorOpen: Boolean = false,
  val editingId: String? = null,
  val draftName: String = "",
  val draftDescription: String = "",
  val error: String? = null,
) {
  val isEmpty: Boolean get() = !isLoading && collections.isEmpty()
  val canSubmit: Boolean get() = draftName.isNotBlank()
}

data class CollectionDetailUiState(
  val isLoading: Boolean = true,
  val collection: Collection? = null,
  val items: List<Item> = emptyList(),
  val message: String? = null,
) {
  val isEmpty: Boolean get() = !isLoading && items.isEmpty()
}

class CollectionsViewModel(private val container: AppContainer) : ViewModel() {

  private val draft = MutableStateFlow(CollectionsUiState())

  val state: StateFlow<CollectionsUiState> = combine(
    container.collections.observeAll(),
    draft,
  ) { collections, draftState ->
    draftState.copy(isLoading = false, collections = collections)
  }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CollectionsUiState())

  fun openCreate() = draft.update {
    it.copy(editorOpen = true, editingId = null, draftName = "", draftDescription = "", error = null)
  }

  fun openEdit(collection: Collection) = draft.update {
    it.copy(
      editorOpen = true,
      editingId = collection.id,
      draftName = collection.name,
      draftDescription = collection.description.orEmpty(),
      error = null,
    )
  }

  fun closeEditor() = draft.update { it.copy(editorOpen = false, error = null) }

  fun setName(value: String) = draft.update { it.copy(draftName = value, error = null) }

  fun setDescription(value: String) = draft.update { it.copy(draftDescription = value) }

  fun submit() {
    val current = draft.value
    if (!current.canSubmit) {
      draft.update { it.copy(error = "Give the collection a name") }
      return
    }
    viewModelScope.launch {
      val result = runCatching {
        if (current.editingId == null) {
          container.collections.create(current.draftName, current.draftDescription)
        } else {
          container.collections.update(current.editingId, current.draftName, current.draftDescription)
        }
      }
      draft.update {
        if (result.isSuccess) it.copy(editorOpen = false, draftName = "", draftDescription = "")
        else it.copy(error = "Could not save the collection")
      }
    }
  }

  fun delete(id: String) {
    viewModelScope.launch { container.collections.delete(id) }
  }
}

@OptIn(ExperimentalCoroutinesApi::class)
class CollectionDetailViewModel(
  private val container: AppContainer,
  private val collectionId: String,
) : ViewModel() {

  private val message = MutableStateFlow<String?>(null)

  val state: StateFlow<CollectionDetailUiState> = combine(
    container.collections.observeById(collectionId),
    container.itemLists.observe(
      ListRequest(scope = ItemScope.ALL, collectionIds = setOf(collectionId)),
    ),
    message,
  ) { collection, items, message ->
    CollectionDetailUiState(
      isLoading = false,
      collection = collection,
      items = items,
      message = message,
    )
  }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CollectionDetailUiState())

  fun removeItem(itemId: String) {
    viewModelScope.launch {
      container.collections.removeItem(collectionId, itemId)
      message.value = "Removed from collection"
    }
  }

  fun dismissMessage() { message.value = null }

  fun rename(name: String) {
    viewModelScope.launch {
      container.collections.update(collectionId, name, state.value.collection?.description)
    }
  }
}
