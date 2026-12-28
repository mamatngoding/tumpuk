package com.tumpuk.ui.feature.common

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tumpuk.core.model.Item
import com.tumpuk.core.model.ItemType
import com.tumpuk.ui.core.Formatting
import com.tumpuk.ui.designsystem.ItemTypeBadge
import com.tumpuk.ui.designsystem.Shapes
import com.tumpuk.ui.designsystem.Spacing
import com.tumpuk.ui.designsystem.TumpukIcons
import com.tumpuk.ui.designsystem.TumpukTheme

/**
 * One row in the Inbox, Archive, Trash and search results.
 *
 * The row never decides anything: it renders an [Item] and forwards taps. Long press enters
 * selection mode, which is the affordance the bulk-action bar listens to.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ItemRow(
  item: Item,
  nowMillis: Long,
  onClick: () -> Unit,
  onToggleFavorite: () -> Unit,
  modifier: Modifier = Modifier,
  selectionMode: Boolean = false,
  selected: Boolean = false,
  onLongClick: (() -> Unit)? = null,
) {
  Surface(
    modifier = modifier
      .fillMaxWidth()
      .combinedClickable(
        onClick = onClick,
        onLongClick = onLongClick,
      ),
    color = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface,
    shape = RoundedCornerShape(0.dp),
  ) {
    Column {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = Spacing.lg, vertical = Spacing.md),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
      ) {
        if (selectionMode) {
          Checkbox(checked = selected, onCheckedChange = { onClick() })
        }
        Column(modifier = Modifier.weight(1f)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
          ) {
            ItemTypeBadge(item.type)
            if (item.isTrashed) {
              Text(
                "Trash",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error,
              )
            }
            Spacer(Modifier.weight(1f))
            Text(
              text = Formatting.relative(item.createdAt, nowMillis),
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Spacer(Modifier.height(Spacing.xs))
          Text(
            text = item.title.ifBlank { fallbackTitle(item) },
            style = MaterialTheme.typography.titleMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
          val subtitle = subtitleFor(item)
          if (subtitle != null) {
            Spacer(Modifier.height(Spacing.xxs))
            Text(
              text = subtitle,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = if (item.type == ItemType.NOTE) 3 else 2,
              overflow = TextOverflow.Ellipsis,
              fontStyle = if (item.type == ItemType.NOTE) FontStyle.Normal else FontStyle.Normal,
            )
          }
          if (item.tags.isNotEmpty()) {
            Spacer(Modifier.height(Spacing.xs))
            Text(
              text = item.tags.joinToString("  ") { "#${it.name}" },
              style = MaterialTheme.typography.labelSmall,
              color = TumpukTheme.extra.highlight.let { MaterialTheme.colorScheme.primary },
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
        IconButton(onClick = onToggleFavorite, modifier = Modifier.size(40.dp)) {
          Icon(
            imageVector = if (item.isFavorite) TumpukIcons.Favorite else TumpukIcons.FavoriteBorder,
            contentDescription = if (item.isFavorite) "Remove from favorites" else "Add to favorites",
            tint = if (item.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
          )
        }
      }
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
    }
  }
}

private fun fallbackTitle(item: Item): String = when (item.type) {
  ItemType.LINK -> Formatting.hostOf(item.url.orEmpty())
  ItemType.IMAGE -> item.attachments.firstOrNull()?.fileName ?: "Image"
  ItemType.FILE -> item.attachments.firstOrNull()?.fileName ?: "File"
  ItemType.NOTE -> "Untitled note"
  ItemType.TEXT -> "Untitled note"
}

private fun subtitleFor(item: Item): String? {
  val content = item.content
  if (!content.isNullOrBlank()) return content
  val url = item.url
  if (url != null) return Formatting.hostOf(url)
  if (item.attachments.isNotEmpty()) return item.attachments.joinToString(", ") { it.fileName }
  return null
}
