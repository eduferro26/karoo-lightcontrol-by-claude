# LightControl para Karoo

**Basado en [KarooFireFly](https://github.com/derstrassi/karoofirefly) de derstrassi**, licencia MIT
(importado desde el fork de [szaffarano](https://github.com/szaffarano/karoofirefly), versión 0.7.2).
Gracias por el trabajo original.

## Qué hace

Extensión para Hammerhead Karoo que controla las luces ANT+ añadidas en los sensores de Karoo:

- Enciende las luces al iniciar la actividad, las apaga al terminar y, si quieres, al pausar.
- Cada luz usa su modo de día o de noche, que cambian solos con el amanecer y la puesta de sol.
- La luz integrada en un radar parpadea cuando se acerca un vehículo.
- Todo se configura desde el propio Karoo, con el aspecto de sus pantallas.

## Instalación (sideload con Hammerhead Companion)

1. En el móvil, abre este enlace (siempre apunta a la última versión):
   `https://github.com/eduferro26/karoo-lightcontrol-by-claude/releases/latest/download/karoo-lightcontrol.apk`
2. Elige **Compartir** → **Hammerhead Companion**. El Karoo, encendido y emparejado con el móvil,
   descarga e instala la app.
3. Abre LightControl y pulsa ▶ en cada luz para comprobar que responde.

Recomendado: en Karoo, en Sensores, entra en cada luz y desactiva **Control automático**, para que Karoo y la
app no se pisen.

## Historial de cambios

- **0.20.1** — Limpieza: fuera librerías sin uso (ANT, widgets, herramientas de vista previa) y capturas antiguas.
- **0.20.0** — Ajustes al libro de estilo: la prueba sin confirmar sale en naranja, los resultados ya no mueven la pantalla y se quita la línea de día/noche.
- **0.19.1** — La app pasa a llamarse solo «LightControl».
- **0.19.0** — Limpieza interna: fuera el código que ya no se usaba (control manual, ajustes antiguos, restos de Bluetooth). Sin cambios visibles.
- **0.18.0** — Quitados los campos de datos y las acciones rápidas heredados de la original: no funcionaban.
- **0.17.0** — Reconexión automática con las luces durante la ruta. Línea de día/noche con la hora del cambio.
- **0.16.0** — También controla la luz de los radares, con parpadeo al detectar un vehículo. La posición la da la luz.
- **0.15.0** — «Controles avanzados» y modos con el formato de la ficha de luz de Karoo.
- **0.14.0** — Páginas propias para «Apagar en pausa» y «Sensor de luz». El icono ▶ cambia de color según la prueba.
- **0.13.0** — Pantallas con el estilo de Karoo y todo en español.
- **0.12.0** — Día y noche siempre automáticos según el GPS.
- **0.11.0** — Botón de volver al estilo de Karoo.
- **0.10.0** — Solo luces ANT+ de los sensores de Karoo; fuera Bluetooth.
- **0.9.0** — Instalación sin errores, botón de prueba por luz y configuración automática según la posición.
- **0.8.0** — Ya no se queda colgada al hablar con Karoo.

## Notas técnicas

- Cada cambio en la rama principal se compila en GitHub Actions y se publica en *Releases*
  (`karoo-lightcontrol.apk` y `manifest.json`, que el Karoo usa para ver si hay actualización).
- La APK se firma con `app/sideload.keystore`, pública a propósito, para que cada versión se instale encima de la anterior.
- El control de las luces usa el servicio de sensores de Karoo (interfaz no documentada); puede dejar de funcionar
  con una actualización del firmware.
