package com.tumpuk.ui.feature.inbox

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tumpuk.core.model.Item
import com.tumpuk.core.model.ItemScope
import com.tumpuk.core.model.ItemType
import com.tumpuk.core.model.SortOrder
import com.tumpuk.ui.designsystem.EmptyState
import com.tumpuk.ui.designsystem.Shapes
import com.tumpuk.ui.designsystem.Spacing
import com.tumpuk.ui.designsystem.StatusBanner
import com.tumpuk.ui.designsystem.TumpukIcons
import com.tumpuk.ui.feature.common.ItemRow

/**
 * Inbox / Archive / Trash / Favorites list.
 *
 * The screen is deliberately one composable for all four scopes: the only differences are the title,
 * the empty-state copy, and which row actions make sense.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ItemListScreen(
  viewModel: InboxViewModel,
  title: String,
  nowMillis: Long,
  onOpenItem: (String) -> Unit,
  onAdd: () -> Unit,
  modifier: Modifier = Modifier,
  emptyTitle: String = "Nothing here yet",
  emptyMessage: String = "Share a link or start a note. Tumpuk keeps it until you need it.",
) {
  val state by viewModel.state.collectAsStateWithLifecycle()
  val snackbar = remember { SnackbarHostState() }
  var sortMenuOpen by remember { mutableStateOf(false) }

  LaunchedEffect(state.message?.id) {
    val message = state.message ?: return@LaunchedEffect
    snackbar.showSnackbar(message.text)
    viewModel.dismissMessage()
  }

  Scaffold(
    modifier = modifier,
    snackbarHost = { SnackbarHost(snackbar) },
    topBar = {
      TopAppBar(
        title = {
          Text(
            if (state.isSelectionMode) "${state.selectedCount} selected" else title,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        },
        colors = TopAppBarDefaults.topAppBarColors(
          containerColor = MaterialTheme.colorScheme.surface,
        ),
        actions = {
          if (state.isSelectionMode) {
            IconButton(onClick = viewModel::selectAllVisible) {
              Icon(TumpukIcons.CheckCircle, contentDescription = "Select all")
            }
            IconButton(onClick = viewModel::clearSelection) {
              Icon(TumpukIcons.Close, contentDescription = "Clear selection")
            }
          } else {
            Box {
              IconButton(onClick = { sortMenuOpen = true }) {
                Icon(TumpukIcons.Sort, contentDescription = "Sort and filter")
              }
              DropdownMenu(expanded = sortMenuOpen, onDismissRequest = { sortMenuOpen = false }) {
                SortOption("Newest first", SortOrder.NEWEST_FIRST, state.request.sort, viewModel::setSort) {
                  sortMenuOpen = false
                }
                SortOption("Oldest first", SortOrder.OLDEST_FIRST, state.request.sort, viewModel::setSort) {
                  sortMenuOpen = false
                }
                SortOption("Title A–Z", SortOrder.TITLE_ASCENDING, state.request.sort, viewModel::setSort) {
                  sortMenuOpen = false
                }
                SortOption("Title Z–A", SortOrder.TITLE_DESCENDING, state.request.sort, viewModel::setSort) {
                  sortMenuOpen = false
                }
              }
            }
          }
        },
      )
    },
    floatingActionButton = {
      if (!state.isSelectionMode) {
        // Icon only: one obvious action, no wording that could be read as "save changes".
        FloatingActionButton(onClick = onAdd) {
          Icon(TumpukIcons.Add, contentDescription = "New note")
        }
      }
    },
  ) { padding ->
    Column(modifier = Modifier.fillMaxSize().padding(padding)) {
      if (state.errorMessage != null) {
        StatusBanner(
          message = state.errorMessage.orEmpty(),
          isError = true,
          modifier = Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.sm),
          action = {
            IconButton(onClick = viewModel::dismissError) {
              Icon(TumpukIcons.Close, contentDescription = "Dismiss error")
            }
          },
        )
      }
      FilterRow(viewModel = viewModel, state = state)

      when {
        state.isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          CircularProgressIndicator()
        }

        state.isEmpty -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          EmptyState(
            title = emptyTitle,
            message = emptyMessage,
            action = if (state.request.scope == ItemScope.ACTIVE) {
              { Button(onClick = onAdd) { Text("New note") } }
            } else {
              null
            },
          )
        }

        else -> LazyColumn(
          modifier = Modifier.fillMaxSize(),
          contentPadding = PaddingValues(bottom = Spacing.xxxl + Spacing.xxl),
        ) {
          items(state.items, key = { it.id }) { item ->
            ItemRow(
              item = item,
              nowMillis = nowMillis,
              selectionMode = state.isSelectionMode,
              selected = item.id in state.selectedIds,
              onClick = {
                if (state.isSelectionMode) viewModel.toggleSelection(item.id) else onOpenItem(item.id)
              },
              onLongClick = { viewModel.toggleSelection(item.id) },
              onToggleFavorite = { viewModel.toggleFavorite(item.id) },
            )
          }
        }
      }
    }
  }
}

@Composable
private fun FilterRow(viewModel: InboxViewModel, state: InboxUiState) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = Spacing.lg, vertical = Spacing.xs),
    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
  ) {
    FilterChip(
      selected = state.request.favoriteOnly,
      onClick = viewModel::toggleFavoriteOnly,
      label = { Text("Favorites") },
    )
    FilterChip(
      selected = ItemType.NOTE in state.request.types,
      onClick = { viewModel.toggleType(ItemType.NOTE) },
      label = { Text("Notes") },
    )
    FilterChip(
      selected = ItemType.LINK in state.request.types,
      onClick = { viewModel.toggleType(ItemType.LINK) },
      label = { Text("Links") },
    )
    if (state.request.favoriteOnly || state.request.types.isNotEmpty() ||
      state.request.tagIds.isNotEmpty() || state.request.collectionIds.isNotEmpty()
    ) {
      FilterChip(selected = false, onClick = viewModel::clearFilters, label = { Text("Clear") })
    }
  }
}

@Composable
private fun SortOption(
  label: String,
  order: SortOrder,
  current: SortOrder,
  onSelect: (SortOrder) -> Unit,
  onDismiss: () -> Unit,
) {
  DropdownMenuItem(
    text = { Text(if (order == current) "✓  $label" else label) },
    onClick = {
      onSelect(order)
      onDismiss()
    },
  )
}

/** Bulk action bar shown while items are selected. */
@Composable
fun BulkActionBar(
  state: InboxUiState,
  onFavorite: () -> Unit,
  onArchive: () -> Unit,
  onTrash: () -> Unit,
  onRestore: () -> Unit,
  modifier: Modifier = Modifier,
) {
  if (!state.isSelectionMode) return
  Row(
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = Spacing.lg, vertical = Spacing.sm),
    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    IconButton(onClick = onFavorite) {
      Icon(TumpukIcons.Favorite, contentDescription = "Favorite selected items")
    }
    IconButton(onClick = onArchive) {
      Icon(TumpukIcons.Archive, contentDescription = "Archive selected items")
    }
    if (state.request.scope == ItemScope.TRASHED) {
      IconButton(onClick = onRestore) {
        Icon(TumpukIcons.Refresh, contentDescription = "Restore selected items")
      }
    } else {
      IconButton(onClick = onTrash) {
        Icon(TumpukIcons.Delete, contentDescription = "Move selected items to Trash")
      }
    }
  }
}

/** Convenience wrapper used by navigation for the Favorites destination. */
@Composable
fun FavoritesScreen(
  viewModel: InboxViewModel,
  nowMillis: Long,
  onOpenItem: (String) -> Unit,
  onAdd: () -> Unit,
) {
  ItemListScreen(
    viewModel = viewModel,
    title = "Favorites",
    nowMillis = nowMillis,
    onOpenItem = onOpenItem,
    onAdd = onAdd,
    emptyTitle = "No favorites yet",
    emptyMessage = "Tap the heart on an item to keep it close.",
  )
}

/** Placeholder-safe helper so screens can render an empty list without state plumbing. */
internal fun List<Item>.previewIds(): List<String> = map { it.id }