package io.github.derstrassi.karoofirefly

import io.github.derstrassi.karoofirefly.data.DayTimeZone
import io.github.derstrassi.karoofirefly.data.LightProtocol
import io.github.derstrassi.karoofirefly.data.LightAssignment
import io.github.derstrassi.karoofirefly.data.LightRole
import io.github.derstrassi.karoofirefly.data.PreferencesRepository
import io.github.derstrassi.karoofirefly.data.modeProviderFor
import io.github.derstrassi.karoofirefly.datatypes.LightBatteryDataType
import io.github.derstrassi.karoofirefly.datatypes.LightStatusDataType
import io.github.derstrassi.karoofirefly.datatypes.ModeSwitchDataType
import io.github.derstrassi.karoofirefly.engine.AmbientLightSensor
import io.github.derstrassi.karoofirefly.engine.LightControlEngine
import io.github.derstrassi.karoofirefly.engine.TimeBasedController
import io.github.derstrassi.karoofirefly.karoo.AntLinkStatus
import io.github.derstrassi.karoofirefly.karoo.KarooLightControl
import io.github.derstrassi.karoofirefly.light.LightController
import io.hammerhead.karooext.KarooSystemService
import io.hammerhead.karooext.extension.KarooExtension
import io.hammerhead.karooext.models.ActiveRideProfile
import io.hammerhead.karooext.models.DataType
import io.hammerhead.karooext.models.InRideAlert
import io.hammerhead.karooext.models.OnLocationChanged
import io.hammerhead.karooext.models.OnStreamState
import io.hammerhead.karooext.models.PlayBeepPattern
import io.hammerhead.karooext.models.RideState
import io.hammerhead.karooext.models.SavedDevices
import io.hammerhead.karooext.models.StreamState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber
import kotlin.coroutines.resume
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration.Companion.milliseconds

data class DiscoveredLight(
    val id: String,
    val name: String,
    val manufacturer: String? = null,
    val protocol: LightProtocol = LightProtocol.ANT_PLUS,
    val connected: Boolean = true,
    val batteryPercent: Int? = null,
    val batteryStatus: String? = null,
    val temperature: Int? = null,
    /** Light built into a radar (e.g. Garmin Varia RTL). Karoo manages it; we leave it alone by default. */
    val partOfRadar: Boolean = false,
)

/** Outcome of the per-light "Probar" (test) button in the pairing list. */
data class LightTestResult(
    val state: State,
    val message: String,
) {
    enum class State { RUNNING, OK, WARNING, FAILED }
}

class KarooLightControllerExtension : KarooExtension("karoo-lightcontrol", BuildConfig.VERSION_NAME) {
    companion object {
        const val TAG = "LightController"
        private const val TEST_ON_MS = 3_000L
        private const val TEST_READY_TIMEOUT_MS = 6_000L
        private const val TEST_RESULT_VISIBLE_MS = 8_000L
        private const val RIDE_START_REAPPLY_DELAY_MS = 8_000L
        private const val RIDE_WATCHDOG_INTERVAL_MS = 30_000L
        private const val RECONNECT_REAPPLY_MIN_INTERVAL_MS = 30_000L
        private const val BIKE_LIGHT_DATA_TYPE = "TYPE_BIKE_LIGHT_ID"
        private const val DEVICE_TYPE_BIKE_LIGHT = 35

        @Volatile
        private var instance: KarooLightControllerExtension? = null

        fun getInstance(): KarooLightControllerExtension? = instance
    }

    init {
        instance = this
    }

    internal lateinit var karooSystem: KarooSystemService
    internal lateinit var lightControl: KarooLightControl
    private val lightControllers = mutableMapOf<LightProtocol, LightController>()
    internal lateinit var timeController: TimeBasedController
    internal lateinit var ambientLightSensor: AmbientLightSensor
    internal lateinit var engine: LightControlEngine
    internal lateinit var repository: PreferencesRepository

