package io.github.derstrassi.karoofirefly.engine

import ca.rmen.sunrisesunset.SunriseSunset
import io.github.derstrassi.karoofirefly.data.DayTimeZone
import timber.log.Timber
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.Calendar

/**
 * Determines the current DayTimeZone based on GPS location and time.
 * Uses ca.rmen:lib-sunrise-sunset for local sunrise/sunset calculation.
 */
open class TimeBasedController {
    private var lastLatitude: Double? = null
    private var lastLongitude: Double? = null
    private var lastSunrise: Calendar? = null
    private var lastSunset: Calendar? = null

    /** Day of year the sun times were computed for; a new day needs new times. */
    private var calculatedForDay: Int = -1

    private val _sunTimes = MutableStateFlow<SunTimes?>(null)

    /** Today's sunrise and sunset, for showing them on screen. */
    val sunTimes: StateFlow<SunTimes?> = _sunTimes

    /** Offset in minutes from sunrise/sunset. Fixed at 0: night is exactly sunset → sunrise, like Karoo. */
    var dawnOffsetMinutes: Int = 0
    var duskOffsetMinutes: Int = 0

    /**
     * Update with new GPS coordinates. Recalculates sunrise/sunset.
     */
    fun onLocationUpdate(
        latitude: Double,
        longitude: Double,
    ) {
        lastLatitude = latitude
        lastLongitude = longitude
        recalculate()
    }

    private fun recalculate() {
        val lat = lastLatitude ?: return
        val lng = lastLongitude ?: return

        val now = Calendar.getInstance()
        val result =
            SunriseSunset.getSunriseSunset(
                now,
                lat,
                lng,
            )
        lastSunrise = result[0]
        lastSunset = result[1]
        calculatedForDay = now.get(Calendar.DAY_OF_YEAR)
        val sunrise = lastSunrise
        val sunset = lastSunset
        _sunTimes.value = if (sunrise != null && sunset != null) SunTimes(sunrise.timeInMillis, sunset.timeInMillis) else null

        Timber.d(
            "Sunrise/sunset calculated: sunrise=%s, sunset=%s",
            lastSunrise?.time,
            lastSunset?.time,
        )
    }

    open fun getCurrentZone(): DayTimeZone {
        // Without a GPS update (e.g. no fix) the times would stay those of the day they were computed.
        if (calculatedForDay != Calendar.getInstance().get(Calendar.DAY_OF_YEAR)) recalculate()
        val sunrise = lastSunrise ?: return DayTimeZone.DAY
        val sunset = lastSunset ?: return DayTimeZone.DAY
        val now = Calendar.getInstance()

        val dayStart =
            (sunrise.clone() as Calendar).apply {
                add(Calendar.MINUTE, dawnOffsetMinutes)
            }
        val nightStart =
            (sunset.clone() as Calendar).apply {
                add(Calendar.MINUTE, duskOffsetMinutes)
            }

        return when {
            now.before(dayStart) -> DayTimeZone.NIGHT
            now.before(nightStart) -> DayTimeZone.DAY
            else -> DayTimeZone.NIGHT
        }
    }

    fun hasSunData(): Boolean = lastSunrise != null && lastSunset != null

    fun getSunriseTime(): Calendar? = lastSunrise

    fun getSunsetTime(): Calendar? = lastSunset
}

data class SunTimes(
    val sunriseMillis: Long,
    val sunsetMillis: Long,
)
