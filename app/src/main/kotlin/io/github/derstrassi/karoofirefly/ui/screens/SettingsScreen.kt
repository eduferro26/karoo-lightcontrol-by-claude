package io.github.derstrassi.karoofirefly.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.derstrassi.karoofirefly.BuildConfig
import io.github.derstrassi.karoofirefly.DiscoveredLight
import io.github.derstrassi.karoofirefly.LightTestResult
import io.github.derstrassi.karoofirefly.karoo.AntLinkStatus
import io.github.derstrassi.karoofirefly.R
import io.github.derstrassi.karoofirefly.data.LightAssignment
import io.github.derstrassi.karoofirefly.data.LightControlMode
import io.github.derstrassi.karoofirefly.data.LightControllerSettings
import io.github.derstrassi.karoofirefly.data.LightProtocol
import io.github.derstrassi.karoofirefly.data.LightRole
import java.util.Calendar

@Composable
fun SettingsScreen(
    settings: LightControllerSettings,
    discoveredLights: List<DiscoveredLight> = emptyList(),
    currentLux: Float = 0f,
    sunriseTime: Calendar? = null,
    sunsetTime: Calendar? = null,
    onSave: (LightControllerSettings) -> Unit,
    onUpdateAssignment: (String, LightAssignment?) -> Unit = { _, _ -> },
    onDeleteLight: (DiscoveredLight) -> Unit = {},
    onTestMode: (String, String) -> Unit = { _, _ -> },
    antStatus: AntLinkStatus = AntLinkStatus.Idle,
    testResults: Map<String, LightTestResult> = emptyMap(),
    onTestLight: (DiscoveredLight) -> Unit = {},
    onBack: () -> Unit = {},
) {
    var dawnOffset by remember(settings) { mutableFloatStateOf(settings.dawnOffsetMinutes.toFloat()) }
    var duskOffset by remember(settings) { mutableFloatStateOf(settings.duskOffsetMinutes.toFloat()) }
    var autoOn by remember(settings) { mutableStateOf(settings.autoOnWithRide) }
    var autoOff by remember(settings) { mutableStateOf(settings.autoOffWithRide) }
    var autoOffPause by remember(settings) { mutableStateOf(settings.autoOffOnPause) }
    var keepOnAtNight by remember(settings) { mutableStateOf(settings.keepLightsOnAtNightWhilePaused) }
    var useTimeBased by remember(settings) { mutableStateOf(settings.useTimeBased) }
    var useAmbientLight by remember(settings) { mutableStateOf(settings.useAmbientLight) }
    var nightThreshold by remember(settings) { mutableIntStateOf(settings.ambientNightThreshold) }
    var zoneNotifications by remember(settings) { mutableStateOf(settings.zoneNotificationsEnabled) }

    fun saveSettings() {
        onSave(
            settings.copy(
                dawnOffsetMinutes = dawnOffset.toInt(),
                duskOffsetMinutes = duskOffset.toInt(),
                autoOnWithRide = autoOn,
                autoOffWithRide = autoOff,
                autoOffOnPause = autoOffPause,
                keepLightsOnAtNightWhilePaused = keepOnAtNight,
                lightControlMode = LightControlMode.fromFlags(useTimeBased, useAmbientLight).name,
                ambientNightThreshold = nightThreshold,
                zoneNotificationsEnabled = zoneNotifications,
            ),
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = KarooBackButtonClearance),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Karoo LightControl", style = MaterialTheme.typography.headlineSmall)
            Image(
                painter = painterResource(R.drawable.ic_firefly),
                contentDescription = "Karoo LightControl",
                modifier = Modifier.size(40.dp),
            )
        }
        Text(
            "Automatic light control for the lights paired in Karoo's sensors.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(modifier = Modifier.height(24.dp))

        // Connected Lights
        Text("Connected Lights", style = MaterialTheme.typography.titleSmall)
        AntStatusLine(antStatus)
        Spacer(modifier = Modifier.height(8.dp))

        var selectedLight by remember { mutableStateOf<DiscoveredLight?>(null) }

        val discoveredIds = discoveredLights.map { it.id }.toSet()
        val savedButNotFound = settings.lightAssignments.filter { it.deviceId !in discoveredIds }

        val allLights =
            (
                discoveredLights +
                    savedButNotFound.map {
                        DiscoveredLight(it.deviceId, it.deviceName, null, it.protocol, connected = false)
                    }
            ).sortedWith(
                compareBy {
                    val isConfigured = settings.lightAssignments.any { a -> a.deviceId == it.id }
                    when {
                        !isConfigured -> 0
                        it.connected -> 1
                        else -> 2
                    }
                },
            )

        if (allLights.isEmpty()) {
            Text(
                "No lights found. Pair lights in Karoo's sensor settings.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            allLights.forEachIndexed { index, light ->
                val assignment = settings.lightAssignments.find { it.deviceId == light.id }
                LightRow(
                    light = light,
                    role = assignment?.role,
                    onClick = { selectedLight = light },
                    testResult = testResults[light.id],
                    onTest = { onTestLight(light) },
                )
                if (index < allLights.lastIndex) {
                    Spacer(modifier = Modifier.height(4.dp))
                }
            }
        }

        selectedLight?.let { light ->
            val assignment = settings.lightAssignments.find { it.deviceId == light.id }
            LightDetailDialog(
                light = light,
                assignment = assignment,
                onUpdateAssignment = { updated ->
                    onUpdateAssignment(light.id, updated)
                },
                onTestMode = { deviceId, modeName -> onTestMode(deviceId, modeName) },
                onDelete = { onDeleteLight(light) },
                onDismiss = { selectedLight = null },
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        HorizontalDivider()
        Spacer(modifier = Modifier.height(8.dp))

        // Light Control Mode switches
        Text("Light Control", style = MaterialTheme.typography.titleSmall)
        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Time-based (sunrise/sunset)", modifier = Modifier.weight(1f))
            Switch(checked = useTimeBased, onCheckedChange = {
                useTimeBased = it
                saveSettings()
            })
        }

        if (useTimeBased) {
            Column(modifier = Modifier.padding(start = 16.dp)) {
                Spacer(modifier = Modifier.height(12.dp))

                val dayStartText =
                    sunriseTime?.let { sr ->
                        val start = (sr.clone() as Calendar).apply { add(Calendar.MINUTE, dawnOffset.toInt()) }
                        "%02d:%02d".format(start.get(Calendar.HOUR_OF_DAY), start.get(Calendar.MINUTE))
                    }
                Text("Day starts at: ${dayStartText ?: "—"}")
                Text(
                    "Offset: ${dawnOffset.toInt()} min from sunrise",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Slider(
                    value = dawnOffset,
                    onValueChange = { dawnOffset = it },
                    onValueChangeFinished = { saveSettings() },
                    valueRange = -180f..180f,
                    steps = 35,
                )

                Spacer(modifier = Modifier.height(8.dp))

                val nightStartText =
                    sunsetTime?.let { ss ->
                        val start = (ss.clone() as Calendar).apply { add(Calendar.MINUTE, duskOffset.toInt()) }
                        "%02d:%02d".format(start.get(Calendar.HOUR_OF_DAY), start.get(Calendar.MINUTE))
                    }
                Text("Night starts at: ${nightStartText ?: "—"}")
                Text(
                    "Offset: ${duskOffset.toInt()} min from sunset",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Slider(
                    value = duskOffset,
                    onValueChange = { duskOffset = it },
                    onValueChangeFinished = { saveSettings() },
                    valueRange = -180f..180f,
                    steps = 35,
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        HorizontalDivider()
        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Ambient Light Sensor", modifier = Modifier.weight(1f))
            Switch(checked = useAmbientLight, onCheckedChange = {
                useAmbientLight = it
                saveSettings()
            })
        }

        if (useAmbientLight) {
            Column(modifier = Modifier.padding(start = 16.dp)) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    "Current: %.1f Lux".format(currentLux),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    "Sensor updates on movement only!",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Spacer(modifier = Modifier.height(12.dp))
                Text("Night below: $nightThreshold Lux")
                Slider(
                    value = nightThreshold.toFloat(),
                    onValueChange = { nightThreshold = it.toInt() },
                    onValueChangeFinished = { saveSettings() },
                    valueRange = 10f..500f,
                    steps = 48,
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        HorizontalDivider()
        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Auto-on with ride", modifier = Modifier.weight(1f))
            Switch(checked = autoOn, onCheckedChange = {
                autoOn = it
                saveSettings()
            })
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Auto-off with ride", modifier = Modifier.weight(1f))
            Switch(checked = autoOff, onCheckedChange = {
                autoOff = it
                saveSettings()
            })
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Auto-off on pause", modifier = Modifier.weight(1f))
            Switch(checked = autoOffPause, onCheckedChange = {
                autoOffPause = it
                saveSettings()
            })
        }

        if (autoOffPause) {
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Keep on at night", modifier = Modifier.weight(1f))
                Switch(checked = keepOnAtNight, onCheckedChange = {
                    keepOnAtNight = it
                    saveSettings()
                })
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Zone change notifications", modifier = Modifier.weight(1f))
            Switch(checked = zoneNotifications, onCheckedChange = {
                zoneNotifications = it
                saveSettings()
            })
        }

        Spacer(modifier = Modifier.height(16.dp))
        Text(
            "Version ${BuildConfig.VERSION_NAME} (${BuildConfig.GIT_SHA})",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth(),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
    }

    KarooBackButton(onClick = onBack, modifier = Modifier.align(Alignment.BottomStart))
    }
}

@Composable
private fun ProtocolBadge(protocol: LightProtocol) {
    val badgeShape = RoundedCornerShape(4.dp)
    when (protocol) {
        LightProtocol.ANT_PLUS -> {
            Text(
                "ANT+",
                modifier =
                    Modifier
                        .border(1.dp, Color(0xFF616161), badgeShape)
                        .padding(horizontal = 4.dp, vertical = 1.dp),
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF616161),
                fontSize = 9.sp,
            )
        }
    }
}

/** Bottom padding so the last settings row can scroll clear of the back button. */
private val KarooBackButtonClearance = 88.dp

/**
 * Back control in Karoo's own style: a half-pill flush with the left edge, at the bottom, level with
 * the lower-left hardware button, so the touch target and the physical key are in the same place.
 * Karoo hides Android's navigation bar; this does exactly what the hardware back button does.
 */
@Composable
private fun KarooBackButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier =
            modifier
                .padding(bottom = 20.dp)
                .size(width = 64.dp, height = 56.dp)
                .background(
                    Color(0xFFCFE1F4),
                    RoundedCornerShape(topStart = 0.dp, bottomStart = 0.dp, topEnd = 28.dp, bottomEnd = 28.dp),
                ).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = "Atrás",
            tint = Color(0xFF1F2937),
            modifier = Modifier.size(22.dp),
        )
    }
}

@Composable
private fun AntStatusLine(status: AntLinkStatus) {
    val (text, color) =
        when (status) {
            AntLinkStatus.Idle -> "ANT+: en reposo" to MaterialTheme.colorScheme.onSurfaceVariant
            AntLinkStatus.Connecting -> "ANT+: conectando con Karoo…" to MaterialTheme.colorScheme.onSurfaceVariant
            AntLinkStatus.Ready -> "ANT+: conexión con Karoo OK" to Color(0xFF2E7D32)
            is AntLinkStatus.Error -> "ANT+: ${status.message}" to MaterialTheme.colorScheme.error
        }
    Text(text, style = MaterialTheme.typography.bodySmall, color = color)
}

@Composable
private fun TestResultText(result: LightTestResult) {
    val color =
        when (result.state) {
            LightTestResult.State.RUNNING -> MaterialTheme.colorScheme.onSurfaceVariant
            LightTestResult.State.OK -> Color(0xFF2E7D32)
            LightTestResult.State.WARNING -> Color(0xFFB26A00)
            LightTestResult.State.FAILED -> MaterialTheme.colorScheme.error
        }
    Text(
        result.message,
        style = MaterialTheme.typography.bodySmall,
        color = color,
        modifier = Modifier.padding(horizontal = 4.dp),
    )
}

@Composable
private fun LightRow(
    light: DiscoveredLight,
    role: LightRole?,
    onClick: () -> Unit,
    testResult: LightTestResult? = null,
    onTest: () -> Unit = {},
) {
    val isConfigured = role != null
    val alpha = if (light.connected || !isConfigured) 1f else 0.4f
    val roleLabel =
        when {
            role == LightRole.FRONT -> "Front"
            role == LightRole.REAR -> "Rear"
            light.partOfRadar -> "Radar · Karoo"
            else -> "Tap to configure"
        }
    val statusColor =
        when {
            !isConfigured && light.partOfRadar -> MaterialTheme.colorScheme.onSurfaceVariant
            !isConfigured -> MaterialTheme.colorScheme.tertiary
            !light.connected -> MaterialTheme.colorScheme.onSurfaceVariant
            else -> MaterialTheme.colorScheme.primary
        }
    val backgroundColor =
        when {
            !isConfigured && light.partOfRadar -> Color.Transparent
            !isConfigured -> Color(0xFFFFE082)
            !light.connected -> Color(0xFFE0E0E0)
            else -> Color.Transparent
        }

    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(backgroundColor, shape = MaterialTheme.shapes.small)
                .clickable(onClick = onClick)
                .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).alpha(alpha)) {
            Text(light.name)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                ProtocolBadge(light.protocol)
                val infoText =
                    listOfNotNull(
                        light.manufacturer,
                        if (!light.connected) "Disconnected" else null,
                    ).joinToString(" · ")
                if (infoText.isNotEmpty()) {
                    Text(
                        infoText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        Text(
            roleLabel,
            style = MaterialTheme.typography.bodySmall,
            color = statusColor,
        )
        // Same control as the per-mode test in the light dialog, so the app looks consistent.
        if (testResult?.state == LightTestResult.State.RUNNING) {
            Box(modifier = Modifier.size(32.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
            }
        } else {
            IconButton(onClick = onTest, modifier = Modifier.size(32.dp)) {
                Icon(
                    Icons.Default.PlayArrow,
                    contentDescription = "Probar ${light.name}",
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
    testResult?.let { TestResultText(it) }
}
