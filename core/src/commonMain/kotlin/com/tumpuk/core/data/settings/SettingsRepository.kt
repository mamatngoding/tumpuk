package com.tumpuk.core.data.settings

import kotlinx.coroutines.flow.Flow

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** Sorting preference is separate from per-list state so it survives navigation. */
enum class DefaultSort { NEWEST_FIRST, OLDEST_FIRST, TITLE_ASCENDING, TITLE_DESCENDING }

/** User preferences. Kept apart from relational content data (PRD 10.3). */
data class AppSettings(
  val themeMode: ThemeMode = ThemeMode.SYSTEM,
  val dynamicColor: Boolean = true,
  val defaultSort: DefaultSort = DefaultSort.NEWEST_FIRST,
  val gridView: Boolean = false,
  val showLinkPreviews: Boolean = false,
  val onboardingCompleted: Boolean = false,
)

interface SettingsRepository {
  val settings: Flow<AppSettings>
  suspend fun current(): AppSettings
  suspend fun setThemeMode(mode: ThemeMode)
  suspend fun setDynamicColor(enabled: Boolean)
  suspend fun setDefaultSort(sort: DefaultSort)
  suspend fun setGridView(enabled: Boolean)
  suspend fun setShowLinkPreviews(enabled: Boolean)
  suspend fun setOnboardingCompleted(completed: Boolean)
}
