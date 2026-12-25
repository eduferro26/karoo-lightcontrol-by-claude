package io.github.derstrassi.karoofirefly.engine

import io.github.derstrassi.karoofirefly.data.DayTimeZone
import io.github.derstrassi.karoofirefly.data.LightControllerSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import timber.log.Timber

/**
 * Decides what the lights show from the ride phase (idle, riding, paused) and the time of day
 * (plus the light sensor, if on). Every event updates the phase and calls [reconcile], which
 * computes the desired zone from scratch, so repeated or out-of-order events cannot confuse it.
 *
 *  1. paused with "Apagar en pausa" (and not kept on at night) → off;
 *  2. idle → off with "Apagar al terminar", otherwise leave the lights as they are;
 *  3. riding → the day or night zone, if "Encender al iniciar" is on.
 */
class LightControlEngine(
    private val timeController: TimeBasedController,
    private val ambientLightSensor: AmbientLightSensor? = null,
) {
    companion object {
        const val ZONE_CHECK_INTERVAL_MS = 30_000L
    }

    enum class EngineState {
        IDLE,
        AUTO_CONTROL,
        PAUSED,
    }

    private enum class RidePhase { IDLE, RIDING, PAUSED }

    /** Either switch the lights to a zone (null = off) or leave them as they are. */
    private sealed interface Output {
        data class Apply(
            val zone: DayTimeZone?,
        ) : Output

        data object Leave : Output
    }

    var onApplyZone: ((DayTimeZone?) -> Unit)? = null

    var onApplyZoneToDevice: ((DayTimeZone?, String) -> Unit)? = null

    var onZoneChange: ((DayTimeZone, DayTimeZone, String) -> Unit)? = null

    private val zoneLock = Any()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var zoneCheckJob: Job? = null
    private var sensorObserveJob: Job? = null

    @Volatile private var phase = RidePhase.IDLE

    private val _state = MutableStateFlow(EngineState.IDLE)
    val state: StateFlow<EngineState> = _state

    private val _currentZone = MutableStateFlow(DayTimeZone.DAY)
    val currentZone: StateFlow<DayTimeZone> = _currentZone

    private val _activeZone = MutableStateFlow<DayTimeZone?>(null)
    val activeZone: StateFlow<DayTimeZone?> = _activeZone

    @Volatile
    var hasEverAppliedZone = false
        private set

    @Volatile
    var settings: LightControllerSettings = LightControllerSettings()

    fun onRideStart() {
        Timber.d("LightControlEngine: ride started")
        phase = RidePhase.RIDING
        reconcile()
        if (settings.autoOnWithRide) startZoneChecking()
    }

    fun onRidePause() {
        Timber.d("LightControlEngine: ride paused")
        phase = RidePhase.PAUSED
        reconcile()
    }

    fun onRideStop() {
        Timber.d("LightControlEngine: ride stopped")
        stopZoneChecking()
        phase = RidePhase.IDLE
        reconcile()
    }

    /** Re-sends the current zone to every light (e.g. once Karoo's sensor service is ready). */
    fun reapplyActiveZone() {
        synchronized(zoneLock) {
            if (hasEverAppliedZone) onApplyZone?.invoke(_activeZone.value)
        }
    }

    /** Re-sends the current zone to one light that just (re)connected, leaving the others alone. */
    fun reapplyActiveZone(deviceId: String) {
        synchronized(zoneLock) {
            if (hasEverAppliedZone) onApplyZoneToDevice?.invoke(_activeZone.value, deviceId)
        }
    }

    private fun reconcile() {
        synchronized(zoneLock) {
            val natural = determineCurrentZone()
            _state.value =
                when (phase) {
                    RidePhase.IDLE -> EngineState.IDLE
                    RidePhase.RIDING -> EngineState.AUTO_CONTROL
                    RidePhase.PAUSED -> EngineState.PAUSED
                }

            val previousZone = _currentZone.value
            _currentZone.value = natural

            val output = desiredOutput(natural)
            if (output is Output.Apply) applyZone(output.zone)

            if (output is Output.Apply && natural != previousZone && phase == RidePhase.RIDING) {
                Timber.d("Zone: $previousZone → $natural")
                onZoneChange?.invoke(previousZone, natural, zoneChangeReason(natural))
            }
        }
    }

    private fun desiredOutput(natural: DayTimeZone): Output {
        if (phase == RidePhase.PAUSED && settings.autoOffOnPause && !keepLightsOnAtNight()) return Output.Apply(null)
        if (phase == RidePhase.IDLE) return if (settings.autoOffWithRide) Output.Apply(null) else Output.Leave
        if (!settings.autoOnWithRide) return Output.Leave
        return Output.Apply(natural)
    }

    private fun zoneChangeReason(zone: DayTimeZone): String =
        if (settings.useAmbientLight && zone != timeController.getCurrentZone()) "sensor de luz" else "hora"

    private fun keepLightsOnAtNight(): Boolean =
        settings.keepLightsOnAtNightWhilePaused && determineCurrentZone() == DayTimeZone.NIGHT

    private fun applyZone(zone: DayTimeZone?) {
        synchronized(zoneLock) {
            if (hasEverAppliedZone && zone == _activeZone.value) return // no change; avoid redundant dispatch
            hasEverAppliedZone = true
            _activeZone.value = zone
            onApplyZone?.invoke(zone)
        }
    }

    /** Night if the clock says so, or (with the light sensor on) if it is dark enough. */
    private fun determineCurrentZone(): DayTimeZone {
        val timeZone = timeController.getCurrentZone()
        if (!settings.useAmbientLight) return timeZone
        val sensorZone = ambientLightSensor?.currentLightZone?.value ?: timeZone
        return if (sensorZone.ordinal > timeZone.ordinal) sensorZone else timeZone
    }

    fun updateAmbientSensor() {
        ambientLightSensor?.let {
            if (settings.useAmbientLight) {
                it.nightThreshold = settings.ambientNightThreshold
                it.start()
                startSensorObserving()
            } else {
                it.stop()
                stopSensorObserving()
            }
        }
    }

    private fun startSensorObserving() {
        if (sensorObserveJob != null) return
        sensorObserveJob =
            scope.launch {
                ambientLightSensor?.currentLightZone?.collectLatest {
                    if (phase == RidePhase.RIDING) reconcile()
                }
            }
    }

    private fun stopSensorObserving() {
        sensorObserveJob?.cancel()
        sensorObserveJob = null
    }

    private fun startZoneChecking() {
        zoneCheckJob?.cancel()
        zoneCheckJob =
            scope.launch {
                while (true) {
                    delay(ZONE_CHECK_INTERVAL_MS)
                    if (phase == RidePhase.RIDING) reconcile()
                }
            }
    }

    private fun stopZoneChecking() {
        zoneCheckJob?.cancel()
        zoneCheckJob = null
    }

    fun destroy() {
        zoneCheckJob?.cancel()
        sensorObserveJob?.cancel()
        ambientLightSensor?.stop()
        scope.cancel()
    }
}