    private val antLights = MutableStateFlow<List<DiscoveredLight>>(emptyList())
    private val _discoveredLights = MutableStateFlow<List<DiscoveredLight>>(emptyList())
    val discoveredLights: StateFlow<List<DiscoveredLight>> = _discoveredLights

    private val _testResults = MutableStateFlow<Map<String, LightTestResult>>(emptyMap())

    /** Latest test outcome per light id, for the pairing list. */
    val testResults: StateFlow<Map<String, LightTestResult>> = _testResults

    /** Today's sunrise/sunset as the app computes them; day/night switches exactly at these. */
    val sunTimes get() = timeController.sunTimes

    private var savedDevicesConsumerId: String? = null
    private var radarConsumerId: String? = null

    @Volatile private var radarThreatActive = false

    @Volatile private var settingsUiActive = false

    @Volatile private var rideActive = false

    /** Active Karoo ride profile is an indoor one (trainer): lights are left alone. */
    @Volatile private var indoorProfile = false

    /** An enabled radar is saved in Karoo's sensors; only then is radar monitoring started. */
    @Volatile private var radarAvailable = false

    private val lastReconnectReapply = ConcurrentHashMap<String, Long>()

    private val extensionScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override val types by lazy {
        listOf(
            LightStatusDataType(engine),
            ModeSwitchDataType(engine),
            LightBatteryDataType(engine, discoveredLights),
        )
    }

    override fun onCreate() {
        super.onCreate()
        Timber.d("$TAG: Extension onCreate")

        karooSystem = KarooSystemService(applicationContext)
        repository = PreferencesRepository(applicationContext)
        lightControl = KarooLightControl(applicationContext)
        lightControllers[LightProtocol.ANT_PLUS] = lightControl
        timeController = TimeBasedController()
        ambientLightSensor = AmbientLightSensor(applicationContext)
        engine = LightControlEngine(timeController, ambientLightSensor)

        engine.onApplyZone = { zone ->
            for (assignment in engine.settings.lightAssignments) {
                val modeName = if (zone == null) "OFF" else assignment.modeForZone(zone)
                lightControllers[assignment.protocol]?.setMode(assignment.deviceId, modeName)
            }
            updateRadarMonitoring()
        }

        engine.onApplyZoneToDevice = { zone, deviceId ->
            val assignment = engine.settings.lightAssignments.find { it.deviceId == deviceId }
            if (assignment != null) {
                val zoneMode = if (zone == null) "OFF" else assignment.modeForZone(zone)
                // Preserve an in-progress radar warning on this light instead of overriding it with OFF.
                val modeName =
                    if (radarThreatActive && radarFlashEnabled(assignment)) {
                        warningMode(assignment.deviceId, zoneMode)
                    } else {
                        zoneMode
                    }
                lightControllers[assignment.protocol]?.setMode(assignment.deviceId, modeName)
            }
        }

        engine.onZoneChange = { oldZone, newZone, reason ->
            if (engine.settings.zoneNotificationsEnabled && engine.state.value != LightControlEngine.EngineState.IDLE &&
                engine.settings.lightAssignments.isNotEmpty()
            ) {
                playNotificationSound()
                karooSystem.dispatch(
                    InRideAlert(
                        id = "zone-change",
                        icon = R.drawable.ic_firefly,
                        title = "${zoneName(oldZone)} → ${zoneName(newZone)} ($reason)",
                        detail = buildModeDetail(newZone),
                        autoDismissMs = 30000,
                        backgroundColor = android.R.color.black,
                        textColor = android.R.color.white,
                    ),
                )
            }
        }

        // Lights come only from Karoo's own sensor list (ANT+), with their live connection state.
        extensionScope.launch {
            combine(antLights, lightControl.connectionStates) { ant, connStates ->
                ant.map { it.copy(connected = connStates[it.id] == "CONNECTED") }
            }.collect { merged ->
                _discoveredLights.value = merged
            }
        }

        // When the SensorService light session becomes ready (we bind lazily on ride/UI),
        // re-apply the current zone so ANT+ lights catch up despite the async bind.
        // Also after a reconnect: listeners are gone with the old session, so register them again.
        lightControl.onServiceReady = {
            for (info in antDeviceCache) {
                lightControl.registerConnectionState(info.id)
                lightControl.registerForLightParameters(info.id)
            }
            engine.activeZone.value?.let { zone -> engine.onApplyZone?.invoke(zone) }
        }

        // Karoo often finds ANT+ lights 10-30 s after the ride starts. A mode sent before that is
        // lost, and the engine only re-sends on a zone change, so the light stayed in whatever
        // state Karoo or the rider left it. Re-apply the zone whenever a light becomes CONNECTED.
        extensionScope.launch {
            var previous = emptyMap<String, String>()
            lightControl.connectionStates.collect { states ->
                for ((id, state) in states) {
                    if (state == "CONNECTED" && previous[id] != "CONNECTED") {
                        // Only during a ride: outside one, Karoo/the rider own the light, and
                        // re-sending OFF would switch off a light the rider just turned on.
                        // Throttled so a flapping connection cannot make the light flicker.
                        val now = System.currentTimeMillis()
                        val last = lastReconnectReapply[id] ?: 0L
                        if (rideActive && !indoorProfile && now - last >= RECONNECT_REAPPLY_MIN_INTERVAL_MS) {
                            lastReconnectReapply[id] = now
                            Timber.d("$TAG: ANT+ light $id connected, re-applying active zone")
                            engine.reapplyActiveZone(id)
                        }
                    }
                }
                previous = states
            }
        }

        // ANT+ lights report where they are mounted. Use it to set them up without asking the
        // rider: role from the light, sensible day/night modes from what the light supports.
        extensionScope.launch {
            combine(antLights, lightControl.locations, lightControl.supportedModes) { lights, locs, modes ->
                Triple(lights, locs, modes)
            }.collect { (lights, locs, modes) ->
                for (light in lights) {
                    val role =
                        roleFromLocation(locs[light.id])
                            ?: (if (light.partOfRadar) LightRole.REAR else null)
                            ?: continue
                    val supported = modes[light.id] ?: continue
                    autoAssign(light, role, supported)
                }
            }
        }

        karooSystem.connect { connected ->
            Timber.d("$TAG: Karoo system connected=$connected")
            if (connected) {
                setupConsumers()
                loadSettings()
            }
        }
    }

