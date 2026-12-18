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
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import io.github.derstrassi.karoofirefly.ui.theme.KarooRadioRow
import io.github.derstrassi.karoofirefly.ui.theme.KarooRow
import io.github.derstrassi.karoofirefly.ui.theme.KarooSectionHeader
import io.github.derstrassi.karoofirefly.ui.theme.KarooStatusCard
import io.github.derstrassi.karoofirefly.ui.theme.KarooTitleBar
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
    val selected = allLights.find { it.id == selectedId }

    BackHandler(enabled = selected != null) { selectedId = null }

    Box(modifier = Modifier.fillMaxSize()) {
        if (selected != null) {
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
                currentLux = currentLux,
                antStatus = antStatus,
                testResults = testResults,
                onSave = onSave,
                onOpenLight = { selectedId = it.id },
                onTestLight = onTestLight,
            )
        }
        KarooBackButton(
            onClick = { if (selected != null) selectedId = null else onBack() },
            modifier = Modifier.align(Alignment.BottomStart),
        )
    }
}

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
    currentLux: Float,
    antStatus: AntLinkStatus,
    testResults: Map<String, LightTestResult>,
    onSave: (LightControllerSettings) -> Unit,
    onOpenLight: (DiscoveredLight) -> Unit,
    onTestLight: (DiscoveredLight) -> Unit,
) {
    var nightThreshold by remember(settings) { mutableIntStateOf(settings.ambientNightThreshold) }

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

            KarooSectionHeader(
                "Control automático",
                "Durante la actividad cada luz usa su modo de día o de noche según la hora.",
            )
            KarooToggleRow(
                label = "Encender al iniciar actividad",
                checked = settings.autoOnWithRide,
                onCheckedChange = { onSave(settings.copy(autoOnWithRide = it)) },
                icon = Icons.Outlined.PowerSettingsNew,
            )
            KarooToggleRow(
                label = "Apagar al terminar actividad",
                checked = settings.autoOffWithRide,
                onCheckedChange = { onSave(settings.copy(autoOffWithRide = it)) },
                icon = Icons.Outlined.PowerSettingsNew,
            )
            KarooToggleRow(
                label = "Apagar en pausa",
                checked = settings.autoOffOnPause,
                onCheckedChange = { onSave(settings.copy(autoOffOnPause = it)) },
                icon = Icons.Outlined.Pause,
            )
            if (settings.autoOffOnPause) {
                KarooToggleRow(
                    label = "Mantener encendidas de noche",
                    checked = settings.keepLightsOnAtNightWhilePaused,
                    onCheckedChange = { onSave(settings.copy(keepLightsOnAtNightWhilePaused = it)) },
                    icon = Icons.Outlined.NightsStay,
                )
            }
            KarooToggleRow(
                label = "Avisar al cambiar de modo",
                checked = settings.zoneNotificationsEnabled,
                onCheckedChange = { onSave(settings.copy(zoneNotificationsEnabled = it)) },
                icon = Icons.Outlined.NotificationsNone,
            )
            KarooToggleRow(
                label = "Sensor de luz ambiental",
                subLabel = "Modo noche también con poca luz (túneles)",
                checked = settings.useAmbientLight,
                onCheckedChange = {
                    onSave(settings.copy(lightControlMode = LightControlMode.fromFlags(true, it).name))
                },
                icon = Icons.Outlined.BrightnessAuto,
            )
            if (settings.useAmbientLight) {
                KarooDescription("Luz actual: %.0f lux · modo noche por debajo de %d lux".format(currentLux, nightThreshold))
                Slider(
                    value = nightThreshold.toFloat(),
                    onValueChange = { nightThreshold = it.toInt() },
                    onValueChangeFinished = { onSave(settings.copy(ambientNightThreshold = nightThreshold)) },
                    valueRange = 10f..500f,
                    steps = 48,
                    colors =
                        SliderDefaults.colors(
                            thumbColor = KarooColors.Accent,
                            activeTrackColor = KarooColors.Accent,
                            inactiveTrackColor = KarooColors.Band,
                            activeTickColor = Color.Transparent,
                            inactiveTickColor = Color.Transparent,
                        ),
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
            }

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
    testResult?.takeIf { it.state != LightTestResult.State.RUNNING }?.let { TestResultLine(it) }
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
            Icon(Icons.Filled.PlayArrow, contentDescription = "Probar", tint = KarooColors.Button)
        }
    }
}

@Composable
private fun TestResultLine(result: LightTestResult) {
    val color =
        when (result.state) {
            LightTestResult.State.OK -> KarooColors.Green
            LightTestResult.State.FAILED -> KarooColors.Red
            else -> KarooColors.TextSecondary
        }
    KarooDescription(result.message, color = color)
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

            KarooSectionHeader(
                "Configuración de la luz",
                if (light.partOfRadar) {
                    "Luz integrada en un radar: la gestiona Karoo. Si la configuras aquí puede chocar con Karoo."
                } else {
                    "Al iniciar una actividad la luz usa el modo de día o de noche según la hora."
                },
            )

            val role = assignment?.role
            KarooRow(
                label = "Posición",
                icon = Icons.Outlined.SwapVert,
                value = if (role == null) "Ninguna" else roleLabel(role),
                onClick = {
                    // Ninguna → Delantera → Trasera → Ninguna
                    update(
                        role =
                            when (role) {
                                null -> LightRole.FRONT
                                LightRole.FRONT -> LightRole.REAR
                                LightRole.REAR -> null
                            },
                    )
                },
            )

            if (assignment != null) {
                KarooRow(label = "Modo de día", icon = Icons.Outlined.LightMode)
                for (mode in modes) {
                    KarooRadioRow(mode.displayName, assignment.dayMode == mode.id) { update(day = mode.id) }
                }
                Spacer(modifier = Modifier.height(6.dp))
                KarooRow(label = "Modo de noche", icon = Icons.Outlined.DarkMode)
                for (mode in modes) {
                    KarooRadioRow(mode.displayName, assignment.nightMode == mode.id) { update(night = mode.id) }
                }
                Spacer(modifier = Modifier.height(6.dp))
                if (assignment.role == LightRole.REAR) {
                    KarooToggleRow(
                        label = "Parpadeo con radar",
                        subLabel = "Parpadea si se acerca un vehículo y la luz está apagada",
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
                subLabel = "Parpadea 3 segundos y se apaga",
                onClick = onTest,
            )
            testResult?.takeIf { it.state != LightTestResult.State.RUNNING }?.let { TestResultLine(it) }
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
