package io.github.derstrassi.karoofirefly.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.BrightnessAuto
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.NightsStay
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PowerSettingsNew
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.derstrassi.karoofirefly.BuildConfig
import io.github.derstrassi.karoofirefly.DiscoveredLight
import io.github.derstrassi.karoofirefly.LightTestResult
import io.github.derstrassi.karoofirefly.data.LightAssignment
import io.github.derstrassi.karoofirefly.data.LightControlMode
import io.github.derstrassi.karoofirefly.data.LightControllerSettings
import io.github.derstrassi.karoofirefly.data.LightRole
import io.github.derstrassi.karoofirefly.data.modeProviderFor
import io.github.derstrassi.karoofirefly.karoo.AntLinkStatus
import io.github.derstrassi.karoofirefly.ui.theme.KarooBackButton
import io.github.derstrassi.karoofirefly.ui.theme.KarooBackButtonClearance
import io.github.derstrassi.karoofirefly.ui.theme.KarooColors
import io.github.derstrassi.karoofirefly.ui.theme.KarooDescription
import io.github.derstrassi.karoofirefly.ui.theme.KarooDivider
import io.github.derstrassi.karoofirefly.ui.theme.KarooHeading
import io.github.derstrassi.karoofirefly.ui.theme.KarooInsetDivider
import io.github.derstrassi.karoofirefly.ui.theme.KarooOnOff
import io.github.derstrassi.karoofirefly.ui.theme.KarooRadioRow
import io.github.derstrassi.karoofirefly.ui.theme.KarooRow
import io.github.derstrassi.karoofirefly.ui.theme.KarooSegmented
import io.github.derstrassi.karoofirefly.ui.theme.KarooSlider
import io.github.derstrassi.karoofirefly.ui.theme.KarooSectionHeader
import io.github.derstrassi.karoofirefly.ui.theme.KarooStatusCard
import io.github.derstrassi.karoofirefly.ui.theme.KarooTitleBar
import kotlin.math.roundToInt
import io.github.derstrassi.karoofirefly.ui.theme.KarooToggleRow

/**
 * The extension's only screen, styled after Karoo OS: light list + automatic-control settings, and a
 * full-screen page per light (like Karoo's own sensor page). Back (on-screen or hardware) closes the
 * light page first, then the app.
 */
@Composable
fun SettingsScreen(
    settings: LightControllerSettings,
    discoveredLights: List<DiscoveredLight> = emptyList(),
    currentLux: Float = 0f,
    onSave: (LightControllerSettings) -> Unit,
    onUpdateAssignment: (String, LightAssignment?) -> Unit = { _, _ -> },
    onDeleteLight: (DiscoveredLight) -> Unit = {},
    antStatus: AntLinkStatus = AntLinkStatus.Idle,
    testResults: Map<String, LightTestResult> = emptyMap(),
    onTestLight: (DiscoveredLight) -> Unit = {},
    onBack: () -> Unit = {},
) {
    val allLights = mergeSavedLights(settings, discoveredLights)
    var selectedId by remember { mutableStateOf<String?>(null) }
    var subPage by remember { mutableStateOf<SubPage?>(null) }
    val selected = allLights.find { it.id == selectedId }
    val onSubPage = selected != null || subPage != null
    val closeSubPage = {
        selectedId = null
        subPage = null
    }

    BackHandler(enabled = onSubPage) { closeSubPage() }

    Box(modifier = Modifier.fillMaxSize()) {
        if (subPage == SubPage.PAUSE) {
            PausePage(settings, onSave)
        } else if (subPage == SubPage.AMBIENT) {
            AmbientPage(settings, currentLux, onSave)
        } else if (selected != null) {
            LightPage(
                light = selected,
                assignment = settings.lightAssignments.find { it.deviceId == selected.id },
                testResult = testResults[selected.id],
                onUpdateAssignment = { onUpdateAssignment(selected.id, it) },
                onDelete = { onDeleteLight(selected) },
                onTest = { onTestLight(selected) },
            )
        } else {
            MainPage(
                settings = settings,
                lights = allLights,
                antStatus = antStatus,
                testResults = testResults,
                onSave = onSave,
                onOpenLight = { selectedId = it.id },
                onOpenSubPage = { subPage = it },
                onTestLight = onTestLight,
            )
        }
        KarooBackButton(
            onClick = { if (onSubPage) closeSubPage() else onBack() },
            modifier = Modifier.align(Alignment.BottomStart),
        )
    }
}