    private fun setupConsumers() {
        karooSystem.addConsumer<OnLocationChanged> { event ->
            timeController.onLocationUpdate(event.lat, event.lng)
            saveLastLocation(event.lat, event.lng)
        }

        karooSystem.addConsumer<ActiveRideProfile> { event ->
            val indoor = event.profile.indoor
            if (indoor != indoorProfile) {
                Timber.d("$TAG: active profile '${event.profile.name}' indoor=$indoor")
            }
            indoorProfile = indoor
        }

        karooSystem.addConsumer<RideState> { state ->
            handleRideState(state)
        }

        // Keep the light list and radar availability in sync with Karoo's own sensor list.
        discoverKarooLights()
    }

    private var rideWatchdog: kotlinx.coroutines.Job? = null

    /**
     * During a ride, check every 30 s that the session with Karoo's sensor service is alive. If it
     * dropped, every later mode change (day → night) was silently lost until the next ride.
     */
    private fun startRideWatchdog() {
        rideWatchdog?.cancel()
        rideWatchdog =
            extensionScope.launch {
                while (rideActive) {
                    kotlinx.coroutines.delay(RIDE_WATCHDOG_INTERVAL_MS.milliseconds)
                    if (rideActive) lightControl.ensureConnected()
                }
            }
    }

