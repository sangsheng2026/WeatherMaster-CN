package com.pranshulgg.weather_master_app.data.local.mapper.locations

import com.pranshulgg.weather_master_app.core.model.domain.location.Location
import com.pranshulgg.weather_master_app.core.network.sources.search.accu.json.AccuSearchJson
import com.pranshulgg.weather_master_app.core.network.sources.search.china.json.ChinaCitySearchJson
import com.pranshulgg.weather_master_app.core.network.sources.search.geonames.json.GeoNamesSearchJson
import com.pranshulgg.weather_master_app.core.network.sources.search.openmeteo.json.OpenMeteoSearchJson
import com.pranshulgg.weather_master_app.core.utils.ids.UuidGenerator
import com.pranshulgg.weather_master_app.data.local.entity.location.WeatherLocationEntity
import java.time.ZoneId
import java.time.ZoneOffset

fun OpenMeteoSearchJson.toDomain(): List<Location> {

    if (results.isNullOrEmpty()) {
        return emptyList()
    }

    val filtered = results.filter { it.country != null }

    return List(filtered.size) {
        Location(
            id = UuidGenerator.generateId(),
            name = filtered[it].name,
            latitude = filtered[it].latitude,
            longitude = filtered[it].longitude,
            country = filtered[it].country!!,
            timezone = filtered[it].timezone,
            countryCode = filtered[it].countryCode,
            state = filtered[it].state ?: filtered[it].state2 ?: "",
            isDefault = false
        )
    }
}


fun GeoNamesSearchJson.toDomain(): List<Location> {
    if (geonames.isNullOrEmpty()) {
        return emptyList()
    }

    val filtered = geonames.filter { it.countryName != null }

    return List(filtered.size) {
        Location(
            id = UuidGenerator.generateId(),
            name = filtered[it].name,
            latitude = filtered[it].latitude,
            longitude = filtered[it].longitude,
            country = filtered[it].countryName!!,
            timezone = "",
            countryCode = filtered[it].countryCode,
            state = filtered[it].state ?: "",
            isDefault = false
        )
    }
}


@JvmName("accuSearchListToDomain")
fun List<AccuSearchJson>.toDomain(): List<Location> {
    if (this.isEmpty()) {
        return emptyList()
    }

    return List(this.size) {
        Location(
            id = UuidGenerator.generateId(),
            name = this[it].name,
            latitude = this[it].geoPosition.latitude,
            longitude = this[it].geoPosition.longitude,
            country = this[it].country.name,
            timezone = this[it].timezone.name,
            countryCode = this[it].country.countryCode,
            state = this[it].administrativeArea.name ?: "",
            isDefault = false
        )
    }

}


/**
 * Maps the Xiaomi city search. The endpoint covers the whole world - Chinese
 * districts come back as "weathercn:*" keys and everything else as "accu:*" -
 * so no country filtering happens here. The province/city is pulled out of the
 * "省, 中国" / "市, 省, 中国" / "纽约, 美国" affiliation string.
 */
@JvmName("chinaSearchListToDomain")
fun List<ChinaCitySearchJson>.toDomain(): List<Location> {
    return mapNotNull { row ->
        val name = row.name?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
        val affiliation = row.affiliation?.takeIf { it.isNotBlank() } ?: return@mapNotNull null

        val parts = affiliation.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        val country = parts.lastOrNull() ?: return@mapNotNull null

        val latitude = row.latitude?.toDoubleOrNull() ?: return@mapNotNull null
        val longitude = row.longitude?.toDoubleOrNull() ?: return@mapNotNull null

        val countryCode = countryCodeFor(country)

        val state = when {
            parts.size >= 3 -> parts[parts.size - 2]
            parts.size == 2 -> parts[0]
            else -> ""
        }

        Location(
            id = UuidGenerator.generateId(),
            name = name,
            latitude = latitude,
            longitude = longitude,
            country = country,
            timezone = timezoneFor(countryCode, row.timeZoneShift),
            countryCode = countryCode,
            state = state,
            isDefault = false
        )
    }
}

/**
 * The search endpoint answers with a localised country name ("美国",
 * "中国台湾"), not an ISO code, but the rest of the app keys off ISO codes.
 */
