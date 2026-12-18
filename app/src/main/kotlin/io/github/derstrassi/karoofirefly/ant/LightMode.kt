package io.github.derstrassi.karoofirefly.ant

/**
 * ANT+ Bike Light modes as Karoo names them. In the ANT+ profile mode 1 is the brightest steady
 * beam (81-100 %) and mode 5 the dimmest (0-20 %), hence "Fija máx." … "Fija mín.".
 */
enum class LightMode(
    val modeNumber: Int,
    val displayName: String,
    val karooName: String,
) {
    OFF(0, "Apagado", "OFF"),
    STEADY_1(1, "Fija máx.", "STEADY1"),
    STEADY_2(2, "Fija alto", "STEADY2"),
    STEADY_3(3, "Fija medio", "STEADY3"),
    STEADY_HIGH(4, "Fija bajo", "STEADY4"),
    STEADY_LOW(5, "Fija mín.", "STEADY5"),
    SLOW_FLASH(6, "Intermitente lento", "SLOW_FLASH"),
    FAST_FLASH(7, "Intermitente rápido", "FAST_FLASH"),
    RANDOM_FLASH(8, "Intermitente aleatorio", "RANDOM_FLASH"),
    AUTO(9, "Automático", "AUTO"),
    SIGNAL_LEFT_AUTO(10, "Intermitente izq. auto", "SIGNAL_LEFT_AUTO"),
    SIGNAL_LEFT(11, "Intermitente izq.", "SIGNAL_LEFT"),
    SIGNAL_RIGHT_AUTO(12, "Intermitente der. auto", "SIGNAL_RIGHT_AUTO"),
    SIGNAL_RIGHT(13, "Intermitente der.", "SIGNAL_RIGHT"),
    HAZARD(14, "Emergencia", "HAZARD"),
    CUSTOM_1(15, "Personalizado 1", "CUSTOM_MODE_1"),
    CUSTOM_2(16, "Personalizado 2", "CUSTOM_MODE_2"),
    CUSTOM_3(17, "Personalizado 3", "CUSTOM_MODE_3"),
    CUSTOM_4(18, "Personalizado 4", "CUSTOM_MODE_4"),
    CUSTOM_5(19, "Personalizado 5", "CUSTOM_MODE_5"),
    CUSTOM_6(20, "Personalizado 6", "CUSTOM_MODE_6"),
    CUSTOM_7(21, "Personalizado 7", "CUSTOM_MODE_7"),
    CUSTOM_8(22, "Personalizado 8", "CUSTOM_MODE_8"),
    ;

    companion object {
        fun fromModeNumber(number: Int): LightMode? = entries.find { it.modeNumber == number }

        fun fromKarooName(name: String): LightMode? = entries.find { it.karooName == name }

        val FALLBACK_MODES = listOf(STEADY_1, STEADY_3, STEADY_LOW, SLOW_FLASH, FAST_FLASH, OFF)
    }
}