private enum class SubPage { PAUSE, AMBIENT }

/** Lights Karoo reports, plus configured ones Karoo currently does not list (shown disconnected). */
private fun mergeSavedLights(
    settings: LightControllerSettings,
    discovered: List<DiscoveredLight>,
): List<DiscoveredLight> {
    val ids = discovered.map { it.id }.toSet()
    val missing =
        settings.lightAssignments
            .filter { it.deviceId !in ids }
            .map { DiscoveredLight(it.deviceId, it.deviceName, null, it.protocol, connected = false) }
    return discovered + missing
}

@Composable
private fun MainPage(
    settings: LightControllerSettings,
    lights: List<DiscoveredLight>,
    antStatus: AntLinkStatus,
    testResults: Map<String, LightTestResult>,
    onSave: (LightControllerSettings) -> Unit,
    onOpenLight: (DiscoveredLight) -> Unit,
    onOpenSubPage: (SubPage) -> Unit,
    onTestLight: (DiscoveredLight) -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        KarooTitleBar("LightControl")
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = KarooBackButtonClearance),
        ) {
            // Only speak up when something is wrong; a working link needs no message.
            if (antStatus is AntLinkStatus.Error) {
                KarooDescription(antStatus.message, color = KarooColors.Red)
            }

            KarooSectionHeader("Luces")
            if (lights.isEmpty()) {
                KarooDescription("Añade las luces en Sensores de Karoo y aparecerán aquí.")
            }
            for (light in lights) {
                val assignment = settings.lightAssignments.find { it.deviceId == light.id }
                LightListRow(light, assignment, testResults[light.id], onOpenLight, onTestLight)
            }

            KarooSectionHeader("Controles avanzados")
            KarooToggleRow(
                label = "Encender al iniciar",
                checked = settings.autoOnWithRide,
                onCheckedChange = { onSave(settings.copy(autoOnWithRide = it)) },
                icon = Icons.Outlined.PowerSettingsNew,
            )
            KarooToggleRow(
                label = "Apagar al terminar",
                checked = settings.autoOffWithRide,
                onCheckedChange = { onSave(settings.copy(autoOffWithRide = it)) },
                icon = Icons.Outlined.PowerSettingsNew,
            )
            // Rows with options of their own open a page, like Karoo's "Alertas de audio".
            KarooRow(
                label = "Apagar en pausa",
                icon = Icons.Outlined.Pause,
                value = onOff(settings.autoOffOnPause),
                onClick = { onOpenSubPage(SubPage.PAUSE) },
            )
            KarooToggleRow(
                label = "Avisar cambio de modo",
                checked = settings.zoneNotificationsEnabled,
                onCheckedChange = { onSave(settings.copy(zoneNotificationsEnabled = it)) },
                icon = Icons.Outlined.NotificationsNone,
            )
            KarooRow(
                label = "Sensor de luz",
                icon = Icons.Outlined.BrightnessAuto,
                value = onOff(settings.useAmbientLight),
                onClick = { onOpenSubPage(SubPage.AMBIENT) },
            )

            Spacer(modifier = Modifier.height(16.dp))
            Text(
                "Versión ${BuildConfig.VERSION_NAME}",
                fontSize = 12.sp,
                color = KarooColors.TextHint,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

private fun onOff(on: Boolean) = if (on) "Encendido" else "Apagado"

/** Scrolling page with a title, used by the settings sub-pages. */
@Composable
private fun KarooPage(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        KarooTitleBar(title)
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = KarooBackButtonClearance),
        ) {
            content()
        }
    }
}

@Composable
private fun PausePage(
    settings: LightControllerSettings,
    onSave: (LightControllerSettings) -> Unit,
) {
    KarooPage("Apagar en pausa") {
        KarooHeading("Apagar en pausa", Icons.Outlined.Pause)
        KarooOnOff(settings.autoOffOnPause) { onSave(settings.copy(autoOffOnPause = it)) }
        KarooDescription("Al pausar la actividad las luces se apagan y vuelven a encenderse al reanudar.")
        if (settings.autoOffOnPause) {
            KarooInsetDivider()
            KarooHeading("Mantener de noche", Icons.Outlined.NightsStay)
            KarooOnOff(settings.keepLightsOnAtNightWhilePaused) {
                onSave(settings.copy(keepLightsOnAtNightWhilePaused = it))
            }
            KarooDescription("De noche las luces siguen encendidas aunque pauses, para que te vean.")
        }
    }
}

