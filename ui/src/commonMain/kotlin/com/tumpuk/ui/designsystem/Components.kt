package com.tumpuk.ui.designsystem

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tumpuk.core.model.Item
import com.tumpuk.core.model.ItemType

/** Section heading used inside settings and detail screens. */
@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier) {
  Text(
    text = text,
    style = MaterialTheme.typography.labelLarge,
    color = MaterialTheme.colorScheme.primary,
    modifier = modifier.padding(horizontal = Spacing.lg, vertical = Spacing.sm),
  )
}

/** A rounded, low-contrast container used for grouped content. */
@Composable
fun TumpukCard(
  modifier: Modifier = Modifier,
  content: @Composable () -> Unit,
) {
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(Shapes.lg),
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    tonalElevation = 0.dp,
    content = content,
  )
}

/** Small pill used for tags, counts, and type labels. */
@Composable
fun TumpukPill(
  text: String,
  modifier: Modifier = Modifier,
  color: Color = MaterialTheme.colorScheme.secondaryContainer,
  contentColor: Color = MaterialTheme.colorScheme.onSecondaryContainer,
  icon: ImageVector? = null,
) {
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(Shapes.pill),
    color = color,
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
      modifier = Modifier.padding(horizontal = Spacing.sm, vertical = Spacing.xxs),
    ) {
      if (icon != null) {
        Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(14.dp))
      }
      Text(text, style = MaterialTheme.typography.labelMedium, color = contentColor)
    }
  }
}

/** Type badge that never relies on colour alone: it always carries a label. */
@Composable
fun ItemTypeBadge(type: ItemType, modifier: Modifier = Modifier) {
  val colors = TumpukTheme.extra
  val presentation = typePresentation(type, colors)
  TumpukPill(
    text = presentation.label,
    icon = presentation.icon,
    color = presentation.container,
    contentColor = presentation.onContainer,
    modifier = modifier,
  )
}

@androidx.compose.runtime.Immutable
data class TypePresentation(
  val label: String,
  val icon: ImageVector,
  val container: Color,
  val onContainer: Color,
)

/** Central place that decides how an item type looks. */
@Composable
fun typePresentation(type: ItemType, colors: TumpukColors): TypePresentation {
  val scheme = MaterialTheme.colorScheme
  return when (type) {
    ItemType.LINK -> TypePresentation(
      label = "Link",
      icon = TumpukIcons.Link,
      container = scheme.surfaceContainerHigh,
      onContainer = colors.link,
    )
    ItemType.NOTE -> TypePresentation(
      label = "Note",
      icon = TumpukIcons.Note,
      container = scheme.secondaryContainer,
      onContainer = scheme.onSecondaryContainer,
    )
    // Legacy rows from before the single-editor change still carry TEXT; show them as notes.
    ItemType.TEXT -> TypePresentation(
      label = "Note",
      icon = TumpukIcons.Note,
      container = scheme.secondaryContainer,
      onContainer = scheme.onSecondaryContainer,
    )
    ItemType.IMAGE -> TypePresentation(
      label = "Image",
      icon = TumpukIcons.Image,
      container = scheme.tertiaryContainer,
      onContainer = scheme.onTertiaryContainer,
    )
    ItemType.FILE -> TypePresentation(
      label = "File",
      icon = TumpukIcons.File,
      container = scheme.surfaceContainerHigh,
      onContainer = colors.file,
    )
  }
}

/**
 * Empty state with a call to action. PRD 13.2 requires empty states to teach the next useful step
 * rather than just showing an illustration.
 */
@Composable
fun EmptyState(
  title: String,
  message: String,
  modifier: Modifier = Modifier,
  action: (@Composable () -> Unit)? = null,
) {
  Column(
    modifier = modifier.fillMaxWidth().padding(Spacing.xl),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(Spacing.sm),
  ) {
    Box(
      modifier = Modifier
        .size(64.dp)
        .background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(Shapes.xl)),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        TumpukIcons.Inbox,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(28.dp),
      )
    }
    Text(title, style = MaterialTheme.typography.titleMedium)
    Text(
      message,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.semantics { contentDescription = message },
    )
    if (action != null) {
      Spacer(Modifier.height(Spacing.xs))
      action()
    }
  }
}

/** Inline message used for errors and honest partial-failure reports. */
@Composable
fun StatusBanner(
  message: String,
  isError: Boolean,
  modifier: Modifier = Modifier,
  action: (@Composable () -> Unit)? = null,
) {
  val colors = TumpukTheme.extra
  val container = animateColorAsState(
    if (isError) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
  ).value
  val content = if (isError) MaterialTheme.colorScheme.onErrorContainer else colors.success
  Surface(modifier = modifier.fillMaxWidth(), shape = RoundedCornerShape(Shapes.md), color = container) {
    Row(
      modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.sm),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
      Icon(
        if (isError) TumpukIcons.Warning else TumpukIcons.Check,
        contentDescription = null,
        tint = content,
        modifier = Modifier.size(18.dp),
      )
      Text(
        message,
        style = MaterialTheme.typography.bodyMedium,
        color = content,
        modifier = Modifier.weight(1f),
      )
      action?.invoke()
    }
  }
}

/** Compact one-line item preview used by collection and search results. */
@Composable
fun ItemPreviewLine(item: Item, modifier: Modifier = Modifier) {
  Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
    Text(
      text = item.title.ifBlank { item.url ?: "(untitled)" },
      style = MaterialTheme.typography.bodyMedium,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f),
    )
    Text(
      text = item.type.name.lowercase(),
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.clearAndSetSemantics { },
    )
  }
}
