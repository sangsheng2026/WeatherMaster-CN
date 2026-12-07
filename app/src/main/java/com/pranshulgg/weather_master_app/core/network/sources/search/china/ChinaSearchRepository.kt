package com.pranshulgg.weather_master_app.core.network.sources.search.china

import com.pranshulgg.weather_master_app.core.model.domain.location.Location
import com.pranshulgg.weather_master_app.core.network.sources.weather.china.ChinaApi
import com.pranshulgg.weather_master_app.data.local.mapper.locations.toDomain
import com.pranshulgg.weather_master_app.data.repository.data.SearchRepository
import javax.inject.Inject

/**
 * China-first city search backed by the Xiaomi weather endpoint. Accepts a
 * Chinese name (or pinyin) and returns Chinese place names together with the
 * province they belong to.
 */
class ChinaSearchRepository @Inject constructor(
    private val api: ChinaApi
) : SearchRepository {

    override suspend fun search(query: String): List<Location> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return emptyList()

        val response = api.searchCity(trimmed)

        return response.body().orEmpty().toDomain()
    }
}