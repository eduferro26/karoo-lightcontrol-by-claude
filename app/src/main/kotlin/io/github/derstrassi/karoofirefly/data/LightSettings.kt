package io.github.derstrassi.karoofirefly.data

import io.github.derstrassi.karoofirefly.KarooLightControllerExtension
import io.github.derstrassi.karoofirefly.ant.LightMode
import kotlinx.serialization.Serializable

enum class DayTimeZone {
    DAY,
    NIGHT,
}

@Serializable
enum class LightRole { FRONT, REAR }

/** One light the app controls: its position (as the light reports it) and its day/night modes. */
@Serializable
data class LightAssignment(
    val deviceId: String,
    val deviceName: String,
    val role: LightRole,
    val dayMode: String = "OFF",
    val nightMode: String = "OFF",
    /** Radar lights only: flash while a vehicle is closing in. */
    val radarWarnFlash: Boolean = false,
) {
    fun modeForZone(zone: DayTimeZone): String =
        when (zone) {
            DayTimeZone.DAY -> dayMode
            DayTimeZone.NIGHT -> nightMode
        }
}

data class LightModeOption(
    val id: String,
    val displayName: String,
)

/**
 * The modes a light offers, in Karoo's order with "Apagado" last. Until the light has reported its
 * own list, a common ANT+ set is shown.
 */
fun availableModes(deviceId: String): List<LightModeOption> {
    val reported =
        KarooLightControllerExtension
            .getInstance()
            ?.lightControl
            ?.supportedModes
            ?.value
            ?.get(deviceId)
            ?: return LightMode.FALLBACK_MODES.map { LightModeOption(it.karooName, it.displayName) }
    val modes =
        reported
            .mapNotNull { LightMode.fromKarooName(it) }
            .filter { it != LightMode.OFF }
            .sortedBy { it.modeNumber }
            .map { LightModeOption(it.karooName, it.displayName) }
    return modes + LightModeOption(LightMode.OFF.karooName, LightMode.OFF.displayName)
}

@Serializable
data class LightControllerSettings(
    val autoOnWithRide: Boolean = true,
    val autoOffWithRide: Boolean = true,
    val autoOffOnPause: Boolean = false,
    val keepLightsOnAtNightWhilePaused: Boolean = true,
    /**
     * Kept under its old name so saved settings carry over: "COMBINED" (or the older
     * "AMBIENT_LIGHT") means the ambient light sensor is on as well as the time of day.
     */
    val lightControlMode: String = "TIME_BASED",
    val ambientNightThreshold: Int = 50,
    val zoneNotificationsEnabled: Boolean = true,
    val lightAssignments: List<LightAssignment> = emptyList(),
) {
    /** Day/night always follows sunrise/sunset; the light sensor can also force night (tunnels). */
    val useAmbientLight: Boolean
        get() = lightControlMode == "COMBINED" || lightControlMode == "AMBIENT_LIGHT"

    fun withAmbientLight(on: Boolean): LightControllerSettings = copy(lightControlMode = if (on) "COMBINED" else "TIME_BASED")
}
