package com.tumpuk.core.domain

import com.tumpuk.core.data.repository.ItemRepository
import com.tumpuk.core.model.Item
import com.tumpuk.core.model.ItemQuery
import com.tumpuk.core.model.ItemScope
import com.tumpuk.core.model.ItemType
import com.tumpuk.core.model.SortOrder
import kotlinx.coroutines.flow.Flow

/** A list request plus the filter/sort state the UI shows in its chips and menus. */
data class ListRequest(
  val scope: ItemScope = ItemScope.ACTIVE,
  val searchText: String = "",
  val types: Set<ItemType> = emptySet(),
  val favoriteOnly: Boolean = false,
  val tagIds: Set<String> = emptySet(),
  val collectionIds: Set<String> = emptySet(),
  val sort: SortOrder = SortOrder.NEWEST_FIRST,
) {
  fun toQuery(): ItemQuery = ItemQuery(
    text = searchText,
    scope = scope,
    types = types,
    favoriteOnly = favoriteOnly,
    tagIds = tagIds,
    collectionIds = collectionIds,
    sort = sort,
  )
}

class ItemLists(private val items: ItemRepository) {

  fun observe(request: ListRequest): Flow<List<Item>> = items.observe(request.toQuery())

  fun observeInbox(): Flow<List<Item>> = items.observe(ItemQuery.inbox())

  suspend fun inbox(): List<Item> = items.list(ItemQuery.inbox())

  suspend fun archived(): List<Item> = items.list(ItemQuery.archived())

  suspend fun trashed(): List<Item> = items.list(ItemQuery.trash())

  suspend fun search(text: String, scope: ItemScope = ItemScope.ACTIVE): List<Item> =
    items.list(ItemQuery(text = text, scope = scope))
}
