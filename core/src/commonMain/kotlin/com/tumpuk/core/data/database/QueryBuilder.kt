package com.tumpuk.core.data.database

import androidx.room.RoomRawQuery
import androidx.sqlite.SQLiteStatement
import com.tumpuk.core.domain.SearchText
import com.tumpuk.core.model.ItemQuery
import com.tumpuk.core.model.ItemScope
import com.tumpuk.core.model.SortOrder

/**
 * Compiles an [ItemQuery] into a single parameterized SQL statement.
 *
 * Filtering by tag or collection uses `EXISTS` sub-queries instead of joins so that an item matched
 * by two collections is still returned once.
 */
object QueryBuilder {

  private const val BASE_COLUMNS = "i.*"

  fun build(query: ItemQuery): RoomRawQuery {
    val args = mutableListOf<Any?>()
    val where = StringBuilder()

    when (query.scope) {
      ItemScope.ACTIVE -> where.append("i.deletedAt IS NULL AND i.archivedAt IS NULL")
      ItemScope.ARCHIVED -> where.append("i.deletedAt IS NULL AND i.archivedAt IS NOT NULL")
      ItemScope.TRASHED -> where.append("i.deletedAt IS NOT NULL")
      ItemScope.ALL -> where.append("1 = 1")
    }

    if (query.favoriteOnly) where.append(" AND i.favorite = 1")

    if (query.types.isNotEmpty()) {
      val placeholders = query.types.joinToString(", ") { "?" }
      where.append(" AND i.type IN (").append(placeholders).append(")")
      query.types.sortedBy { it.name }.forEach { args.add(it.name) }
    }

    val normalized = query.normalizedText
    if (normalized != null) {
      val folded = SearchText.fold(normalized)
      where.append(" AND i.searchText LIKE ? ESCAPE '\\'")
      args.add("%" + escapeLike(folded) + "%")
    }

    if (query.tagIds.isNotEmpty()) {
      val placeholders = query.tagIds.joinToString(", ") { "?" }
      where.append(" AND EXISTS (SELECT 1 FROM item_tag it WHERE it.itemId = i.id AND it.tagId IN ($placeholders))")
      query.tagIds.sorted().forEach { args.add(it) }
    }

    if (query.collectionIds.isNotEmpty()) {
      val placeholders = query.collectionIds.joinToString(", ") { "?" }
      where.append(
        " AND EXISTS (SELECT 1 FROM collection_item ci WHERE ci.itemId = i.id AND ci.collectionId IN ($placeholders))",
      )
      query.collectionIds.sorted().forEach { args.add(it) }
    }

    val order = when (query.sort) {
      SortOrder.NEWEST_FIRST -> "i.createdAt DESC, i.id DESC"
      SortOrder.OLDEST_FIRST -> "i.createdAt ASC, i.id ASC"
      SortOrder.TITLE_ASCENDING -> "LOWER(i.title) ASC, i.createdAt DESC"
      SortOrder.TITLE_DESCENDING -> "LOWER(i.title) DESC, i.createdAt DESC"
    }

    val sql = StringBuilder("SELECT $BASE_COLUMNS FROM item i WHERE ")
      .append(where)
      .append(" ORDER BY ")
      .append(order)

    query.limit?.let {
      sql.append(" LIMIT ?")
      args.add(it)
    }
    if (query.offset > 0) {
      if (query.limit == null) {
        sql.append(" LIMIT -1")
      }
      sql.append(" OFFSET ?")
      args.add(query.offset)
    }

    val sqlText = sql.toString()
    return RoomRawQuery(sqlText) { statement: SQLiteStatement -> bind(statement, args) }
  }

  private fun bind(statement: SQLiteStatement, args: List<Any?>) {
    args.forEachIndexed { index, value ->
      val position = index + 1
      when (value) {
        null -> statement.bindNull(position)
        is String -> statement.bindText(position, value)
        is Int -> statement.bindLong(position, value.toLong())
        is Long -> statement.bindLong(position, value)
        is Boolean -> statement.bindLong(position, if (value) 1 else 0)
        else -> statement.bindText(position, value.toString())
      }
    }
  }

  /** Escapes LIKE wildcards so a literal `%` in a search phrase stays literal. */
  fun escapeLike(input: String): String {
    val out = StringBuilder(input.length)
    for (ch in input) {
      when (ch) {
        '\\', '%', '_' -> out.append('\\').append(ch)
        else -> out.append(ch)
      }
    }
    return out.toString()
  }
}
