# Karoo LightControl

Control automático de las luces ANT+ emparejadas en Hammerhead Karoo.

Basado en [KarooFireFly](https://github.com/szaffarano/karoofirefly) (derstrassi / szaffarano, licencia MIT),
versión 0.7.2. Se instala como una app aparte (`io.github.eduferro26.karoolightcontrol`).
**Desinstala KarooFireFly antes de instalar esta**: las dos compiten por el control de las luces.

## Cambios respecto a KarooFireFly

- **Ya no se queda colgada:** todas las llamadas al servicio de sensores de Karoo van en un hilo
  aparte con tiempo límite (5 s por orden, 10 s para conectar). Si Karoo no responde, la pantalla lo dice
  en vez de quedarse esperando.
- **Estado de conexión visible:** bajo "Connected Lights" aparece `ANT+: conexión con Karoo OK`, o el error concreto.
- **Botón "Probar" en cada luz** de la lista de vinculación, esté configurada o no: pone la luz en
  modo parpadeo 5 s y luego la devuelve a su estado. Indica si la luz confirmó el cambio.
- **Las luces ANT+ reciben su modo al conectarse:** Karoo suele tardar 10–30 s en encontrar las luces al
  empezar la ruta; antes, el modo enviado se perdía y no se reenviaba hasta el siguiente cambio día/noche.

## Novedades 0.17.0

- Si se cae la conexión con el servicio de sensores de Karoo durante la ruta, la app se reconecta sola y reenvía a cada luz su modo. Antes el cambio de día a noche podía perderse hasta la siguiente actividad.
- La pantalla principal muestra si para la app es de día o de noche y a qué hora cambia (amanecer y puesta de sol, igual que la pantalla de Karoo).
- Las horas de amanecer y puesta de sol se recalculan al cambiar de día aunque no haya GPS.
- Descripción de la app más corta y campos de datos en español.

## Novedades 0.16.0

- La app controla el canal de luz de todas las luces, también las integradas en radares (Varia, Lezyne). El canal de radar sigue siendo de Karoo.
- La posición viene de la propia luz: solo se muestra (Delantera, Trasera o Radar).
- Luces de radar: «Parpadeo con radar». Durante la actividad, al acercarse un vehículo la luz parpadea (o pasa a su modo más llamativo si ya parpadeaba) y vuelve a su modo cuando pasa.
- «Eliminar configuración» pasa a ser «Restablecer configuración» (vuelve a los modos por defecto).
- Recomendado: desactivar «Control automático» de cada luz en los sensores de Karoo.

## Novedades 0.15.0

- La sección de ajustes pasa a llamarse «Controles avanzados», sin texto explicativo.
- Modos de día y de noche con el mismo formato que la ficha de luz de Karoo (letra, sangría, botón de radio a la derecha).
- Tarjeta de estado con el icono de la luz a la derecha y el de batería junto al nivel.

## Novedades 0.14.0

- Ajustes al estilo de la pantalla de Karoo: selector Apagado/Encendido, títulos grandes con icono y deslizador.
- «Apagar en pausa» y «Sensor de luz» abren su propia página; «Mantener de noche» y el nivel de oscuridad quedan dentro.
- La prueba de luz ya no añade texto en la lista: el icono ▶ se pone verde (bien), naranja (sin confirmar) o rojo (falla).
- Posición de la luz con selector Ninguna/Delantera/Trasera y modos con botones de radio como los de Karoo.
- Tamaños de letra, filas y barra de título ajustados a las medidas de Karoo.

## Novedades 0.13.0

- Pantallas con el estilo de Karoo (medido de capturas reales): título centrado, bandas grises de sección,
  filas con iconos, valores ENCENDIDO/APAGADO, selección de modo con círculos, botón de volver de Karoo
  y sin barra de estado.
- Ficha de cada luz a pantalla completa (como la de Sensores de Karoo) en lugar de ventana emergente.
- Todo en español, incluidos los nombres de los modos (Fija máx., Intermitente lento…) y los avisos en ruta.
- Sin texto de día/noche: funciona solo. Las luces de radar aparecen como "Radar".

## Novedades 0.12.0

- **Día/noche siempre automático según el GPS** (amanecer y puesta de sol en tu posición). Ya no es una opción:
  desaparecen el interruptor "Time-based" y los ajustes de desfase. Antes venía desactivado por defecto,
  así que sin activarlo la app no cambiaba el modo durante la ruta.
- El sensor de luz ambiental sigue siendo opcional, como extra (p. ej. túneles).
- Flecha de volver más parecida a la de Karoo (más alta, semicírculo completo).

## Novedades 0.11.0

- **Las luces integradas en un radar (Garmin Varia RTL) las gestiona Karoo.** La app ya no se registra en ellas
  ni las configura sola, porque eso chocaba con Karoo y el radar podía no conectarse. Las configuradas
  automáticamente en versiones anteriores se devuelven a Karoo una sola vez. Si aun así quieres controlar
  una, puedes configurarla a mano (la ficha muestra un aviso).
- **Flecha de volver al estilo Karoo:** semicírculo abajo a la izquierda, a la altura del botón físico inferior izquierdo.
- **Modo por horario sin esperar al GPS:** se guarda la última posición para calcular el amanecer y la puesta de sol
  antes de tener señal.

## Novedades 0.10.0

- Solo luces ANT+ emparejadas en los sensores de Karoo: se ha quitado todo lo de Bluetooth (código, permisos y botón).
  Las luces se añaden y gestionan desde Ajustes → Sensores de Karoo, como siempre.
- Quitado el texto de "luces soportadas".
- Flecha de **volver** arriba a la izquierda (Karoo oculta la barra de navegación); hace lo mismo que el botón físico.

## Novedades 0.9.0

- Se acabó el error al instalar: el archivo de versión que consulta la Karoo (`manifest.json`) se publica con cada versión.
- Prueba de cada luz con el icono ▶: parpadea 3 s, se apaga y el mensaje desaparece solo.
- Si la luz ANT+ informa de si es delantera o trasera, se configura sola con modos por defecto.
- Sigue el comportamiento estándar de Karoo: no envía órdenes fuera de ruta, no controla las luces en perfiles
  de interior y solo escucha el radar si tienes uno activado en los sensores de Karoo.
- Pensada para convivir con el **Auto Control** de Karoo (experimental): Karoo enciende y apaga al empezar
  y acabar la ruta, y la app ajusta el modo (día/noche, radar) unos segundos después.

## Instalación por sideload (app Hammerhead Companion)

1. En el móvil, abre este enlace (siempre apunta a la última versión):
   `https://github.com/eduferro26/karoo-lightcontrol-by-claude/releases/latest/download/karoo-lightcontrol.apk`
2. Elige **Compartir** → **Hammerhead Companion**. La Karoo (encendida y emparejada con el móvil)
   descarga e instala la app.
3. Abre Karoo LightControl y pulsa ▶ en cada luz para comprobar que parpadea.
4. Si Karoo y la app se pisan durante la ruta, desactiva **Auto Control** en Ajustes → Sensores → cada luz.

Cada envío a la rama principal genera una nueva versión firmada con la misma clave
(`app/sideload.keystore`, pública a propósito), así que se instala encima de la anterior sin desinstalar.

---

*Documentación original de KarooFireFly (en inglés):*

## Overview

Controls ANT+ and Bluetooth bike lights from your Karoo. Unlike Karoo's built-in light support which only toggles on/off at ride start/stop, KarooFireFly sets specific light modes based on time of day and ambient light conditions.

**Supported Lights:**

| Light | Protocol | Status |
|-------|----------|--------|
| Magene L508 | ANT+ | ✅ Tested |
| Garmin Varia RTL 515/516 | ANT+ | ✅ Tested |
| Magicshine Hori 1300 | BLE | ✅ Tested |
| Magicshine EVO 1300 | BLE | ✅ Tested |
| Magicshine EVO 1700 | BLE | ✅ Tested |
| iGPSport VS800 | BLE | ✅ Tested |
| Garmin Varia UT800 / HL500 | ANT+ | Should work (untested) |
| Magicshine M1/M2/M3 series | BLE | Should work (auto-detected) |
| Bontrager Ion / Flare RT | ANT+ | Should work (untested) |
| Any ANT+ smart bike light | ANT+ | Should work if paired through Karoo |

**Features:**

- **Multi-protocol support** — ANT+ lights via Karoo pairing, Magicshine and iGPSport BLE lights via direct Bluetooth
- Per-light configuration with protocol-specific modes (tap any light to configure)
- Independent feature switches: Time-based and Ambient Light Sensor (enable one or both)
- Automatic light mode switching based on time of day (sunrise/sunset with configurable offsets)
- Ambient light sensor mode switching (Karoo 3's built-in lux sensor)
- Combined mode: time-based baseline with ambient sensor override (e.g. tunnels)
- Two zones: Day and Night with clear "Day starts at" / "Night starts at" times
- Zone change notifications with sound during rides (configurable)
- Auto on/off with ride start/stop, optional auto-off on pause
- **Radar Warn Flash** — per-light option for rear lights: automatically flashes when radar detects approaching vehicle (for lights like Garmin Varia that don't flash autonomously when set to Off)
- Battery level and temperature readout for Magicshine BLE lights
- Test buttons to preview light modes from settings
- BonusActions mappable to AXS shift buttons or Karoo hardware buttons:
  - **Toggle Lights** — turns all lights on/off
  - **Cycle Mode** — cycles through configured profiles (Off → Day → Night → Off)
- **Ride-screen data fields** (add to any Karoo data page):
  - **Light Status** — shows the active zone (Day / Night / Off)
  - **Mode Switch** — tap to cycle the active zone (Day → Night → Off); an alternative to the Cycle Mode BonusAction
  - **Light Battery** — battery of each configured light (BLE: exact %, ANT+: GOOD/OK/LOW/CRITICAL)

## How It Works

### ANT+ Lights

Pair your ANT+ lights through **Karoo's native sensor settings** (Settings > Sensors). KarooFireFly discovers them automatically.

### Magicshine BLE Lights

KarooFireFly discovers Magicshine lights via Bluetooth when you open the settings. Supported models (M1/M2/M3 series) appear automatically. Tap to configure and the extension connects.

### iGPSport BLE Lights

KarooFireFly discovers the iGPSport VS800 via Bluetooth when you open the settings. Tap to configure and the extension connects. Its modes are Off, three steady levels (High/Mid/Low), and two flashes. Turning it off from the Karoo switches the beam off but keeps the light reachable, so it comes back on automatically for your next ride.

### Light Configuration

Tap any light in the Connected Lights section to open its detail dialog. Assign a role (Front/Rear), configure Day and Night modes, and use the test buttons to preview. All changes auto-save.

## Settings

### Connected Lights

Discovered lights are shown with protocol badges (ANT+/BLE), manufacturer, and connection status. New unconfigured lights are highlighted. Tap any light to configure.

<p align="center">
  <img src="docs/settings_lights.png" width="240" alt="Connected Lights">
  <img src="docs/settings_dialog.png" width="240" alt="Light Detail Dialog">
</p>

### Light Detail Dialog

Each light has its own configuration dialog with:

- Role assignment (Front / Rear)
- Day and Night mode selection with protocol-specific modes
- Test buttons to preview each mode for 3 seconds
- Radar Warn Flash toggle (rear lights only) — flashes when radar detects a vehicle while light is off
- Battery level and temperature (BLE lights)
- Delete option to remove configuration

**ANT+ modes:** Queried dynamically from each light — only supported modes are shown (e.g. Garmin Varia: Off, Solid, Night Flash, Day Flash; Bontrager Ion: Off, High, Medium, Low, etc.)

**Magicshine modes:** Off, Steady/Flash/SOS at 10%, 25%, 50%, 100%

### Light Control

Enable one or both features independently via switches:

| Feature | Description |
|---------|-------------|
| **Time-based (sunrise/sunset)** | Automatic mode switching at configurable times relative to sunrise/sunset |
| **Ambient Light Sensor** | Automatic mode switching based on Karoo 3's built-in lux sensor |

When both are enabled, time-based acts as the baseline and the ambient sensor can only darken the zone (e.g. tunnel detection). When neither is enabled, lights only respond to BonusButton presses.

<p align="center">
  <img src="docs/settings_timebased.png" width="240" alt="Time-based mode">
  <img src="docs/settings_ambient.png" width="240" alt="Ambient light mode">
</p>

### Zone Change Notifications

When enabled, an in-ride alert with sound is shown whenever the light zone changes (e.g. DAY → NIGHT). The notification shows the reason and the resulting light modes per light.

### Manual Override

When using an auto mode, BonusButton presses temporarily override the automatic control. The override clears automatically when the light zone changes or when the ride state changes (pause/stop).

## Architecture

### Layers

1. **Karoo Integration** (`karoo/`) — SensorService AIDL binding, ANT+ light mode commands, per-device capability queries
2. **BLE** (`ble/`) — Magicshine BLE scanning, connection, protocol implementation
3. **Light** (`light/`) — `LightController` interface abstracting ANT+ and BLE
4. **Engine** (`engine/`) — State machine, sunrise/sunset calculation, ambient light sensor
5. **Data** (`data/`) — DataStore settings, per-light profiles, light assignments
6. **Extension** (`KarooLightControllerExtension.kt`) — KarooExtension service, entry point
7. **UI** (`ui/`) — Jetpack Compose settings screen with inline light detail dialogs

### State Machine (priority high to low)

1. **Manual Override** — BonusAction pressed, holds until zone change or ride state change
2. **Auto Mode** — Zone determined by configured control mode:
   - *Time-based:* sunrise/sunset with configurable offsets (±3 hours)
   - *Ambient Light:* lux sensor with smoothing (10s moving average) and hysteresis (10s dwell time)
   - *Combined:* time-based baseline, sensor can darken but not brighten (e.g. tunnel → NIGHT)
3. **Ride State** — Lights off when ride ends (optionally on pause)

## Roadmap

### v0.6 — Notification Settings

- **Battery Low Alert** — in-ride notification when a light's battery drops below a configurable threshold
- **Connection Lost Alert** — notification when a configured light loses connection during a ride

## Development Setup

### 1. JDK 17+

```bash
brew install openjdk@17
```

Or install via [Android Studio](https://developer.android.com/studio) which bundles a JDK.

### 2. Android SDK

Either install [Android Studio](https://developer.android.com/studio) (recommended), or the command line tools only:

```bash
brew install --cask android-commandlinetools
sdkmanager "platforms;android-35" "build-tools;35.0.0"
```

Make sure `ANDROID_HOME` is set (Android Studio sets this automatically):

```bash
export ANDROID_HOME=~/Library/Android/sdk
```

## Build & Deploy

```bash
./gradlew assembleDebug
adb install app/build/outputs/apk/debug/app-debug.apk
```

## Dependencies

- `io.hammerhead:karoo-ext:1.1.8` — Karoo Extension SDK
- `no.nordicsemi.kotlin.ble:client-android:2.0.0-alpha02` — Nordic BLE Client
- `ca.rmen:lib-sunrise-sunset:1.1.1` — Sunrise/sunset calculation
- `androidx.datastore:datastore-preferences` — Settings persistence
- `androidx.compose.material3:material3` — UI
- `com.jakewharton.timber:timber` — Logging

## Important Notes

- Extension ID: `karoo-light-controller` (no `.` allowed in karoo-ext IDs)
- **Disable "Auto Control"** for your ANT+ lights in Karoo's sensor settings (Settings > Sensors > [Light] > Auto Control: Off). Otherwise Karoo's native light control will conflict with KarooFireFly.
- Pair ANT+ lights through **Karoo's native sensor settings**, not through the extension
- Magicshine BLE lights are discovered automatically when settings are open or a BLE light is configured
- BLE connection requires Bluetooth permissions (granted on first launch)

### Undocumented Karoo API Warning

This extension controls ANT+ lights through Karoo's **internal SensorService AIDL interface** (`LightCommandConnectionAIDL`). This is not a public API — it was reverse-engineered from the SensorService APK.

**Why:** Karoo blocks `setRfFrequency()` for third-party apps, making it impossible to open ANT+ channels directly. The only way to control ANT+ lights is through Karoo's own SensorService, which already has an active ANT+ connection to paired lights.

**How it works:** The extension binds to the SensorService and retrieves the `LightCommandConnection` sub-binder via the `getLightCommand()` AIDL transaction, then uses three transactions on it: `registerForLightParameters` (TX 1) to query per-device supported modes, `setLightMode` (TX 3) to control lights, and connection state monitoring via SensorService `registerDeviceConnection`. All Parcelables are loaded via reflection from the SensorService's classloader.

**Transaction codes are detected at runtime.** Karoo OS 1.663.2548 (15 Oct 2026) inserted a new method into `SensorServiceAIDL`, which shifted `getLightCommand` from TX 17 to 18 and `register`/`unregisterDeviceConnection` from TX 6/7 to 7/8 and broke light connections for everyone on the new firmware. The extension now probes `getLightCommand()` at a few candidate codes (shift +1, 0, +2, +3) and only accepts a reply whose binder identifies itself as `LightCommandConnectionAIDL`; the device-connection codes follow the same shift. The last working shift is cached, so the probe normally costs a single transaction. If no candidate matches, the log shows `getLightCommand() not found on SensorService` and ANT+ control stays off instead of calling random methods.

**Risk:** Karoo firmware updates may still change AIDL parameter formats, class internals, or shift transaction codes beyond the probed range. If the extension stops working after a firmware update, the `KarooLightControl.kt` file is the place to investigate.
