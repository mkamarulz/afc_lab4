package com.example.domain

data class Station(
    val code: String,
    val name: String,
)

data class StationGap(
    val afterCode: String,
    val skippedCodes: List<String>,
)

class StationDirectory(val stations: List<Station>) {
    private val indexByCode: Map<String, Int> = stations
        .mapIndexed { index, station -> station.code to index }
        .toMap()

    private val stationByCode: Map<String, Station> = stations.associateBy { it.code }

    fun findByCode(code: String): Station? = stationByCode[code.trim().uppercase()]

    fun indexOf(code: String): Int? = indexByCode[code.trim().uppercase()]

    fun contains(code: String): Boolean = indexByCode.containsKey(code.trim().uppercase())

    fun listDistance(originCode: String, destinationCode: String): Int? {
        val originIdx = indexOf(originCode) ?: return null
        val destIdx = indexOf(destinationCode) ?: return null
        return kotlin.math.abs(destIdx - originIdx)
    }

    fun search(query: String): List<Station> {
        val normalized = query.trim().lowercase()
        if (normalized.isEmpty()) return stations
        return stations.filter { station ->
            station.code.lowercase().contains(normalized) ||
                station.name.lowercase().contains(normalized)
        }
    }

    companion object {
        // Gaps intentionally omitted from the 36 operating Putrajaya Line stations
        val RESERVED_GAPS: List<StationGap> = listOf(
            StationGap(afterCode = "PY01", skippedCodes = listOf("PY02")),
            StationGap(afterCode = "PY24", skippedCodes = listOf("PY25", "PY26")),
            StationGap(afterCode = "PY29", skippedCodes = listOf("PY30")),
            StationGap(afterCode = "PY34", skippedCodes = listOf("PY35")),
        )

        val SKIPPED_CODES: Set<String> = RESERVED_GAPS.flatMap { it.skippedCodes }.toSet()

        /**
         * Parses a JSON array of objects containing "code" and "name" strings without
         * relying on Android's org.json so it works identically in JVM unit tests.
         */
        fun fromJsonString(json: String): StationDirectory {
            val objectRegex = Regex("""\{[^{}]*\}""")
            val codeRegex = Regex(""""code"\s*:\s*"([^"]+)"""")
            val nameRegex = Regex(""""name"\s*:\s*"([^"]+)"""")

            val parsed = objectRegex.findAll(json).mapNotNull { match ->
                val obj = match.value
                val code = codeRegex.find(obj)?.groupValues?.get(1)?.trim() ?: return@mapNotNull null
                val name = nameRegex.find(obj)?.groupValues?.get(1)?.trim() ?: return@mapNotNull null
                Station(code = code, name = name)
            }.toList()

            return StationDirectory(parsed)
        }
    }
}