    private fun handleRideState(state: RideState) {
        when (state) {
            is RideState.Recording -> {
                if (indoorProfile) {
                    Timber.d("$TAG: indoor profile, not controlling lights")
                    return
                }
                val starting = !rideActive
                rideActive = true
                lightControl.bind()
                engine.onRideStart()
                if (starting) {
                    startRideWatchdog()
                    // Karoo's own Auto Control switches the lights on at ride start in its default
                    // mode. Re-send ours a few seconds later so it is the one that sticks.
                    extensionScope.launch {
                        kotlinx.coroutines.delay(RIDE_START_REAPPLY_DELAY_MS.milliseconds)
                        if (rideActive) engine.reapplyActiveZone()
                    }
                }
                discoverKarooLights()
                updateRadarMonitoring()
            }

            is RideState.Paused -> {
                if (rideActive) engine.onRidePause()
            }

            is RideState.Idle -> {
                if (!rideActive) return
                rideActive = false
                rideWatchdog?.cancel()
                rideWatchdog = null
                stopRadarMonitoring()
                engine.onRideStop()
                if (!settingsUiActive) lightControl.unbind()
            }
        }
    }

    private val locationPrefs by lazy { getSharedPreferences("last_location", MODE_PRIVATE) }
    private var lastLocationSaveMs = 0L

    /**
     * Sunrise/sunset need a position. Karoo only sends one once GPS has a fix, so without this the
     * time-based mode assumed "day" until then (e.g. starting at night or indoors). Keep the last
     * position (saved at most every 10 minutes) and use it at startup.
     */
    private fun saveLastLocation(
        lat: Double,
        lng: Double,
    ) {
        val now = System.currentTimeMillis()
        if (now - lastLocationSaveMs < 10 * 60_000L) return
        lastLocationSaveMs = now
        locationPrefs.edit().putFloat("lat", lat.toFloat()).putFloat("lng", lng.toFloat()).apply()
    }

    private fun restoreLastLocation() {
        if (timeController.hasSunData()) return
        if (!locationPrefs.contains("lat")) return
        val lat = locationPrefs.getFloat("lat", 0f).toDouble()
        val lng = locationPrefs.getFloat("lng", 0f).toDouble()
        Timber.d("$TAG: using last saved position for sunrise/sunset")
        timeController.onLocationUpdate(lat, lng)
    }

    private fun loadSettings() {
        extensionScope.launch {
            var settings = repository.settingsFlow.first()
            val migrated = settings.migrateProfilesToAssignments()
            if (migrated != settings) {
                repository.updateSettings(migrated)
                settings = migrated
            }
            engine.settings = settings
            restoreLastLocation()
            engine.updateAmbientSensor()
        }
    }

    fun testMode(
        deviceId: String,
        modeName: String,
    ) {
        val assignment = engine.settings.lightAssignments.find { it.deviceId == deviceId } ?: return
        extensionScope.launch {
            lightControllers[assignment.protocol]?.setMode(deviceId, modeName)
            kotlinx.coroutines.delay(3000.milliseconds)
            lightControllers[assignment.protocol]?.setMode(deviceId, "OFF")
        }
    }

    /**
     * Pairing-list test button: a short, bounded check. The light flashes for [TEST_ON_MS], is put
     * back (off, or the mode the engine wants during a ride) and the result disappears after
     * [TEST_RESULT_VISIBLE_MS]. The whole test can never take longer than about 10 s.
     */
    fun testLight(light: DiscoveredLight) {
        if (_testResults.value[light.id]?.state == LightTestResult.State.RUNNING) return
        extensionScope.launch {
            setTestResult(light.id, LightTestResult.State.RUNNING, "Probando…")
            val result =
                try {
                    withTimeoutOrNull(TEST_READY_TIMEOUT_MS + TEST_ON_MS + 2_000L) {
                        testAntLight(light)
                    } ?: LightTestResult(LightTestResult.State.FAILED, "Sin respuesta de Karoo.").also {
                        restoreAfterTest(light)
                    }
                } catch (e: Exception) {
                    Timber.e(e, "$TAG: test of ${light.id} failed")
                    LightTestResult(LightTestResult.State.FAILED, "Error: ${e.javaClass.simpleName}")
                }
            _testResults.update { it + (light.id to result) }
            kotlinx.coroutines.delay(TEST_RESULT_VISIBLE_MS.milliseconds)
            _testResults.update { if (it[light.id] == result) it - light.id else it }
        }
    }

