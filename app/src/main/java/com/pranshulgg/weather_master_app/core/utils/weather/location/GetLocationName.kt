package com.pranshulgg.weather_master_app.core.utils.weather.location

import com.pranshulgg.weather_master_app.core.model.domain.location.Location

fun getLocationNameInShort(location: Location?): String {

    if (location == null) {
        return "••••"
    }
    val isCustomNameValid = !location.customName.isNullOrBlank()

    return if (isCustomNameValid) {
        location.customName
    } else {
        location.name
    }
}

/**
 * The header line under the current temperature.
 *
 * Mainland China resolves to a district-level place ("小店区"), and pairing a
 * district with the country name read badly ("小店区, China"). For China the
 * country is dropped entirely: the district on its own, prefixed by the
 * prefecture when one is known ("太原, 小店区"). Everything else keeps the
 * familiar "city, country" form.
 */
fun getFullLocationName(location: Location?): String {

    if (location == null) {
        return "••••"
    }

    val custom = location.customName
    if (!custom.isNullOrBlank()) {
        return custom
    }

    val isChina = location.countryCode in CHINA_COUNTRY_CODES ||
            location.country.startsWith("中国") ||
            location.country.equals("china", ignoreCase = true)

    return buildString {
        if (isChina) {
            val state = location.state.trim()
            if (state.isNotEmpty() && !location.name.contains(state) && state != location.name) {
                append(state)
                append(", ")
            }
            append(location.name)
        } else {
            append(location.name)
            if (location.country.isNotBlank()) {
                append(", ")
                append(location.country)
            }
        }
    }
}

private val CHINA_COUNTRY_CODES = setOf("CN", "HK", "MO", "TW")