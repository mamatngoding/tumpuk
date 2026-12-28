package com.tumpuk.app.settings

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.tumpuk.core.data.settings.AppSettings
import com.tumpuk.core.data.settings.DefaultSort
import com.tumpuk.core.data.settings.SettingsRepository
import com.tumpuk.core.data.settings.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "tumpuk_settings")

/** Preferences via DataStore. Separate from the relational database by design (PRD 10.3). */
class DataStoreSettingsRepository(private val context: Context) : SettingsRepository {

  override val settings: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
    AppSettings(
      themeMode = prefs[KEY_THEME]?.let { stored ->
        ThemeMode.entries.firstOrNull { it.name == stored }
      } ?: ThemeMode.SYSTEM,
      dynamicColor = prefs[KEY_DYNAMIC_COLOR] ?: true,
      defaultSort = prefs[KEY_SORT]?.let { stored ->
        DefaultSort.entries.firstOrNull { it.name == stored }
      } ?: DefaultSort.NEWEST_FIRST,
      gridView = prefs[KEY_GRID] ?: false,
      showLinkPreviews = prefs[KEY_PREVIEWS] ?: false,
      onboardingCompleted = prefs[KEY_ONBOARDING] ?: false,
    )
  }

  override suspend fun current(): AppSettings = settings.first()

  override suspend fun setThemeMode(mode: ThemeMode) {
    context.settingsDataStore.edit { it[KEY_THEME] = mode.name }
  }

  override suspend fun setDynamicColor(enabled: Boolean) {
    context.settingsDataStore.edit { it[KEY_DYNAMIC_COLOR] = enabled }
  }

  override suspend fun setDefaultSort(sort: DefaultSort) {
    context.settingsDataStore.edit { it[KEY_SORT] = sort.name }
  }

  override suspend fun setGridView(enabled: Boolean) {
    context.settingsDataStore.edit { it[KEY_GRID] = enabled }
  }

  override suspend fun setShowLinkPreviews(enabled: Boolean) {
    context.settingsDataStore.edit { it[KEY_PREVIEWS] = enabled }
  }

  override suspend fun setOnboardingCompleted(completed: Boolean) {
    context.settingsDataStore.edit { it[KEY_ONBOARDING] = completed }
  }

  private companion object {
    val KEY_THEME = stringPreferencesKey("theme_mode")
    val KEY_DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
    val KEY_SORT = stringPreferencesKey("default_sort")
    val KEY_GRID = booleanPreferencesKey("grid_view")
    val KEY_PREVIEWS = booleanPreferencesKey("link_previews")
    val KEY_ONBOARDING = booleanPreferencesKey("onboarding_completed")
  }
}