    private fun setTestResult(
        id: String,
        state: LightTestResult.State,
        message: String,
    ) {
        _testResults.update { it + (id to LightTestResult(state, message)) }
    }

    /** A mode that is easy to spot: a flash if the light has one, else any non-OFF mode. */
    private fun pickTestMode(light: DiscoveredLight): String? {
        val modes =
            modeProviderFor(light.protocol, light.id)
                .availableModes()
                .map { it.id }
                .filter { !it.equals("OFF", ignoreCase = true) }
        return modes.firstOrNull { it == "FAST_FLASH" }
            ?: modes.firstOrNull { it == "SLOW_FLASH" }
            ?: modes.firstOrNull { it.contains("FLASH", ignoreCase = true) }
            ?: modes.firstOrNull()
    }

    private suspend fun sendAnt(
        id: String,
        mode: String,
    ): Boolean =
        suspendCancellableCoroutine { cont ->
            lightControl.setLightModeAsync(id, mode) { ok -> if (cont.isActive) cont.resume(ok) }
        }

    @Suppress("ReturnCount")
    private suspend fun testAntLight(light: DiscoveredLight): LightTestResult {
        lightControl.bind()
        val status =
            withTimeoutOrNull(TEST_READY_TIMEOUT_MS) {
                lightControl.status.first { it is AntLinkStatus.Ready || it is AntLinkStatus.Error }
            }
        if (status == null) {
            return LightTestResult(LightTestResult.State.FAILED, "Karoo no responde. Reinicia la Karoo y prueba otra vez.")
        }
        if (status is AntLinkStatus.Error) return LightTestResult(LightTestResult.State.FAILED, status.message)

        val connState = lightControl.connectionStates.value[light.id]
        if (connState != null && connState != "CONNECTED") {
            return LightTestResult(
                LightTestResult.State.FAILED,
                "Karoo no tiene conectada la luz ($connState). Enciéndela y espera a que aparezca conectada.",
            )
        }
        val mode =
            pickTestMode(light)
                ?: return LightTestResult(LightTestResult.State.FAILED, "La luz no informa de ningún modo.")

        if (!sendAnt(light.id, mode)) {
            return LightTestResult(LightTestResult.State.FAILED, "Karoo no aceptó la orden.")
        }
        kotlinx.coroutines.delay(TEST_ON_MS.milliseconds)
        val confirmed = lightControl.reportedModes.value[light.id] == mode
        restoreAfterTest(light)
        return LightTestResult(
            LightTestResult.State.OK,
            if (confirmed) "OK: la luz confirmó el parpadeo." else "Orden enviada: la luz debería haber parpadeado.",
        )
    }

    /** After a test, put the light back where the engine wants it during a ride, else off. */
    private fun restoreAfterTest(light: DiscoveredLight) {
        val assigned = engine.settings.lightAssignments.any { it.deviceId == light.id }
        if (rideActive && assigned && engine.hasEverAppliedZone) {
            engine.reapplyActiveZone(light.id)
        } else {
            lightControllers[light.protocol]?.setMode(light.id, "OFF")
        }
    }

    private fun roleFromLocation(location: String?): LightRole? {
        val loc = location?.uppercase() ?: return null
        return when {
            "REAR" in loc || "TAIL" in loc || "BACK" in loc -> LightRole.REAR
            "FRONT" in loc || "HEAD" in loc -> LightRole.FRONT
            else -> null
        }
    }

    private val autoAssignLock = Any()

    // Lights already auto-assigned in this run, so deleting one in settings does not re-add it at once.
    private val autoAssignedIds = mutableSetOf<String>()

