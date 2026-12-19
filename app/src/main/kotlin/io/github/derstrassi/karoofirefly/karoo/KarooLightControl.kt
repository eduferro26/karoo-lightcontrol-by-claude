package io.github.derstrassi.karoofirefly.karoo

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Binder
import android.os.Bundle
import android.os.IBinder
import android.os.IInterface
import android.os.Parcel
import android.os.Parcelable
import androidx.core.content.edit
import io.github.derstrassi.karoofirefly.light.LightController
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import timber.log.Timber
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

/** Health of the link to Karoo's SensorService, shown in the settings UI. */
sealed interface AntLinkStatus {
    /** Not bound (no ride and settings closed). */
    data object Idle : AntLinkStatus

    /** bindService() issued, waiting for SensorService / light-command binder. */
    data object Connecting : AntLinkStatus

    /** Light-command session available; commands can be sent. */
    data object Ready : AntLinkStatus

    /** Something failed; [message] is user-facing (Spanish). */
    data class Error(
        val message: String,
    ) : AntLinkStatus
}

class KarooLightControl(
    private val context: Context,
) : LightController {
    companion object {
        private const val TAG = "KarooLightControl"
        private const val SENSOR_DESCRIPTOR = "io.hammerhead.sensorservice.SensorServiceAIDL"
        private const val LIGHT_CMD_DESCRIPTOR = "io.hammerhead.sensorservice.LightCommandConnectionAIDL"
        private const val LISTENER_DESCRIPTOR = "io.hammerhead.aidlrx.IParcelableListener"

        // LightCommandConnectionAIDL transaction codes (unchanged so far across firmware versions).
        private const val TX_REGISTER_LIGHT_PARAMS = 1
        private const val TX_UNREGISTER_LIGHT_PARAMS = 2
        private const val TX_SET_LIGHT_MODE = 3

        // SensorServiceAIDL transaction codes as they were before Karoo OS 1.663.2548 (15 Oct 2026).
        // That release inserted getLowBatteryInfo() in the middle of the interface, which shifted
        // every later method by +1 (getLightCommand 17 -> 18, register/unregisterDeviceConnection
        // 6/7 -> 7/8). These are therefore only base values: the real codes are resolved at runtime
        // in resolveSensorServiceTransactions() by probing for the LightCommand binder.
        private const val BASE_TX_REGISTER_DEVICE_CONNECTION = 6
        private const val BASE_TX_UNREGISTER_DEVICE_CONNECTION = 7
        private const val BASE_TX_GET_LIGHT_CMD = 17

        // Shifts to probe, most likely first: +1 (Karoo OS 1.663+), 0 (older firmware, Karoo 2),
        // then a little headroom for future insertions.
        private val TX_SHIFT_CANDIDATES = listOf(1, 0, 2, 3)

        private const val PREFS_NAME = "karoo_light_control"
        private const val PREF_TX_SHIFT = "sensor_service_tx_shift"

        /** Max time to wait for onServiceConnected after bindService(). */
        private const val BIND_TIMEOUT_MS = 10_000L
        private const val RECONNECT_DELAY_MS = 3_000L

        /** Max time a single SensorService binder transaction may take before we give up on it. */
        private const val TRANSACTION_TIMEOUT_MS = 5_000L
    }

    private val _status = MutableStateFlow<AntLinkStatus>(AntLinkStatus.Idle)

    /** Current state of the SensorService link, for the UI. */
    val status: StateFlow<AntLinkStatus> = _status

    private val _reportedModes = MutableStateFlow<Map<String, String>>(emptyMap())

    /** Last mode each light reported back through LightParameters (Karoo mode name). */
    val reportedModes: StateFlow<Map<String, String>> = _reportedModes

    private val _locations = MutableStateFlow<Map<String, String>>(emptyMap())

    /** Mounting location each light reports about itself (e.g. FRONT / REAR), when it does. */
    val locations: StateFlow<Map<String, String>> = _locations

    // Registrations queued on serviceExecutor but not finished yet. Discovery re-requests every
    // light on each SavedDevices update; without this, failing registrations piled up behind each
    // other (5 s timeout each) and delayed every later command, including the test button.
    private val queuedRegistrations = Collections.newSetFromMap(ConcurrentHashMap<String, Boolean>())

    private val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private val bindTimeout =
        Runnable {
            if (bindRequested && lightCmdBinder == null && _status.value == AntLinkStatus.Connecting) {
                Timber.e("$TAG: SensorService did not answer within ${BIND_TIMEOUT_MS}ms")
                _status.value =
                    AntLinkStatus.Error(
                        "El servicio de sensores de Karoo no responde. Reinicia la Karoo y vuelve a probar.",
                    )
            }
        }

    // Raw binder transactions run here so a transaction that never returns cannot freeze the
    // caller: callers wait at most TRANSACTION_TIMEOUT_MS and then abandon this thread.
    @Volatile private var binderExecutor: ExecutorService = Executors.newSingleThreadExecutor()

    /**
     * Runs [block] (which performs a binder transaction) on [binderExecutor] and waits for it with
     * a timeout. Returns null on timeout or exception. Must be called from [serviceExecutor], never
     * from the main thread.
     */
    private fun <T> callBinder(
        label: String,
        block: () -> T,
    ): Result<T> {
        val future = binderExecutor.submit(java.util.concurrent.Callable { block() })
        return try {
            Result.success(future.get(TRANSACTION_TIMEOUT_MS, TimeUnit.MILLISECONDS))
        } catch (e: TimeoutException) {
            Timber.e("$TAG: $label timed out after ${TRANSACTION_TIMEOUT_MS}ms — SensorService is stuck")
            future.cancel(true)
            // The stuck thread cannot be interrupted out of a binder call; replace it so later
            // commands are not queued behind it forever.
            binderExecutor.shutdownNow()
            binderExecutor = Executors.newSingleThreadExecutor()
            _status.value =
                AntLinkStatus.Error("Karoo no responde al enviar órdenes a las luces ($label).")
            Result.failure(e)
        } catch (e: java.util.concurrent.ExecutionException) {
            Result.failure(e.cause ?: e)
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
            Result.failure(e)
        }
    }

    private var sensorBinder: IBinder? = null

    @Volatile private var lightCmdBinder: IBinder? = null

    // Resolved per firmware by resolveSensorServiceTransactions(); null until the probe succeeds.
    @Volatile private var txRegisterDeviceConnection: Int? = null

    @Volatile private var txUnregisterDeviceConnection: Int? = null

    private val prefs by lazy { context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) }
    private var lightModeParcelableCreator: ((String) -> Parcelable)? = null
    private var deviceCreator: ((String) -> Parcelable)? = null
    private var isBound = false
    private var bindRequested = false

    /** Someone (a ride, the settings screen) needs the session; lost connections are re-made. */
    @Volatile private var wantBound = false

    private val _connectionStates = MutableStateFlow<Map<String, String>>(emptyMap())
    val connectionStates: StateFlow<Map<String, String>> = _connectionStates
    private val _supportedModes = MutableStateFlow<Map<String, Set<String>>>(emptyMap())
    val supportedModes: StateFlow<Map<String, Set<String>>> = _supportedModes

    @Volatile private var lightModeReady = false
    private val registeredListeners = Collections.newSetFromMap(ConcurrentHashMap<String, Boolean>())
    private val pendingRegistrations = Collections.newSetFromMap(ConcurrentHashMap<String, Boolean>())
    private val pendingLightParamRegistrations = Collections.newSetFromMap(ConcurrentHashMap<String, Boolean>())
    var onServiceReady: (() -> Unit)? = null

    // Serializes SensorService binder work off the main thread — ServiceConnection
    // callbacks arrive on the main thread, and these transactions can block.
    private val serviceExecutor =
        java.util.concurrent.Executors
            .newSingleThreadExecutor()

    private val serviceConnection =
        object : ServiceConnection {
            override fun onServiceConnected(
                name: ComponentName?,
                service: IBinder?,
            ) {
                sensorBinder = service
                isBound = true
                mainHandler.removeCallbacks(bindTimeout)
                Timber.d("$TAG: Connected to SensorService")
                if (service != null) {
                    serviceExecutor.execute {
                        resolveSensorServiceTransactions(service)
                        if (lightCmdBinder == null) {
                            if (_status.value !is AntLinkStatus.Error) {
                                _status.value =
                                    AntLinkStatus.Error(
                                        "Esta versión del firmware de Karoo no expone el control de luces ANT+.",
                                    )
                            }
                            return@execute
                        }
                        prepareLightControl()
                    }
                } else {
                    _status.value = AntLinkStatus.Error("Karoo devolvió una conexión vacía al servicio de sensores.")
                }
            }

            override fun onServiceDisconnected(name: ComponentName?) {
                sensorBinder = null
                lightCmdBinder = null
                txRegisterDeviceConnection = null
                txUnregisterDeviceConnection = null
                isBound = false
                bindRequested = false
                registeredListeners.clear()
                _status.value = AntLinkStatus.Error("Se perdió la conexión con el servicio de sensores de Karoo.")
                Timber.d("$TAG: Disconnected from SensorService")
                mainHandler.postDelayed({ ensureConnected() }, RECONNECT_DELAY_MS)
            }

            override fun onBindingDied(name: ComponentName?) {
                Timber.e("$TAG: SensorService binding died")
                _status.value = AntLinkStatus.Error("La conexión con el servicio de sensores de Karoo se cayó.")
                mainHandler.postDelayed({ ensureConnected() }, RECONNECT_DELAY_MS)
            }

            override fun onNullBinding(name: ComponentName?) {
                Timber.e("$TAG: SensorService refused binding (null binding)")
                mainHandler.removeCallbacks(bindTimeout)
                _status.value = AntLinkStatus.Error("Karoo rechaza la conexión con el servicio de sensores.")
            }
        }

    /**
     * Resolves the SensorServiceAIDL transaction codes for the running firmware and fetches
     * the LightCommandConnection binder.
     *
     * The codes are not stable across Karoo OS releases: 1.663.2548 added a method in the
     * middle of the interface and shifted everything after it by +1, which made the previously
     * hard-coded codes call the wrong methods. So instead of trusting a constant, call
     * getLightCommand() at a few candidate codes and accept the first reply whose binder
     * identifies itself as LightCommandConnectionAIDL. The register/unregisterDeviceConnection
     * codes sit at a fixed distance from getLightCommand() and follow the same shift.
     *
     * The last working shift is cached so the usual case costs a single transaction.
     */
    private fun resolveSensorServiceTransactions(service: IBinder) {
        lightCmdBinder = null
        txRegisterDeviceConnection = null
        txUnregisterDeviceConnection = null

        val cachedShift = prefs.getInt(PREF_TX_SHIFT, -1).takeIf { it >= 0 }
        val candidates = (listOfNotNull(cachedShift) + TX_SHIFT_CANDIDATES).distinct()
        for (shift in candidates) {
            val code = BASE_TX_GET_LIGHT_CMD + shift
            val binder = probeLightCommandBinder(service, code) ?: continue
            lightCmdBinder = binder
            txRegisterDeviceConnection = BASE_TX_REGISTER_DEVICE_CONNECTION + shift
            txUnregisterDeviceConnection = BASE_TX_UNREGISTER_DEVICE_CONNECTION + shift
            if (cachedShift != shift) prefs.edit { putInt(PREF_TX_SHIFT, shift) }
            Timber.i(
                "%snull",
                "$TAG: SensorService transaction shift=$shift " +
                    "(getLightCommand=$code, registerDeviceConnection=$txRegisterDeviceConnection), ",
            )
            return
        }
        Timber.e(
            "$TAG: getLightCommand() not found on SensorService (probed shifts $candidates). " +
                "Unsupported Karoo firmware — ANT+ light control unavailable",
        )
    }

    /**
     * Calls transaction [code] on the SensorService as if it were getLightCommand() and returns
     * the reply binder only if it really is a LightCommandConnectionAIDL. Anything else — an
     * unhandled code, an exception from a method that expected arguments, or a binder for a
     * different interface — yields null.
     */
    private fun probeLightCommandBinder(
        service: IBinder,
        code: Int,
    ): IBinder? = callBinder("probe TX $code") { probeLightCommandBinderBlocking(service, code) }.getOrNull()

    private fun probeLightCommandBinderBlocking(
        service: IBinder,
        code: Int,
    ): IBinder? {
        val data = Parcel.obtain()
        val reply = Parcel.obtain()
        try {
            data.writeInterfaceToken(SENSOR_DESCRIPTOR)
            if (!service.transact(code, data, reply, 0)) {
                Timber.d("$TAG: TX $code not handled by SensorService")
                return null
            }
            reply.readException()
            val binder = reply.readStrongBinder() ?: return null
            val descriptor = binder.interfaceDescriptor
            if (descriptor != LIGHT_CMD_DESCRIPTOR) {
                Timber.d("$TAG: TX $code returned a $descriptor binder, not LightCommandConnection")
                return null
            }
            return binder
        } catch (e: Exception) {
            Timber.d("$TAG: TX $code is not getLightCommand(): ${e.javaClass.simpleName}: ${e.message}")
            return null
        } finally {
            data.recycle()
            reply.recycle()
        }
    }

    /**
     * Prepares the parcel writers used to talk to the SensorService and flushes any pending
     * registrations.
     *
     * The `LightMode` writer is always our own [io.hammerhead.datamodels.timeseriesData.models.LightMode]
     * stub: a Bundle serializes an object's class *name* plus payload, the service re-resolves it
     * with its own class loader, and the enum's parcel form is just its name — so the stub is
     * byte-identical to the real class and works on every firmware.
     *
     * For `Device` the real class is preferred, loaded from the sensor-service APK by reflection,
     * because it adapts to whatever layout the running firmware ships. When that APK can no longer
     * be read (SELinux denies third-party apps read access from Karoo OS 12 Nov 2026 on), it falls
     * back to the hand-written [HammerheadDeviceParcel], whose layout is frozen to sensorservice
     * 4.217.1.
     */
    private fun prepareLightControl() {
        lightModeParcelableCreator = { modeName ->
            io.hammerhead.datamodels.timeseriesData.models
                .LightMode(modeName)
        }

        deviceCreator =
            loadReflectedDeviceCreator() ?: run {
                Timber.w(
                    "$TAG: Sensor-service Device class unavailable; using hand-written parcel " +
                        "fallback (layout frozen to sensorservice 4.217.1)",
                )
                val fallback: (String) -> Parcelable = { uid -> HammerheadDeviceParcel(uid) }
                fallback
            }

        lightModeReady = true
        _status.value = AntLinkStatus.Ready
        Timber.d("$TAG: Light control ready")

        val pendingConn = pendingRegistrations.toList()
        pendingRegistrations.clear()
        pendingConn.forEach { registerConnectionStateBlocking(it) }
        val pendingParams = pendingLightParamRegistrations.toList()
        pendingLightParamRegistrations.clear()
        pendingParams.forEach { registerForLightParametersBlocking(it) }
        onServiceReady?.invoke()
    }

    /**
     * Builds a Device creator backed by Hammerhead's real class, loaded from the sensor-service
     * APK by reflection. Returns null when the APK cannot be read (newer firmware denies it) or
     * the expected constructor is missing, so the caller can fall back to a hand-written parcel.
     */
    private fun loadReflectedDeviceCreator(): ((String) -> Parcelable)? {
        return try {
            val sensorCtx =
                context.createPackageContext(
                    "io.hammerhead.sensorservice",
                    Context.CONTEXT_INCLUDE_CODE or Context.CONTEXT_IGNORE_SECURITY,
                )
            val deviceClass =
                sensorCtx.classLoader.loadClass(
                    "io.hammerhead.datamodels.timeseriesData.models.Device",
                )
            val defaultMarkerClass =
                sensorCtx.classLoader.loadClass(
                    "kotlin.jvm.internal.DefaultConstructorMarker",
                )
            val deviceConstructor =
                deviceClass.constructors.find { c ->
                    c.parameterTypes.lastOrNull() == defaultMarkerClass &&
                        c.parameterTypes[c.parameterTypes.size - 2] == Int::class.javaPrimitiveType
                } ?: run {
                    Timber.w("$TAG: Could not find Device constructor with DefaultConstructorMarker")
                    return null
                }
            Timber.d("$TAG: Device constructor: ${deviceConstructor.parameterTypes.map { it.simpleName }}")
            val deviceInfoConstructor =
                sensorCtx.classLoader
                    .loadClass(
                        "io.hammerhead.datamodels.timeseriesData.models.DeviceInfo",
                    ).getDeclaredConstructor()

            Timber.d("$TAG: Using sensor-service Device class (reflection)")
            val creator: (String) -> Parcelable = { uid ->
                val deviceInfo = deviceInfoConstructor.newInstance()
                val params = arrayOfNulls<Any>(deviceConstructor.parameterTypes.size)
                params[0] = uid
                params[1] = deviceInfo
                params[4] = false
                params[5] = true
                params[params.size - 2] = 0x1FFFC
                params[params.size - 1] = null
                deviceConstructor.newInstance(*params) as Parcelable
            }
            creator
        } catch (e: Exception) {
            Timber.d("$TAG: Sensor-service classes not loadable: ${e.javaClass.simpleName}: ${e.message}")
            null
        }
    }

    /** Binds to Karoo's SensorService to claim the light-command session. Idempotent. */
    fun bind() {
        wantBound = true
        if (bindRequested) return
        val intent =
            Intent().apply {
                component =
                    ComponentName(
                        "io.hammerhead.sensorservice",
                        "io.hammerhead.sensorservice.service.SensorService",
                    )
            }
        try {
            _status.value = AntLinkStatus.Connecting
            val accepted = context.bindService(intent, serviceConnection, Context.BIND_AUTO_CREATE)
            if (!accepted) {
                // Android refused outright (service missing or not allowed). Without this check the
                // app would wait forever for onServiceConnected — the "hang" users reported.
                Timber.e("$TAG: bindService() returned false")
                try {
                    context.unbindService(serviceConnection)
                } catch (_: Exception) {
                }
                _status.value =
                    AntLinkStatus.Error("Karoo no permite conectar con su servicio de sensores (bindService rechazado).")
                return
            }
            bindRequested = true
            mainHandler.removeCallbacks(bindTimeout)
            mainHandler.postDelayed(bindTimeout, BIND_TIMEOUT_MS)
            Timber.d("$TAG: Binding to SensorService")
        } catch (e: Exception) {
            Timber.e(e, "$TAG: Failed to bind")
            _status.value = AntLinkStatus.Error("No se pudo conectar con Karoo: ${e.javaClass.simpleName}")
        }
    }

    /**
     * If the session is wanted but was lost or is broken (Karoo's sensor service restarted, a
     * command got stuck), drops it and binds again. Once ready, [onServiceReady] lets the caller
     * re-register its lights and re-send their modes. Cheap no-op while everything is fine.
     */
    fun ensureConnected() {
        if (!wantBound) return
        val status = _status.value
        if (bindRequested && status !is AntLinkStatus.Error) return
        Timber.w("$TAG: light session lost ($status), reconnecting")
        unbind()
        bind()
    }

    /**
     * Releases the light-command session so Karoo's own light control regains it.
     * Unbinding drops our SensorService connection, which releases the light-command
     * binder and our listener registrations on the service side.
     */
    fun unbind() {
        wantBound = false
        if (!bindRequested) return
        // Unbinding drops our SensorService connection, which releases the light-command
        // binder and our listener registrations service-side — no synchronous unregister
        // transactions needed (those would block the caller, often the main thread).
        try {
            context.unbindService(serviceConnection)
        } catch (_: Exception) {
        }
        mainHandler.removeCallbacks(bindTimeout)
        bindRequested = false
        isBound = false
        sensorBinder = null
        lightCmdBinder = null
        lightModeReady = false
        registeredListeners.clear()
        pendingRegistrations.clear()
        pendingLightParamRegistrations.clear()
        _status.value = AntLinkStatus.Idle
        Timber.d("$TAG: Released SensorService light control")
    }

    /**
     * Sends [modeName] to [deviceId] off the caller's thread (in order with every other
     * SensorService call) and reports the outcome on [onResult], also off the main thread.
     */
    fun setLightModeAsync(
        deviceId: String,
        modeName: String,
        onResult: ((Boolean) -> Unit)? = null,
    ) {
        serviceExecutor.execute {
            val ok = setLightMode(deviceId, modeName)
            onResult?.invoke(ok)
        }
    }

    /** Must run on [serviceExecutor] (or another non-main thread). */
    private fun setLightMode(
        deviceId: String,
        modeName: String,
    ): Boolean {
        val binder =
            lightCmdBinder ?: run {
                Timber.w("$TAG: LightCommand binder not available")
                return false
            }
        val creator =
            lightModeParcelableCreator ?: run {
                Timber.w("$TAG: LightMode class not loaded")
                return false
            }

        val lightMode =
            try {
                creator(modeName)
            } catch (e: Exception) {
                Timber.e(e, "$TAG: Invalid mode: $modeName")
                return false
            }

        val result =
            callBinder("setLightMode") {
                transactSetLightMode(binder, deviceId, lightMode)
            }
        return result.fold(
            onSuccess = {
                Timber.d("$TAG: setLightMode($deviceId, $modeName) OK")
                if (_status.value is AntLinkStatus.Error && lightCmdBinder != null) _status.value = AntLinkStatus.Ready
                true
            },
            onFailure = { e ->
                Timber.e(e, "$TAG: setLightMode($deviceId, $modeName) failed")
                false
            },
        )
    }

    private fun transactSetLightMode(
        binder: IBinder,
        deviceId: String,
        lightMode: Parcelable,
    ) {
        val data = Parcel.obtain()
        val reply = Parcel.obtain()
        try {
            data.writeInterfaceToken(LIGHT_CMD_DESCRIPTOR)
            data.writeString(deviceId)
            val device = deviceCreator?.invoke(deviceId)
            if (device != null) {
                data.writeInt(1)
                device.writeToParcel(data, 0)
            } else {
                data.writeInt(0)
            }
            val bundle = Bundle()
            bundle.classLoader = lightMode.javaClass.classLoader
            bundle.putParcelable("value", lightMode)
            data.writeInt(1)
            bundle.writeToParcel(data, 0)

            binder.transact(TX_SET_LIGHT_MODE, data, reply, 0)
            reply.readException()
        } finally {
            data.recycle()
            reply.recycle()
        }
    }

    /** Fire-and-forget; never blocks the caller (which is often the main thread). */
    override fun setMode(
        deviceId: String,
        modeName: String,
    ) {
        setLightModeAsync(deviceId, modeName)
    }

    /** Registers for per-light parameters (supported modes, current mode). Never blocks the caller. */
    fun registerForLightParameters(deviceId: String) {
        val key = "params-$deviceId"
        if ("light-params-$deviceId" in registeredListeners || !queuedRegistrations.add(key)) return
        serviceExecutor.execute {
            try {
                registerForLightParametersBlocking(deviceId)
            } finally {
                queuedRegistrations.remove(key)
            }
        }
    }

    private fun registerForLightParametersBlocking(deviceId: String) {
        val binder = lightCmdBinder
        val creator = deviceCreator
        if (binder == null || creator == null) {
            pendingLightParamRegistrations.add(deviceId)
            return
        }
        val device = creator(deviceId)
        val listenerId = "light-params-$deviceId"
        if (listenerId in registeredListeners) return

        val iface = IInterface { null }
        val listenerBinder =
            object : Binder() {
                init {
                    attachInterface(iface, LISTENER_DESCRIPTOR)
                }

                override fun onTransact(
                    code: Int,
                    data: Parcel,
                    reply: Parcel?,
                    flags: Int,
                ): Boolean {
                    if (code in 1..16777215) data.enforceInterface(LISTENER_DESCRIPTOR)
                    when (code) {
                        1 -> {
                            data.readString()
                            data.readString()
                            val bytes = data.createByteArray()
                            data.readInt()
                            if (bytes != null && lightModeReady) {
                                parseLightParameters(deviceId, bytes)
                            }
                            reply?.writeNoException()
                        }

                        2 -> {
                            reply?.writeNoException()
                        }

                        3 -> {
                            reply?.writeNoException()
                        }

                        else -> {
                            return super.onTransact(code, data, reply, flags)
                        }
                    }
                    return true
                }
            }

        val callData = Parcel.obtain()
        val callReply = Parcel.obtain()
        try {
            callData.writeInterfaceToken(LIGHT_CMD_DESCRIPTOR)
            callData.writeString(deviceId)
            callData.writeInt(1)
            device.writeToParcel(callData, 0)
            callData.writeStrongBinder(listenerBinder)
            callBinder("registerLightParameters") {
                binder.transact(TX_REGISTER_LIGHT_PARAMS, callData, callReply, 0)
                callReply.readException()
            }.getOrThrow()
            registeredListeners.add(listenerId)
            Timber.d("$TAG: Registered light parameters listener for $deviceId")
        } catch (e: Exception) {
            Timber.e(e, "$TAG: Failed to register light parameters for $deviceId")
        } finally {
            callData.recycle()
            callReply.recycle()
        }
    }

    private fun parseLightParameters(
        deviceId: String,
        bytes: ByteArray,
    ) {
        try {
            val parcel = Parcel.obtain()
            try {
                parcel.unmarshall(bytes, 0, bytes.size)
                parcel.setDataPosition(0)

                // LightParameters parcel layout:
                // 1. mode: LightMode written as name string
                // 2. location: written as name string
                // 3. supportedModes: size int + each mode as name string
                val modeName = parcel.readString()
                val locationName = parcel.readString()
                val modesCount = parcel.readInt()
                val modes = mutableSetOf<String>()
                repeat(modesCount) {
                    val name = parcel.readString()
                    if (name != null && name != "UNKNOWN") {
                        modes.add(name)
                    }
                }

                if (modeName != null && modeName != "UNKNOWN") {
                    _reportedModes.update { it + (deviceId to modeName) }
                }
                if (!locationName.isNullOrBlank() && locationName != "UNKNOWN" &&
                    _locations.value[deviceId] != locationName
                ) {
                    Timber.d("$TAG: $deviceId reports location $locationName")
                    _locations.update { it + (deviceId to locationName) }
                }

                if (modes.isNotEmpty()) {
                    modes.add("OFF")
                    val existing = _supportedModes.value[deviceId]
                    if (existing != modes) {
                        Timber.d(
                            "$TAG: LightParameters for $deviceId: mode=$modeName, location=$locationName, supportedModes=$modes",
                        )
                        _supportedModes.update { it + (deviceId to modes) }
                    }
                }
            } finally {
                parcel.recycle()
            }
        } catch (e: Exception) {
            Timber.e(e, "$TAG: Failed to parse LightParameters for $deviceId")
        }
    }

    /** Registers for a light's connection state. Never blocks the caller. */
    fun registerConnectionState(deviceId: String) {
        val key = "conn-$deviceId"
        if ("light-conn-$deviceId" in registeredListeners || !queuedRegistrations.add(key)) return
        serviceExecutor.execute {
            try {
                registerConnectionStateBlocking(deviceId)
            } finally {
                queuedRegistrations.remove(key)
            }
        }
    }

    private fun registerConnectionStateBlocking(deviceId: String) {
        val binder = sensorBinder
        val creator = deviceCreator
        val txRegister = txRegisterDeviceConnection
        if (binder == null || creator == null || txRegister == null) {
            pendingRegistrations.add(deviceId)
            return
        }
        val device = creator(deviceId)
        val listenerId = "light-conn-$deviceId"
        if (listenerId in registeredListeners) return

        val iface = IInterface { null }
        val listenerBinder =
            object : Binder() {
                init {
                    attachInterface(iface, LISTENER_DESCRIPTOR)
                }

                override fun onTransact(
                    code: Int,
                    data: Parcel,
                    reply: Parcel?,
                    flags: Int,
                ): Boolean {
                    if (code in 1..16777215) data.enforceInterface(LISTENER_DESCRIPTOR)
                    when (code) {
                        1 -> {
                            data.readString() // transactionId
                            data.readString() // className
                            val bytes = data.createByteArray()
                            data.readInt() // done
                            if (bytes != null && bytes.size >= 4) {
                                val parcel = Parcel.obtain()
                                try {
                                    parcel.unmarshall(bytes, 0, bytes.size)
                                    parcel.setDataPosition(0)
                                    val stateOrdinal = parcel.readInt()
                                    val stateName =
                                        when (stateOrdinal) {
                                            0 -> "CONNECTED"
                                            1 -> "SEARCHING"
                                            2 -> "DISABLED"
                                            3 -> "DISCONNECTED"
                                            4 -> "NOT_AVAILABLE"
                                            else -> "UNKNOWN"
                                        }
                                    Timber.d("$TAG: Connection state $deviceId: $stateName")
                                    _connectionStates.update { it + (deviceId to stateName) }
                                } finally {
                                    parcel.recycle()
                                }
                            }
                            reply?.writeNoException()
                        }

                        2 -> {
                            reply?.writeNoException()
                        }

                        3 -> {
                            reply?.writeNoException()
                        }

                        else -> {
                            return super.onTransact(code, data, reply, flags)
                        }
                    }
                    return true
                }
            }

        val callData = Parcel.obtain()
        val callReply = Parcel.obtain()
        try {
            callData.writeInterfaceToken(SENSOR_DESCRIPTOR)
            callData.writeString(listenerId)
            callData.writeInt(1)
            device.writeToParcel(callData, 0)
            callData.writeStrongBinder(listenerBinder)
            callBinder("registerDeviceConnection") {
                binder.transact(txRegister, callData, callReply, 0)
                callReply.readException()
            }.getOrThrow()
            registeredListeners.add(listenerId)
            Timber.d("$TAG: Registered connection state listener for $deviceId")
        } catch (e: Exception) {
            Timber.e(e, "$TAG: Failed to register connection state for $deviceId")
        } finally {
            callData.recycle()
            callReply.recycle()
        }
    }

    fun unregisterConnectionState(deviceId: String) {
        serviceExecutor.execute { unregisterConnectionStateBlocking(deviceId) }
    }

    private fun unregisterConnectionStateBlocking(deviceId: String) {
        val binder = sensorBinder ?: return
        val txUnregister = txUnregisterDeviceConnection ?: return
        val listenerId = if (deviceId.startsWith("light-conn-")) deviceId else "light-conn-$deviceId"
        if (listenerId !in registeredListeners) return

        val data = Parcel.obtain()
        val reply = Parcel.obtain()
        try {
            data.writeInterfaceToken(SENSOR_DESCRIPTOR)
            data.writeString(listenerId)
            callBinder("unregisterDeviceConnection") {
                binder.transact(txUnregister, data, reply, 0)
                reply.readException()
            }.getOrThrow()
            registeredListeners.remove(listenerId)
        } catch (e: Exception) {
            Timber.e(e, "$TAG: Failed to unregister connection state for $listenerId")
        } finally {
            data.recycle()
            reply.recycle()
        }
    }

    fun isConnected(): Boolean = lightCmdBinder != null
}
