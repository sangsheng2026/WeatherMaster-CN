package com.pranshulgg.weather_master_app.core.network.sources.search.china.json

/**
 * One row of `wtr-v3/location/city/search`, the city search the stock MIUI
 * weather app uses. It is the only endpoint we found that accepts a Chinese
 * query and answers with Chinese names, which is what the China build needs.
 */
data class ChinaCitySearchJson(
    val affiliation: String? = null,
    val key: String? = null,
    val latitude: String? = null,
    val locationKey: String? = null,
    val longitude: String? = null,
    val name: String? = null,
    val status: Int? = null,
    val timeZoneShift: Int? = null
)