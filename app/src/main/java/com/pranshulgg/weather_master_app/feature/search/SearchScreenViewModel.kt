package com.pranshulgg.weather_master_app.feature.search

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pranshulgg.weather_master_app.R
import com.pranshulgg.weather_master_app.core.model.sources.Capability
import com.pranshulgg.weather_master_app.core.model.sources.SearchSource
import com.pranshulgg.weather_master_app.core.model.sources.getSourcesForCountry
import com.pranshulgg.weather_master_app.core.model.domain.location.Location
import com.pranshulgg.weather_master_app.core.model.domain.toAppException
import com.pranshulgg.weather_master_app.core.model.domain.toMessageRes
import com.pranshulgg.weather_master_app.core.model.sources.Source
import com.pranshulgg.weather_master_app.core.network.sources.search.geonames.GeoNamesTimezoneRepository
import com.pranshulgg.weather_master_app.core.prefs.AppPrefsState
import com.pranshulgg.weather_master_app.core.ui.snackbar.SnackbarManager
import com.pranshulgg.weather_master_app.data.provider.SearchRepositoryProvider
import com.pranshulgg.weather_master_app.data.repository.ApiKeysRepository
import com.pranshulgg.weather_master_app.data.repository.WeatherContextRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SearchScreenViewModel @Inject constructor(
    val repo: SearchRepositoryProvider,
    val weatherContextRepository: WeatherContextRepository,
    val geoNamesTimezoneRepository: GeoNamesTimezoneRepository,
    private val apiKeysRepo: ApiKeysRepository,
) : ViewModel() {

    var results by mutableStateOf<List<Location>>(emptyList())
        private set

    var loading by mutableStateOf(false)
        private set


    fun search(query: String) {
        val trimmed = query.trim()
        if (trimmed.isEmpty() || loading) return

        val selectedSource = _uiState.value.source

        viewModelScope.launch {
            loading = true
            val data = try {
                resolveSearch(trimmed, selectedSource)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                val appExpectation = e.toAppException()
                SnackbarManager.show(appExpectation.toMessageRes())
                return@launch
            } finally {
                loading = false
            }

            if (data.isEmpty()) {
                SnackbarManager.show(R.string.error_no_results_found)
            }

            results = data
        }
    }

    /**
     * Chinese input is routed to the Chinese city index first: it is the only
     * one that understands Chinese place names and it answers with Chinese
     * names as well. Anything it cannot find (or a non-CJK query) falls back to
     * the source the user picked.
     */
    private suspend fun resolveSearch(
        query: String,
        selectedSource: SearchSource
    ): List<Location> {
        if (selectedSource == SearchSource.CHINA) {
            return repo.getRepository(SearchSource.CHINA).search(query)
        }

        // The Chinese index understands both Chinese names and their pinyin
        // ("太原" / "taiyuan") and answers with Chinese names, so it is tried
        // first for every query. Anything it misses falls through to the source
        // the user picked, which keeps foreign cities working.
        val chinaResults = runCatching {
            repo.getRepository(SearchSource.CHINA).search(query)
        }.getOrDefault(emptyList())

        if (chinaResults.isNotEmpty()) return chinaResults

        return repo.getRepository(selectedSource).search(query)
    }


    fun saveLocation(
        location: Location?,
        onBack: () -> Unit,
        onReset: () -> Unit,
        weatherSource: Source
    ) {
        if (location == null) return

        viewModelScope.launch {
            try {
                val resolved = if (_uiState.value.source == SearchSource.GEO_NAMES) {
                    resolveGeoNamesLocation(location)
                } else {
                    location
                }
                val alertSource = if (Capability.ALERTS in weatherSource.capabilities) {
                    weatherSource
                } else {
                    getSourcesForCountry(resolved.countryCode?.uppercase())
                        .firstOrNull { Capability.ALERTS in it.capabilities }
                        ?: resolved.alertSource
                }
                // Keep air quality on the same source when it can provide it
                // (e.g. China serves the official CNEMC index), instead of
                // silently falling back to a global API.
                val airQualitySource =
                    if (Capability.AIR_QUALITY in weatherSource.capabilities) {
                        weatherSource
                    } else {
                        getSourcesForCountry(resolved.countryCode?.uppercase())
                            .firstOrNull { Capability.AIR_QUALITY in it.capabilities }
                            ?: resolved.airQualitySource
                    }
                weatherContextRepository.saveLocation(
                    resolved.copy(
                        source = weatherSource,
                        alertSource = alertSource,
                        airQualitySource = airQualitySource
                    )
                )
                onBack()
            } catch (e: Exception) {
                val appExpectation = e.toAppException()
                SnackbarManager.show(appExpectation.toMessageRes())
                onReset()
            }
        }
    }

    // For some reason geo names do not provide timezone in searchJson, which is annoying asf
    private suspend fun resolveGeoNamesLocation(location: Location): Location {
        val data = geoNamesTimezoneRepository.getTimeZone(location.latitude, location.longitude)
        check(!data?.timezone.isNullOrEmpty()) { "Timezone data missing for location: $location" }
        return location.copy(timezone = data.timezone)
    }

    private val _uiState = mutableStateOf(SearchUiState())
    val uiState: MutableState<SearchUiState> = _uiState

    fun updateQuery(query: String) {
        _uiState.value = _uiState.value.copy(query = query)
    }

    fun updateSource(source: SearchSource, prefs: AppPrefsState) {
        _uiState.value = _uiState.value.copy(source = source)
        prefs.setSearchSource(source)
    }

    fun showSearchSourcePickerSheet() {
        _uiState.value = _uiState.value.copy(isSearchSourcePickerSheetOpen = true)
    }


    fun hideSearchSourcePickerSheet() {
        _uiState.value = _uiState.value.copy(isSearchSourcePickerSheetOpen = false)
    }

    fun removeResults() {
        results = emptyList()
    }

    fun showWeatherSourcesForLocationSheet() {
        viewModelScope.launch {
            val apiKeys = apiKeysRepo.getAllApiKeys()

            _uiState.value = _uiState.value.copy(
                apiKeys = apiKeys,
                isWeatherSourcesForLocationSheetOpen = true
            )
        }
    }


    fun hideWeatherSourcesForLocationSheet() {
        _uiState.value = _uiState.value.copy(isWeatherSourcesForLocationSheetOpen = false)
    }
}