    private fun autoAssign(
        light: DiscoveredLight,
        role: LightRole,
        supported: Set<String>,
    ) {
        synchronized(autoAssignLock) {
            if (light.id in autoAssignedIds) return
            if (engine.settings.lightAssignments.any { it.deviceId == light.id }) return
            autoAssignedIds += light.id
            val nonOff = supported.filter { it != "OFF" }
            val flash =
                listOf("SLOW_FLASH", "FAST_FLASH").firstOrNull { it in nonOff }
                    ?: nonOff.firstOrNull { it.contains("FLASH") }
            val steady =
                listOf("STEADY1", "STEADY2", "STEADY3", "STEADY4", "STEADY5").firstOrNull { it in nonOff }
                    ?: nonOff.firstOrNull()
            val assignment =
                io.github.derstrassi.karoofirefly.data.LightAssignment(
                    deviceId = light.id,
                    deviceName = light.name,
                    role = role,
                    protocol = LightProtocol.ANT_PLUS,
                    dayMode = flash ?: steady ?: "OFF",
                    nightMode = steady ?: flash ?: "OFF",
                    // The point of controlling a radar's light: warn cars that are closing in.
                    radarWarnFlash = light.partOfRadar,
                )
            Timber.d("$TAG: auto-assigning ${light.name} as $role (day=${assignment.dayMode}, night=${assignment.nightMode})")
            val newSettings = engine.settings.copy(lightAssignments = engine.settings.lightAssignments + assignment)
            engine.settings = newSettings
            extensionScope.launch { repository.updateSettings(newSettings) }
            updateRadarMonitoring()
        }
    }

    /** "Restablecer configuración": forget the rider's choices and set the light up again from scratch. */
    fun resetLight(deviceId: String) {
        synchronized(autoAssignLock) { autoAssignedIds.remove(deviceId) }
        val light = antLights.value.find { it.id == deviceId } ?: return
        val role =
            roleFromLocation(lightControl.locations.value[deviceId])
                ?: (if (light.partOfRadar) LightRole.REAR else null)
                ?: return
        val supported = lightControl.supportedModes.value[deviceId] ?: return
        autoAssign(light, role, supported)
    }

    fun onAssignmentChanged() {
        // A light configured by hand (e.g. a radar light we skip by default) now needs listeners.
        for (a in engine.settings.lightAssignments) {
            lightControl.registerConnectionState(a.deviceId)
            lightControl.registerForLightParameters(a.deviceId)
        }
        updateRadarMonitoring()
    }

    fun setSettingsUiActive(active: Boolean) {
        Timber.d("$TAG: setSettingsUiActive=$active")
        settingsUiActive = active
        if (active) {
            lightControl.bind()
            discoverKarooLights()
        } else if (!rideActive) {
            lightControl.unbind()
        }
    }

