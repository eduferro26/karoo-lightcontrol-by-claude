package io.github.derstrassi.karoofirefly.data

import io.github.derstrassi.karoofirefly.ant.LightMode
import kotlinx.serialization.Serializable

@Serializable
data class LightProfile(
    val dayModeFront: Int = LightMode.SLOW_FLASH.modeNumber,
    val dayModeRear: Int = LightMode.SLOW_FLASH.modeNumber,
    val nightModeFront: Int = LightMode.STEADY_HIGH.modeNumber,
    val nightModeRear: Int = LightMode.STEADY_HIGH.modeNumber,
)

enum class DayTimeZone {
    DAY,
    NIGHT,
}

@Serializable
enum class LightRole { FRONT, REAR }

@Serializable
enum class LightProtocol { ANT_PLUS }

@Serializable
data class LightAssignment(
    val deviceId: String,
    val deviceName: String,
    val role: LightRole,
    val protocol: LightProtocol = LightProtocol.ANT_PLUS,
    val dayMode: String = "OFF",
    val nightMode: String = "OFF",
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

interface LightModeProvider {
    fun availableModes(): List<LightModeOption>
}

object AntPlusModeProvider : LightModeProvider {
    override fun availableModes(): List<LightModeOption> =
        LightMode.FALLBACK_MODES.map { LightModeOption(it.karooName, it.displayName) }
}

class DynamicAntPlusModeProvider(
    private val karooNames: Set<String>,
) : LightModeProvider {
    override fun availableModes(): List<LightModeOption> {
        val modes =
            karooNames
                .mapNotNull { name ->
                    val mode = LightMode.fromKarooName(name)
                    if (mode != null) LightModeOption(mode.karooName, mode.displayName) else null
                }.filter { it.id != "OFF" }
                .sortedBy { LightMode.fromKarooName(it.id)?.modeNumber ?: Int.MAX_VALUE }
        // Karoo lists "Apagado" last.
        return modes + LightModeOption("OFF", LightMode.OFF.displayName)
    }
}

fun modeProviderFor(
    protocol: LightProtocol,
    deviceId: String? = null,
): LightModeProvider =
    when (protocol) {
        LightProtocol.ANT_PLUS -> {
            val supported =
                deviceId?.let {
                    io.github.derstrassi.karoofirefly.KarooLightControllerExtension
                        .getInstance()
                        ?.lightControl
                        ?.supportedModes
                        ?.value
                        ?.get(it)
                }
            if (supported != null) DynamicAntPlusModeProvider(supported) else AntPlusModeProvider
        }

    }

enum class LightControlMode {
    MANUAL_ONLY,
    TIME_BASED,
    AMBIENT_LIGHT,
    COMBINED,
    ;

    companion object {
        fun fromFlags(
            timeBased: Boolean,
            ambientLight: Boolean,
        ): LightControlMode =
            when {
                timeBased && ambientLight -> COMBINED
                timeBased -> TIME_BASED
                ambientLight -> AMBIENT_LIGHT
                else -> MANUAL_ONLY
            }
    }
}

@Serializable
data class LightControllerSettings(
    val dawnOffsetMinutes: Int = 0,
    val duskOffsetMinutes: Int = 0,
    val autoOnWithRide: Boolean = true,
    val autoOffWithRide: Boolean = true,
    val autoOffOnPause: Boolean = false,
    val keepLightsOnAtNightWhilePaused: Boolean = true,
    val profile: LightProfile = LightProfile(),
    val lightControlMode: String = "MANUAL_ONLY",
    val ambientNightThreshold: Int = 50,
    val zoneNotificationsEnabled: Boolean = true,
    val lightAssignments: List<LightAssignment> = emptyList(),
    /** One-time cleanup done: radar-integrated lights auto-assigned by 0.9/0.10 handed back to Karoo. */
    val radarLightsReleased: Boolean = false,
) {
    /**
     * Day/night always follows sunrise/sunset from the GPS position (it is no longer a setting).
     * The ambient light sensor is an optional extra on top (e.g. tunnels) → COMBINED.
     */
    val controlMode: LightControlMode
        get() {
            val stored =
                try {
                    LightControlMode.valueOf(lightControlMode)
                } catch (_: IllegalArgumentException) {
                    LightControlMode.TIME_BASED
                }
            val ambient = stored == LightControlMode.AMBIENT_LIGHT || stored == LightControlMode.COMBINED
            return if (ambient) LightControlMode.COMBINED else LightControlMode.TIME_BASED
        }

    val useTimeBased: Boolean
        get() = controlMode == LightControlMode.TIME_BASED || controlMode == LightControlMode.COMBINED

    val useAmbientLight: Boolean
        get() = controlMode == LightControlMode.AMBIENT_LIGHT || controlMode == LightControlMode.COMBINED

    fun migrateProfilesToAssignments(): LightControllerSettings {
        if (lightAssignments.isEmpty()) return this
        val profileMigrated = lightAssignments.any { it.dayMode != "OFF" || it.nightMode != "OFF" }
        if (profileMigrated) return this
        val migrated =
            lightAssignments.map { assignment ->
                val dayMode =
                    when (assignment.role) {
                        LightRole.FRONT -> LightMode.fromModeNumber(profile.dayModeFront)?.karooName ?: "OFF"
                        LightRole.REAR -> LightMode.fromModeNumber(profile.dayModeRear)?.karooName ?: "OFF"
                    }
                val nightMode =
                    when (assignment.role) {
                        LightRole.FRONT -> LightMode.fromModeNumber(profile.nightModeFront)?.karooName ?: "OFF"
                        LightRole.REAR -> LightMode.fromModeNumber(profile.nightModeRear)?.karooName ?: "OFF"
                    }
                assignment.copy(dayMode = dayMode, nightMode = nightMode)
            }
        return copy(lightAssignments = migrated)
    }
}