@Composable
private fun AmbientPage(
    settings: LightControllerSettings,
    currentLux: Float,
    onSave: (LightControllerSettings) -> Unit,
) {
    var threshold by remember(settings.ambientNightThreshold) { mutableFloatStateOf(settings.ambientNightThreshold.toFloat()) }
    KarooPage("Sensor de luz") {
        KarooHeading("Sensor de luz", Icons.Outlined.BrightnessAuto)
        KarooOnOff(settings.useAmbientLight) {
            onSave(settings.copy(lightControlMode = LightControlMode.fromFlags(true, it).name))
        }
        KarooDescription("Además de la hora, las luces pasan a modo noche cuando hay poca luz (túneles, tormenta).")
        if (settings.useAmbientLight) {
            KarooInsetDivider()
            KarooHeading("Nivel de oscuridad", Icons.Outlined.DarkMode)
            KarooSlider(
                value = threshold,
                valueRange = 10f..500f,
                onValueChange = { threshold = it },
                onValueChangeFinished = {
                    val lux = ((threshold / 10f).roundToInt() * 10).coerceIn(10, 500)
                    if (lux != settings.ambientNightThreshold) onSave(settings.copy(ambientNightThreshold = lux))
                },
                icon = Icons.Outlined.DarkMode,
            )
            KarooDescription(
                "Modo noche por debajo de %d lux. Ahora mismo hay %.0f lux.".format(threshold.roundToInt(), currentLux),
            )
        }
    }
}

private fun roleLabel(role: LightRole?): String =
    when (role) {
        LightRole.FRONT -> "Delantera"
        LightRole.REAR -> "Trasera"
        null -> "Sin configurar"
    }

@Composable
private fun LightListRow(
    light: DiscoveredLight,
    assignment: LightAssignment?,
    testResult: LightTestResult?,
    onOpen: (DiscoveredLight) -> Unit,
    onTest: (DiscoveredLight) -> Unit,
) {
    val kind = if (light.partOfRadar && assignment == null) "Radar" else roleLabel(assignment?.role)
    val connection = if (light.connected) "Conectada" else "Desconectada"
    KarooRow(
        label = light.name,
        icon = if (light.partOfRadar) Icons.Outlined.Radar else Icons.Outlined.Lightbulb,
        iconTint = if (light.connected) KarooColors.Green else KarooColors.Accent,
        subLabel = "$kind · $connection",
        onClick = { onOpen(light) },
        trailing = { TestButton(testResult) { onTest(light) } },
    )
}

/** Colour of the test icon once a test has finished; it fades back to normal on its own. */
private fun testColor(result: LightTestResult?): Color =
    when (result?.state) {
        LightTestResult.State.OK -> KarooColors.Green
        LightTestResult.State.WARNING -> KarooColors.Warning
        LightTestResult.State.FAILED -> KarooColors.Red
        else -> KarooColors.Button
    }

@Composable
private fun TestButton(
    testResult: LightTestResult?,
    onTest: () -> Unit,
) {
    if (testResult?.state == LightTestResult.State.RUNNING) {
        Box(modifier = Modifier.size(40.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = KarooColors.Accent)
        }
    } else {
        IconButton(onClick = onTest, modifier = Modifier.size(40.dp)) {
            Icon(Icons.Filled.PlayArrow, contentDescription = "Probar", tint = testColor(testResult))
        }
    }
}

private fun batteryLabel(status: String?): String? =
    when (status) {
        "NEW" -> "Nueva"
        "GOOD" -> "Alta"
        "OK" -> "Media"
        "LOW" -> "Baja"
        "CRITICAL" -> "Crítica"
        else -> null
    }

