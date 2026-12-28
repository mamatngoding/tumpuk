package com.tumpuk.ui.feature.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardOptions
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tumpuk.core.model.ItemType
import com.tumpuk.ui.designsystem.EmptyState
import com.tumpuk.ui.designsystem.Spacing
import com.tumpuk.ui.designsystem.TumpukIcons
import com.tumpuk.ui.feature.common.ItemRow
import com.tumpuk.ui.feature.inbox.InboxViewModel

/**
 * Global search across active, archived, and trashed items, with type filters.
 * The query itself runs in the database; this screen only renders the result stream.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
  viewModel: SearchViewModel,
  inboxViewModel: InboxViewModel,
  nowMillis: Long,
  onOpenItem: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val state by viewModel.state.collectAsStateWithLifecycle()

  Scaffold(
    modifier = modifier,
    topBar = {
      TopAppBar(
        title = {
          OutlinedTextField(
            value = state.query,
            onValueChange = viewModel::setQuery,
            placeholder = { Text("Search titles, text, links") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            trailingIcon = {
              if (state.query.isNotEmpty()) {
                IconButton(onClick = viewModel::clearQuery) {
                  Icon(TumpukIcons.Close, contentDescription = "Clear search")
                }
              }
            },
            modifier = Modifier.fillMaxWidth(),
          )
        },
      )
    },
  ) { padding ->
    Column(Modifier.fillMaxSize().padding(padding)) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState())
          .padding(horizontal = Spacing.lg, vertical = Spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
      ) {
        FilterChip(
          selected = ItemType.NOTE in state.types,
          onClick = { viewModel.toggleType(ItemType.NOTE) },
          label = { Text("Notes") },
        )
        FilterChip(
          selected = ItemType.LINK in state.types,
          onClick = { viewModel.toggleType(ItemType.LINK) },
          label = { Text("Links") },
        )
        FilterChip(
          selected = ItemType.IMAGE in state.types,
          onClick = { viewModel.toggleType(ItemType.IMAGE) },
          label = { Text("Images") },
        )
        if (state.tags.isNotEmpty()) {
          Text("Tags", style = MaterialTheme.typography.labelMedium)
          state.tags.forEach { tag ->
            FilterChip(
              selected = tag.id in state.selectedTags,
              onClick = { viewModel.toggleTag(tag.id) },
              label = { Text("#${tag.name}") },
            )
          }
        }
        if (state.collections.isNotEmpty()) {
          Text("Collections", style = MaterialTheme.typography.labelMedium)
          state.collections.forEach { collection ->
            FilterChip(
              selected = collection.id in state.selectedCollections,
              onClick = { viewModel.toggleCollection(collection.id) },
              label = { Text(collection.name) },
            )
          }
        }
        if (state.activeFilterCount > 0) {
          TextButton(onClick = viewModel::clearFilters) { Text("Clear") }
        }
      }

      when {
        state.isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          CircularProgressIndicator()
        }
        state.showPrompt -> EmptyState(
          title = "Search everything",
          message = "Look through notes, links, images, and files — including Archive.",
        )
        state.isEmptyResult -> EmptyState(
          title = "No matches",
          message = "Try a shorter word, or clear the filters.",
        )
        else -> LazyColumn(contentPadding = PaddingValues(bottom = Spacing.xxl)) {
          items(state.results, key = { it.id }) { item ->
            ItemRow(
              item = item,
              nowMillis = nowMillis,
              onClick = { onOpenItem(item.id) },
              onToggleFavorite = { inboxViewModel.toggleFavorite(item.id) },
            )
          }
        }
      }
    }
  }
}