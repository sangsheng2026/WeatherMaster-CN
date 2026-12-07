package com.pranshulgg.weather_master_app.core.network.sources.weather.china.json


data class ChinaLocationJson(
    val key: String? = null,
    val locationKey: String? = null,
    /**
     * Present on the reverse lookup (`location/city/geo`) and on the city
     * search; it carries the localised place name, e.g. "杏花岭".
     */
    val name: String? = null,
    val affiliation: String? = null,
    val latitude: String? = null,
    val longitude: String? = null
)