/** Per-light page, laid out like Karoo's own sensor page. */
@Composable
private fun LightPage(
    light: DiscoveredLight,
    assignment: LightAssignment?,
    testResult: LightTestResult?,
    onUpdateAssignment: (LightAssignment?) -> Unit,
    onDelete: () -> Unit,
    onTest: () -> Unit,
) {
    val modes = modeProviderFor(light.protocol, light.id).availableModes()
    var confirmDelete by remember(light.id) { mutableStateOf(false) }

    fun update(
        role: LightRole? = assignment?.role,
        day: String = assignment?.dayMode ?: "OFF",
        night: String = assignment?.nightMode ?: "OFF",
        radar: Boolean = assignment?.radarWarnFlash ?: false,
    ) {
        if (role == null) {
            onUpdateAssignment(null)
            return
        }
        // First configuration: start from sensible modes instead of everything off.
        val firstOn = modes.firstOrNull { it.id != "OFF" }?.id ?: "OFF"
        val unset = assignment == null
        onUpdateAssignment(
            LightAssignment(
                deviceId = light.id,
                deviceName = light.name,
                role = role,
                protocol = light.protocol,
                dayMode = if (unset) firstOn else day,
                nightMode = if (unset) firstOn else night,
                radarWarnFlash = radar,
            ),
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        KarooTitleBar(light.name)
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = KarooBackButtonClearance),
        ) {
            KarooStatusCard(
                connected = light.connected,
                batteryLabel = batteryLabel(light.batteryStatus),
                batteryPercent = light.batteryPercent,
                icon = if (light.partOfRadar) Icons.Outlined.Radar else Icons.Outlined.Lightbulb,
            )

            val role = assignment?.role
            KarooHeading("Posición", Icons.Outlined.SwapVert)
            KarooSegmented(
                options = listOf("Ninguna", "Delantera", "Trasera"),
                selectedIndex =
                    when (role) {
                        null -> 0
                        LightRole.FRONT -> 1
                        LightRole.REAR -> 2
                    },
            ) { index -> update(role = listOf(null, LightRole.FRONT, LightRole.REAR)[index]) }
            KarooDescription(
                if (light.partOfRadar) {
                    "Luz integrada en un radar: la gestiona Karoo. Si la configuras aquí puede chocar con Karoo."
                } else {
                    "Al iniciar una actividad la luz usa el modo de día o de noche según la hora."
                },
            )

            if (assignment != null) {
                // Same layout as Karoo's own light page ("Modo predeterminado").
                KarooDivider()
                KarooRow(label = "Modo de día", icon = Icons.Outlined.LightMode, showDivider = false)
                for (mode in modes) {
                    KarooRadioRow(mode.displayName, assignment.dayMode == mode.id) { update(day = mode.id) }
                }
                Spacer(modifier = Modifier.height(8.dp))
                KarooDivider()
                KarooRow(label = "Modo de noche", icon = Icons.Outlined.DarkMode, showDivider = false)
                for (mode in modes) {
                    KarooRadioRow(mode.displayName, assignment.nightMode == mode.id) { update(night = mode.id) }
                }
                Spacer(modifier = Modifier.height(8.dp))
                if (assignment.role == LightRole.REAR) {
                    KarooDivider()
                    KarooToggleRow(
                        label = "Parpadeo con radar",
                        subLabel = "Si se acerca un vehículo y la luz está apagada",
                        checked = assignment.radarWarnFlash,
                        onCheckedChange = { update(radar = it) },
                        icon = Icons.Outlined.Radar,
                    )
                }
            }

            KarooSectionHeader("Gestionar luz")
            KarooRow(
                label = if (testResult?.state == LightTestResult.State.RUNNING) "Probando…" else "Probar luz",
                icon = Icons.Filled.PlayArrow,
                iconTint = testColor(testResult).takeIf { testResult != null } ?: KarooColors.Accent,
                subLabel =
                    testResult?.takeIf { it.state != LightTestResult.State.RUNNING }?.message
                        ?: "Parpadea 3 segundos y se apaga",
                subLabelColor = testColor(testResult).takeIf { it != KarooColors.Button } ?: KarooColors.TextSecondary,
                onClick = onTest,
            )
            if (assignment != null) {
                KarooRow(
                    label = if (confirmDelete) "Pulsa otra vez para eliminar" else "Eliminar configuración",
                    icon = Icons.Outlined.Delete,
                    iconTint = KarooColors.Red,
                    labelColor = KarooColors.Red,
                    onClick = {
                        if (confirmDelete) {
                            confirmDelete = false
                            onDelete()
                        } else {
                            confirmDelete = true
                        }
                    },
                )
            }
        }
    }
}