private fun countryCodeFor(country: String): String? = when (country) {
    "中国" -> "CN"
    "中国台湾", "台湾" -> "TW"
    "中国香港", "香港" -> "HK"
    "中国澳门", "澳门" -> "MO"
    "日本" -> "JP"
    "韩国" -> "KR"
    "朝鲜" -> "KP"
    "美国" -> "US"
    "英国" -> "GB"
    "爱尔兰" -> "IE"
    "加拿大" -> "CA"
    "澳大利亚" -> "AU"
    "新西兰" -> "NZ"
    "新加坡" -> "SG"
    "马来西亚" -> "MY"
    "泰国" -> "TH"
    "越南" -> "VN"
    "印度尼西亚" -> "ID"
    "菲律宾" -> "PH"
    "印度" -> "IN"
    "法国" -> "FR"
    "德国" -> "DE"
    "意大利" -> "IT"
    "西班牙" -> "ES"
    "葡萄牙" -> "PT"
    "荷兰" -> "NL"
    "比利时" -> "BE"
    "瑞士" -> "CH"
    "奥地利" -> "AT"
    "瑞典" -> "SE"
    "挪威" -> "NO"
    "丹麦" -> "DK"
    "芬兰" -> "FI"
    "波兰" -> "PL"
    "俄罗斯" -> "RU"
    "土耳其" -> "TR"
    "阿联酋" -> "AE"
    "沙特阿拉伯" -> "SA"
    "巴西" -> "BR"
    "阿根廷" -> "AR"
    "墨西哥" -> "MX"
    "南非" -> "ZA"
    "埃及" -> "EG"
    else -> null
}

/**
 * Fixed IANA zones for the countries where one is unambiguous; everywhere else
 * the offset the search returned is used ("UTC-05:00"), which ZoneId accepts.
 */
private fun timezoneFor(countryCode: String?, shiftSeconds: Int?): String {
    return when (countryCode) {
        "CN", "HK", "MO" -> "Asia/Shanghai"
        "TW" -> "Asia/Taipei"
        "JP" -> "Asia/Tokyo"
        "KR" -> "Asia/Seoul"
        "SG" -> "Asia/Singapore"
        "TH" -> "Asia/Bangkok"
        "VN" -> "Asia/Ho_Chi_Minh"
        "ID" -> "Asia/Jakarta"
        "PH" -> "Asia/Manila"
        "MY" -> "Asia/Kuala_Lumpur"
        "IN" -> "Asia/Kolkata"
        else -> shiftSeconds?.let { seconds ->
            runCatching {
                ZoneId.ofOffset("UTC", ZoneOffset.ofTotalSeconds(seconds)).id
            }.getOrDefault("UTC")
        } ?: "UTC"
    }
}

fun Location.toEntity(): WeatherLocationEntity =
    WeatherLocationEntity(
        id = id,
        name = name,
        country = country,
        lat = latitude,
        lon = longitude,
        timezone = timezone,
        source = source,
        state = state,
        countryCode = countryCode,
        isPinned = false,
        isFavorite = false,
        isDefault = isDefault,
        isDeviceLocation = isDeviceLocation,
        alertSource = alertSource,
        airQualitySource = airQualitySource,
        customName = customName,
        openMeteoModel = openMeteoModel,
        alertsLastFetchedAt = alertsLastFetchedAt
    )

fun List<WeatherLocationEntity>.toDomain(): List<Location> =
    map { item ->
        item.toDomain()
    }

fun WeatherLocationEntity.toDomain(): Location =
    Location(
        id = id,
        name = name,
        latitude = lat,
        longitude = lon,
        country = country,
        timezone = timezone,
        countryCode = countryCode,
        state = state ?: "",
        source = source,
        isFavorite = isFavorite,
        isPinned = isPinned,
        isDefault = isDefault,
        isDeviceLocation = isDeviceLocation,
        alertSource = alertSource,
        airQualitySource = airQualitySource,
        customName = customName,
        openMeteoModel = openMeteoModel,
        alertsLastFetchedAt = alertsLastFetchedAt
    )
