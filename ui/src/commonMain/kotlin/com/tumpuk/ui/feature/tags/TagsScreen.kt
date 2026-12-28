package com.tumpuk.ui.feature.tags

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tumpuk.ui.designsystem.EmptyState
import com.tumpuk.ui.designsystem.Spacing
import com.tumpuk.ui.designsystem.TumpukCard
import com.tumpuk.ui.designsystem.TumpukIcons

/** Tag management: create, rename, delete. Deleting a tag keeps every item that carried it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TagsScreen(
  viewModel: TagsViewModel,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val state by viewModel.state.collectAsStateWithLifecycle()

  Scaffold(
    modifier = modifier,
    topBar = {
      TopAppBar(
        title = { Text("Tags") },
        navigationIcon = {
          IconButton(onClick = onBack) { Icon(TumpukIcons.Back, contentDescription = "Back") }
        },
      )
    },
  ) { padding ->
    Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = Spacing.lg)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        modifier = Modifier.padding(vertical = Spacing.sm),
      ) {
        OutlinedTextField(
          value = state.draftName,
          onValueChange = viewModel::setDraftName,
          label = { Text(if (state.editingId == null) "New tag" else "Rename tag") },
          singleLine = true,
          isError = state.error != null,
          supportingText = state.error?.let { { Text(it) } },
          modifier = Modifier.weight(1f),
        )
        if (state.editingId != null) {
          TextButton(onClick = viewModel::cancelEditing) { Text("Cancel") }
        }
        Button(onClick = viewModel::submit, enabled = state.draftName.isNotBlank()) {
          Text(if (state.editingId == null) "Add" else "Save")
        }
      }

      if (state.isEmpty) {
        EmptyState(
          title = "No tags yet",
          message = "Tags let one item belong to several themes at once.",
        )
      } else {
        LazyColumn {
          items(state.tags, key = { it.id }) { tag ->
            TumpukCard(
              modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.xs),
            ) {
              Row(
                modifier = Modifier.padding(Spacing.md),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
              ) {
                Column(Modifier.weight(1f)) {
                  Text("#${tag.name}", style = MaterialTheme.typography.titleMedium)
                  val count = state.counts[tag.id] ?: 0
                  Text(
                    "$count item${if (count == 1) "" else "s"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                IconButton(onClick = { viewModel.startEditing(tag) }) {
                  Icon(TumpukIcons.Edit, contentDescription = "Rename ${tag.name}")
                }
                IconButton(onClick = { viewModel.delete(tag.id) }) {
                  Icon(TumpukIcons.Delete, contentDescription = "Delete ${tag.name}")
                }
              }
            }
          }
        }
      }
    }
  }
}
