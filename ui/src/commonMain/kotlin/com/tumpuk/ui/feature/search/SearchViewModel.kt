package com.tumpuk.ui.feature.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tumpuk.core.domain.ListRequest
import com.tumpuk.core.model.Collection
import com.tumpuk.core.model.Item
import com.tumpuk.core.model.ItemScope
import com.tumpuk.core.model.ItemType
import com.tumpuk.core.model.Tag
import com.tumpuk.ui.core.AppContainer
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

data class SearchUiState(
  val query: String = "",
  val scope: ItemScope = ItemScope.ALL,
  val results: List<Item> = emptyList(),
  val tags: List<Tag> = emptyList(),
  val collections: List<Collection> = emptyList(),
  val types: Set<ItemType> = emptySet(),
  val selectedTags: Set<String> = emptySet(),
  val selectedCollections: Set<String> = emptySet(),
  val isLoading: Boolean = true,
) {
  val hasQuery: Boolean get() = query.isNotBlank()
  val showPrompt: Boolean get() = !hasQuery && types.isEmpty() && selectedTags.isEmpty() && selectedCollections.isEmpty()
  val isEmptyResult: Boolean get() = !isLoading && !showPrompt && results.isEmpty()
  val activeFilterCount: Int get() = types.size + selectedTags.size + selectedCollections.size
}

/**
 * Global search (ORG-004/ORG-005). Typing is debounced, then the query runs in the database against
 * the folded `searchText` column — never by loading rows into memory.
 */
@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class SearchViewModel(private val container: AppContainer) : ViewModel() {

  private val input = MutableStateFlow(SearchUiState())

  private val debouncedQuery = input
    .debounce { state -> if (state.query.isBlank()) 0L else 120L }

  private val resultsFlow = debouncedQuery
    .flatMapLatest { state ->
      container.itemLists.observe(
        ListRequest(
          scope = state.scope,
          searchText = state.query,
          types = state.types,
          tagIds = state.selectedTags,
          collectionIds = state.selectedCollections,
        ),
      )
    }

  val state: StateFlow<SearchUiState> = combine(
    resultsFlow,
    input,
    container.tags.observeAll(),
    container.collections.observeAll(),
  ) { results, inputState, tags, collections ->
    inputState.copy(results = results, tags = tags, collections = collections, isLoading = false)
  }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SearchUiState())

  fun setQuery(query: String) = input.update { it.copy(query = query) }

  fun setScope(scope: ItemScope) = input.update { it.copy(scope = scope) }

  fun toggleType(type: ItemType) = input.update {
    val types = it.types.toMutableSet()
    if (!types.add(type)) types.remove(type)
    it.copy(types = types)
  }

  fun toggleTag(tagId: String) = input.update {
    val tags = it.selectedTags.toMutableSet()
    if (!tags.add(tagId)) tags.remove(tagId)
    it.copy(selectedTags = tags)
  }

  fun toggleCollection(collectionId: String) = input.update {
    val collections = it.selectedCollections.toMutableSet()
    if (!collections.add(collectionId)) collections.remove(collectionId)
    it.copy(selectedCollections = collections)
  }

  fun clearFilters() = input.update {
    it.copy(types = emptySet(), selectedTags = emptySet(), selectedCollections = emptySet())
  }

  fun clearQuery() = input.update { it.copy(query = "") }
}
