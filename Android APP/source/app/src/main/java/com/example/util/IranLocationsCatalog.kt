package com.example.util

data class IranProvince(
    val name: String,
    val centerLat: Double,
    val centerLng: Double,
    val cities: List<String>
)

data class IranCitySearchEntry(
    val province: IranProvince,
    val city: String
)

data class ParsedIranAddress(
    val provinceName: String,
    val cityName: String,
    val detail: String
)

object IranLocationsCatalog {

    val provinces: List<IranProvince> = IranProvincesData.provinces

    private val provinceByNormalizedName: Map<String, IranProvince> by lazy {
        provinces.associateBy { normalizePersianSearch(it.name) }
    }

    val allCityEntries: List<IranCitySearchEntry> by lazy {
        provinces.flatMap { province ->
            province.cities.map { city -> IranCitySearchEntry(province = province, city = city) }
        }
    }

    fun normalizePersianSearch(raw: String): String {
        if (raw.isBlank()) return ""
        val sb = StringBuilder(raw.length)
        for (ch in raw.trim()) {
            when (ch) {
                '\u064A', '\u0626' -> sb.append('\u06CC')
                '\u0643' -> sb.append('\u06A9')
                '\u0629' -> sb.append('\u0647')
                '\u0622', '\u0623', '\u0625' -> sb.append('\u0627')
                '\u200C', '\u0640', ' ', '-', '،', ',' -> Unit
                in '\u064B'..'\u065F' -> Unit
                else -> sb.append(ch.lowercaseChar())
            }
        }
        return sb.toString()
    }

    fun findProvince(name: String): IranProvince? {
        if (name.isBlank()) return null
        return provinceByNormalizedName[normalizePersianSearch(name)]
    }

    fun searchProvinces(query: String): List<IranProvince> {
        val norm = normalizePersianSearch(query)
        if (norm.isEmpty()) return provinces
        return provinces.filter { normalizePersianSearch(it.name).contains(norm) }
    }

    fun searchCities(provinceName: String?, query: String): List<IranCitySearchEntry> {
        val norm = normalizePersianSearch(query)
        val pool = if (!provinceName.isNullOrBlank()) {
            val prov = findProvince(provinceName)
            prov?.cities?.map { IranCitySearchEntry(prov, it) } ?: emptyList()
        } else {
            allCityEntries
        }
        if (norm.isEmpty()) return pool
        return pool.filter { normalizePersianSearch(it.city).contains(norm) }
    }

    fun resolveCoordinates(provinceName: String, cityName: String): Pair<Double, Double>? {
        val normCity = normalizePersianSearch(cityName)
        IranProvincesData.majorCityCoordinates.entries.firstOrNull {
            normalizePersianSearch(it.key) == normCity
        }?.let { return it.value }

        val prov = findProvince(provinceName) ?: return null
        return prov.centerLat to prov.centerLng
    }

    fun formatAddress(provinceName: String, cityName: String, detail: String): String {
        val cleanProvince = provinceName.trim()
        val cleanCity = cityName.trim()
        val cleanDetail = detail.trim()
        val prefix = when {
            cleanProvince.isNotBlank() && cleanCity.isNotBlank() ->
                "استان $cleanProvince، شهر $cleanCity"
            cleanProvince.isNotBlank() ->
                "استان $cleanProvince"
            cleanCity.isNotBlank() ->
                "شهر $cleanCity"
            else -> ""
        }
        return when {
            prefix.isNotBlank() && cleanDetail.isNotBlank() -> "$prefix - $cleanDetail"
            prefix.isNotBlank() -> prefix
            else -> cleanDetail
        }
    }

    fun parseAddress(rawAddress: String): ParsedIranAddress {
        val trimmed = rawAddress.trim()
        if (trimmed.isBlank()) return ParsedIranAddress("", "", "")

        val formattedRegex = Regex("""^استان\s+([^،,]+)[،,]\s*شهر\s+([^\-]+?)(?:\s*-\s*(.*))?$""")
        formattedRegex.matchEntire(trimmed)?.let { match ->
            val prov = match.groupValues[1].trim()
            val city = match.groupValues[2].trim()
            val detail = match.groupValues.getOrElse(3) { "" }.trim()
            return ParsedIranAddress(
                provinceName = findProvince(prov)?.name ?: prov,
                cityName = city,
                detail = detail
            )
        }

        val provinceOnlyRegex = Regex("""^استان\s+([^\-]+?)(?:\s*-\s*(.*))?$""")
        provinceOnlyRegex.matchEntire(trimmed)?.let { match ->
            val prov = match.groupValues[1].trim()
            val detail = match.groupValues.getOrElse(2) { "" }.trim()
            return ParsedIranAddress(
                provinceName = findProvince(prov)?.name ?: prov,
                cityName = "",
                detail = detail
            )
        }

        val normFull = normalizePersianSearch(trimmed)
        val matchedProvince = provinces.firstOrNull { normFull.startsWith(normalizePersianSearch(it.name)) }
        if (matchedProvince != null) {
            return ParsedIranAddress(matchedProvince.name, "", trimmed)
        }
        return ParsedIranAddress("", "", trimmed)
    }
}
