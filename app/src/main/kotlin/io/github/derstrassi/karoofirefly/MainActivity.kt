package io.github.derstrassi.karoofirefly

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import io.github.derstrassi.karoofirefly.data.LightControllerSettings
import io.github.derstrassi.karoofirefly.data.PreferencesRepository
import io.github.derstrassi.karoofirefly.engine.AmbientLightSensor
import io.github.derstrassi.karoofirefly.ui.screens.SettingsScreen
import io.github.derstrassi.karoofirefly.ui.theme.AppTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

class MainActivity : ComponentActivity() {
    private lateinit var repository: PreferencesRepository
    private lateinit var luxSensor: AmbientLightSensor
    private var ownsLuxSensor = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Karoo's own settings pages have no status bar; hide it so this screen looks the same.
        WindowCompat.getInsetsController(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.statusBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }

        repository = PreferencesRepository(applicationContext)
        val ext = KarooLightControllerExtension.getInstance()
        if (ext != null) {
            luxSensor = ext.ambientLightSensor
        } else {
            luxSensor = AmbientLightSensor(applicationContext)
            ownsLuxSensor = true
            luxSensor.start()
        }

        val extensionFlow =
            flow {
                while (true) {
                    val instance = KarooLightControllerExtension.getInstance()
                    if (instance != null) {
                        emit(instance)
                        return@flow
                    }
                    delay(500.milliseconds)
                }
            }

        @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
        val luxFlow =
            extensionFlow.flatMapLatest {
                it.setSettingsUiActive(true)
                if (ownsLuxSensor) {
                    luxSensor.stop()
                    ownsLuxSensor = false
                }
                it.ambientLightSensor.currentLux
            }

        val initialLux = luxSensor.currentLux.value
        setContent {
            AppTheme {
                val settings by repository.settingsFlow.collectAsState(initial = LightControllerSettings())

                val luxValue by luxFlow.collectAsState(initial = initialLux)
                val ext = KarooLightControllerExtension.getInstance()
                val lights =
                    ext
                        ?.discoveredLights
                        ?.collectAsState(initial = emptyList())
                        ?.value ?: emptyList()
                val antStatus =
                    ext
                        ?.lightControl
                        ?.status
                        ?.collectAsState()
                        ?.value ?: io.github.derstrassi.karoofirefly.karoo.AntLinkStatus.Idle
                val sunTimes =
                    ext
                        ?.sunTimes
                        ?.collectAsState()
                        ?.value
                val testResults =
                    ext
                        ?.testResults
                        ?.collectAsState()
                        ?.value ?: emptyMap()

                SettingsScreen(
                    settings = settings,
                    discoveredLights = lights,
                    currentLux = luxValue,
                    onSave = { newSettings ->
                        lifecycleScope.launch {
                            repository.updateSettings(newSettings)
                            KarooLightControllerExtension.getInstance()?.let { ext ->
                                ext.engine.settings = newSettings
                                ext.engine.updateAmbientSensor()
                            }
                        }
                    },
                    onUpdateAssignment = { deviceId, updated ->
                        lifecycleScope.launch {
                            val newAssignments =
                                settings.lightAssignments
                                    .filter { it.deviceId != deviceId }
                                    .let { list -> if (updated != null) list + updated else list }
                            val newSettings = settings.copy(lightAssignments = newAssignments)
                            repository.updateSettings(newSettings)
                            KarooLightControllerExtension.getInstance()?.let { ext ->
                                ext.engine.settings = newSettings
                                ext.onAssignmentChanged()
                            }
                        }
                    },
                    onDeleteLight = { light ->
                        lifecycleScope.launch {
                            val newAssignments = settings.lightAssignments.filter { it.deviceId != light.id }
                            val newSettings = settings.copy(lightAssignments = newAssignments)
                            repository.updateSettings(newSettings)
                            KarooLightControllerExtension.getInstance()?.let { ext ->
                                ext.engine.settings = newSettings
                                ext.resetLight(light.id)
                                ext.onAssignmentChanged()
                            }
                        }
                    },
                    antStatus = antStatus,
                    sunTimes = sunTimes,
                    testResults = testResults,
                    onTestLight = { light ->
                        KarooLightControllerExtension.getInstance()?.testLight(light)
                    },
                    onBack = { onBackPressedDispatcher.onBackPressed() },
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        // Hold the light session only while the UI is actually visible.
        KarooLightControllerExtension.getInstance()?.setSettingsUiActive(true)
    }

    override fun onStop() {
        super.onStop()
        // Release the SensorService light claim when the UI leaves the foreground
        // so Karoo's own light control regains it (unless a ride is active).
        KarooLightControllerExtension.getInstance()?.setSettingsUiActive(false)
    }

    override fun onDestroy() {
        KarooLightControllerExtension.getInstance()?.setSettingsUiActive(false)
        if (ownsLuxSensor) {
            luxSensor.stop()
        }
        super.onDestroy()
    }
}
