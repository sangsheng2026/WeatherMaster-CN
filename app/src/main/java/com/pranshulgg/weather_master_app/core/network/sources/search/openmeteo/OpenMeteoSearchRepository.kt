package com.pranshulgg.weather_master_app.core.network.sources.search.openmeteo

import com.pranshulgg.weather_master_app.core.model.domain.location.Location
import com.pranshulgg.weather_master_app.data.local.mapper.locations.toDomain
import com.pranshulgg.weather_master_app.data.repository.data.SearchRepository
import javax.inject.Inject

class OpenMeteoSearchRepository @Inject constructor(
    private val api: OpenMeteoSearchApi
) : SearchRepository {

    override suspend fun search(query: String): List<Location> {

        val trimmed = query.trim()
        if (trimmed.isEmpty()) return emptyList()

        // The geocoding index only matches an input in the language it is
        // queried with, so a Chinese place name needs `language=zh`. Non-CJK
        // queries keep the original English behaviour, and a Chinese query that
        // finds nothing retries in English so pinyin still works.
        val isCjk = trimmed.any(::isCjkChar)

        val primaryLanguage = if (isCjk) "zh" else "en"

        val primaryDomain = api.search(trimmed, language = primaryLanguage)
            .body()
            ?.toDomain()
            .orEmpty()

        if (primaryDomain.isNotEmpty()) return primaryDomain
        if (!isCjk) return emptyList()

        // Chinese query, nothing found in the Chinese index: try the English one.
        return api.search(trimmed, language = "en").body()?.toDomain().orEmpty()
    }

    private companion object {
        fun isCjkChar(c: Char): Boolean {
            val code = c.code
            return code in 0x3400..0x4DBF || // CJK Unified Ideographs Extension A
                    code in 0x4E00..0x9FFF || // CJK Unified Ideographs
                    code in 0xF900..0xFAFF || // CJK Compatibility Ideographs
                    code in 0x3040..0x30FF    // Hiragana / Katakana
        }
    }
}