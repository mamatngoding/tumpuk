package com.tumpuk.ui.feature.tags

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tumpuk.core.model.Tag
import com.tumpuk.ui.core.AppContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TagsUiState(
  val tags: List<Tag> = emptyList(),
  val counts: Map<String, Int> = emptyMap(),
  val draftName: String = "",
  val editingId: String? = null,
  val error: String? = null,
  val isLoading: Boolean = true,
) {
  val isEmpty: Boolean get() = !isLoading && tags.isEmpty()
}

class TagsViewModel(private val container: AppContainer) : ViewModel() {

  private val draft = MutableStateFlow(TagsUiState())

  val state: StateFlow<TagsUiState> = combine(
    container.tags.observeAll(),
    container.tags.observeCounts(),
    draft,
  ) { tags, counts, draftState ->
    draftState.copy(tags = tags, counts = counts, isLoading = false)
  }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TagsUiState())

  fun setDraftName(value: String) = draft.update { it.copy(draftName = value, error = null) }

  fun startEditing(tag: Tag) = draft.update { it.copy(editingId = tag.id, draftName = tag.name) }

  fun cancelEditing() = draft.update { it.copy(editingId = null, draftName = "") }

  fun submit() {
    val current = draft.value
    val name = current.draftName.trim()
    if (name.isEmpty()) {
      draft.update { it.copy(error = "Tag name cannot be empty") }
      return
    }
    viewModelScope.launch {
      val result = runCatching {
        if (current.editingId == null) {
          container.tags.create(name)
        } else {
          container.tags.rename(current.editingId, name)
        }
      }
      draft.update {
        if (result.isSuccess) it.copy(draftName = "", editingId = null)
        else it.copy(error = "A tag with that name already exists")
      }
    }
  }

  fun delete(id: String) {
    viewModelScope.launch { container.tags.delete(id) }
  }
}