    internal fun discoverKarooLights() {
        savedDevicesConsumerId?.let { karooSystem.removeConsumer(it) }
        extensionScope.launch {
            Timber.d("$TAG: Querying Karoo for saved bike light devices")
            savedDevicesConsumerId =
                karooSystem.addConsumer<SavedDevices> { savedDevices ->
                    val hasRadar =
                        savedDevices.devices.any { it.enabled && it.supportedDataTypes.contains(DataType.Type.RADAR) }
                    if (hasRadar != radarAvailable) {
                        Timber.d("$TAG: enabled radar in Karoo sensors: $hasRadar")
                        radarAvailable = hasRadar
                        updateRadarMonitoring()
                    }
                    val radarDevices = savedDevices.devices.filter { it.supportedDataTypes.contains(DataType.Type.RADAR) }
                    val lights =
                        savedDevices.devices
                            .filter { device ->
                                device.supportedDataTypes.contains(BIKE_LIGHT_DATA_TYPE) && device.enabled
                            }.filter { device ->
                                val parts = device.id.split("-")
                                parts.size >= 3 && parts[1].toIntOrNull() == DEVICE_TYPE_BIKE_LIGHT
                            }

                    antDeviceCache =
                        lights.map { device ->
                            val batteryText = device.details.lastBattery?.name
                            // ANT+ reports only a coarse BatteryStatus enum (no real percentage),
                            // so each level is mapped to a representative percentage within its
                            // bucket (see BatteryStatus.fromPercentage in karoo-ext). INVALID and an
                            // absent value yield null (shown as a placeholder).
                            val batteryPercent =
                                when (batteryText) {
                                    "NEW" -> 100
                                    "GOOD" -> 80
                                    "OK" -> 50
                                    "LOW" -> 20
                                    "CRITICAL" -> 5
                                    else -> null
                                }
                            val serial = device.details.serialNumber
                            val partOfRadar =
                                device.supportedDataTypes.contains(DataType.Type.RADAR) ||
                                    radarDevices.any { r ->
                                        r.id != device.id &&
                                            ((serial != null && r.details.serialNumber == serial) || r.name == device.name)
                                    } ||
                                    device.name.contains("RTL", ignoreCase = true)
                            AntDeviceInfo(
                                device.id,
                                device.name,
                                device.details.manufacturer,
                                batteryPercent,
                                batteryText,
                                partOfRadar,
                            )
                        }
                    updateAntLights()

                    Timber.d(
                        "$TAG: Found ${antDeviceCache.size} ANT+ bike light(s): ${antDeviceCache.joinToString {
                            "${it.name} (${it.id})"
                        }}",
                    )

                    // The light channel of every light is ours, radar lights included; the radar
                    // channel stays with Karoo.
                    for (info in antDeviceCache) {
                        lightControl.registerConnectionState(info.id)
                        lightControl.registerForLightParameters(info.id)
                    }
                }
        }
    }

    private data class AntDeviceInfo(
        val id: String,
        val name: String,
        val manufacturer: String?,
        val batteryPercent: Int?,
        val batteryStatus: String?,
        val partOfRadar: Boolean,
    )

    private var antDeviceCache = listOf<AntDeviceInfo>()

    private fun updateAntLights() {
        antLights.value =
            antDeviceCache.map { device ->
                DiscoveredLight(
                    id = device.id,
                    name = device.name,
                    manufacturer = device.manufacturer,
                    connected = lightControl.connectionStates.value[device.id] == "CONNECTED",
                    batteryPercent = device.batteryPercent,
                    batteryStatus = device.batteryStatus,
                    partOfRadar = device.partOfRadar,
                )
            }
    }

    private fun zoneName(zone: DayTimeZone): String =
        when (zone) {
            DayTimeZone.DAY -> "Día"
            DayTimeZone.NIGHT -> "Noche"
        }

    private fun buildModeDetail(zone: DayTimeZone?): String {
        if (zone == null) return "Luces apagadas"
        return engine.settings.lightAssignments.joinToString("\n") {
            val roleLabel =
                when (it.role) {
                    LightRole.FRONT -> "Del."
                    LightRole.REAR -> "Tras."
                }
            val modeId = it.modeForZone(zone)
            val displayName =
                modeProviderFor(it.protocol, it.deviceId)
                    .availableModes()
                    .find { m -> m.id == modeId }
                    ?.displayName ?: modeId
            "$roleLabel: $displayName"
        }
    }

    override fun onBonusAction(actionId: String) {
        Timber.d("$TAG: BonusAction $actionId")
        when (actionId) {
            "toggle-lights" -> {
                engine.onToggleLights()
                karooSystem.dispatch(
                    InRideAlert(
                        id = "light-toggle",
                        icon = R.drawable.ic_firefly,
                        title = "Luces",
                        detail = buildModeDetail(engine.activeZone.value),
                        autoDismissMs = 3000,
                        backgroundColor = android.R.color.black,
                        textColor = android.R.color.white,
                    ),
                )
            }

            "cycle-mode" -> {
                engine.onCycleMode()
                karooSystem.dispatch(
                    InRideAlert(
                        id = "light-mode",
                        icon = R.drawable.ic_firefly,
                        title = "Modo de luz",
                        detail = buildModeDetail(engine.activeZone.value),
                        autoDismissMs = 3000,
                        backgroundColor = android.R.color.black,
                        textColor = android.R.color.white,
                    ),
                )
            }
        }
    }

    private fun playNotificationSound() {
        karooSystem.dispatch(
            PlayBeepPattern(
                listOf(
                    PlayBeepPattern.Tone(frequency = 784, durationMs = 120),
                    PlayBeepPattern.Tone(frequency = null, durationMs = 60),
                    PlayBeepPattern.Tone(frequency = 988, durationMs = 120),
                    PlayBeepPattern.Tone(frequency = null, durationMs = 60),
                    PlayBeepPattern.Tone(frequency = 1319, durationMs = 250),
                ),
            ),
        )
    }

    private fun updateRadarMonitoring() {
        // Follow Karoo: only listen to the radar when one is saved and enabled, and during a ride.
        val needsRadar = radarAvailable && rideActive && engine.settings.lightAssignments.any { radarFlashEnabled(it) }
        if (needsRadar) startRadarMonitoring() else stopRadarMonitoring()
    }

    private fun startRadarMonitoring() {
        if (radarConsumerId != null) return
        Timber.d("$TAG: Starting radar monitoring")
        radarConsumerId =
            karooSystem.addConsumer(
                OnStreamState.StartStreaming(DataType.Type.RADAR),
            ) { event: OnStreamState ->
                if (event.state is StreamState.Streaming) {
                    val values = (event.state as StreamState.Streaming).dataPoint.values
                    val threat = values[DataType.Field.RADAR_THREAT_LEVEL]?.toInt() ?: 0
                    onRadarThreat(threat > 0)
                }
            }
    }

    private fun stopRadarMonitoring() {
        radarConsumerId?.let {
            Timber.d("$TAG: Stopping radar monitoring")
            karooSystem.removeConsumer(it)
        }
        radarConsumerId = null
        radarThreatActive = false
    }

    /** Flashing on approaching cars only applies to lights built into a radar. */
    private fun radarFlashEnabled(assignment: LightAssignment): Boolean =
        assignment.radarWarnFlash && antDeviceCache.any { it.id == assignment.deviceId && it.partOfRadar }

    /**
     * What a radar light shows while a car is closing in: fast flash (any flash if it has no fast
     * one); if it is already flashing fast, its brightest steady mode.
     */
    private fun warningMode(
        deviceId: String,
        currentMode: String,
    ): String {
        val supported = lightControl.supportedModes.value[deviceId].orEmpty()
        val flash =
            listOf("FAST_FLASH", "SLOW_FLASH").firstOrNull { it in supported }
                ?: supported.firstOrNull { it.contains("FLASH") }
        val brightest = listOf("STEADY1", "STEADY2", "STEADY3", "STEADY4", "STEADY5").firstOrNull { it in supported }
        return when {
            flash != null && flash != currentMode -> flash
            brightest != null -> brightest
            else -> flash ?: "FAST_FLASH"
        }
    }

    private fun onRadarThreat(threatDetected: Boolean) {
        if (threatDetected == radarThreatActive) return
        radarThreatActive = threatDetected
        Timber.d("$TAG: Radar threat=${if (threatDetected) "DETECTED" else "CLEAR"}")
        if (indoorProfile) return

        for (assignment in engine.settings.lightAssignments) {
            if (!radarFlashEnabled(assignment)) continue
            val zone = engine.activeZone.value
            val currentMode = if (zone == null) "OFF" else assignment.modeForZone(zone)
            // Car closing in: warn. Car gone: back to the day/night mode.
            val modeName = if (threatDetected) warningMode(assignment.deviceId, currentMode) else currentMode
            lightControllers[assignment.protocol]?.setMode(assignment.deviceId, modeName)
        }
    }

    override fun onDestroy() {
        Timber.d("$TAG: Extension onDestroy")
        instance = null
        stopRadarMonitoring()
        engine.destroy()
        lightControl.unbind()
        karooSystem.disconnect()
        extensionScope.cancel()
        super.onDestroy()
    }
}
