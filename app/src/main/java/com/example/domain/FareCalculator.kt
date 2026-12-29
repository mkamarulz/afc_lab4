package com.example.domain

data class FareQuote(
    val origin: Station,
    val destination: Station,
    val stopsTravelled: Int,
    val fareSen: Int,
    val isCapped: Boolean,
) {
    val formattedRm: String get() = FareCalculator.formatRm(fareSen)
}

/**
 * Teaching-demo fare calculator using strict integer sen arithmetic.
 * Formula: RM1.20 (120 sen) + RM0.15 (15 sen) per station travelled by LIST POSITION,
 * capped at RM6.00 (600 sen). Never derived from numeric station code differences.
 */
object FareCalculator {
    const val BASE_FARE_SEN: Int = 120
    const val PER_STATION_SEN: Int = 15
    const val MAX_FARE_SEN: Int = 600
    const val DISCLAIMER: String = "Demo fare, not official"

    fun calculateSen(stopsTravelled: Int): Int {
        require(stopsTravelled >= 1) { "Must travel at least 1 station." }
        val raw = BASE_FARE_SEN + (PER_STATION_SEN * stopsTravelled)
        return raw.coerceAtMost(MAX_FARE_SEN)
    }

    fun quote(
        directory: StationDirectory,
        originCode: String,
        destinationCode: String,
    ): FareQuote? {
        val origin = directory.findByCode(originCode) ?: return null
        val destination = directory.findByCode(destinationCode) ?: return null
        if (origin.code == destination.code) return null

        val stops = directory.listDistance(origin.code, destination.code) ?: return null
        if (stops <= 0) return null

        val raw = BASE_FARE_SEN + (PER_STATION_SEN * stops)
        val capped = raw.coerceAtMost(MAX_FARE_SEN)
        return FareQuote(
            origin = origin,
            destination = destination,
            stopsTravelled = stops,
            fareSen = capped,
            isCapped = raw > MAX_FARE_SEN,
        )
    }

    fun formatRm(sen: Int): String {
        val negative = sen < 0
        val absSen = if (negative) -sen else sen
        val ringgit = absSen / 100
        val cents = absSen % 100
        val prefix = if (negative) "-RM" else "RM"
        val centsStr = if (cents < 10) "0$cents" else cents.toString()
        return "$prefix$ringgit.$centsStr"
    }
}
