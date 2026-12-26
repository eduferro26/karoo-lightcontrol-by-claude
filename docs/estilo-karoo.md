# Libro de estilo de Karoo

Cómo se ven las pantallas propias del Karoo 3, para que las apps se integren como si fueran del sistema. Sirve para cualquier extensión, con Compose o con vistas clásicas de Android.

## De dónde sale

- **Medidas:** tomadas en el hilo de LightControl (18 de diciembre de 2026), a partir de capturas `adb` de las pantallas nativas del Karoo: Pantalla, Alertas de audio, ficha de un sensor de luz y ficha del radar.
- **Valores definitivos:** los del código de LightControl 0.20, en `ui/theme/Theme.kt` y `ui/theme/KarooComponents.kt` del repositorio `eduferro26/karoo-lightcontrol-by-claude`. Se afinaron en las versiones 0.13 a 0.15 comparando con más capturas.
- **Comprobado en el aparato:** sí, en LightControl.
- **Tarjeta con muestra, botones de cancelar y confirmar, y letra:** medidos en el hilo de Screens (26 de diciembre de 2026), en dos capturas de «Seleccionar datos». Aún sin comprobar en una app propia.
- **Recuadro numérico:** medido el 25 de diciembre de 2026 en «Zonas de frecuencia cardíaca». Aún sin comprobar en una app propia.

Si se mide algo nuevo, se añade aquí con su fuente.

## Pantalla

| Dato | Valor |
|---|---|
| Resolución | 480 × 800 px |
| Densidad | 1,875 px por dp (1 dp ≈ 1,9 px) |
| Ancho útil | 256 dp |
| Barra de estado | Oculta. El Karoo no muestra la barra de Android en sus pantallas |
| Barra de navegación | No existe. Se vuelve atrás con el botón propio (ver más abajo) o con el físico |

En los tests de Robolectric se reproduce exacta con el calificador `w256dp-h426dp-300dpi` (300 dpi / 160 = 1,875), como en Screens.

## Colores

Las pantallas de ajustes del Karoo son siempre claras.

| Nombre | Color | Uso |
|---|---|---|
| Fondo | `#FFFFFF` | Fondo de todas las pantallas |
| Banda | `#F4F4F4` | Cabeceras de sección, selector, pista del deslizador |
| Separador | `#DDDDDD` | Líneas de 1 dp bajo el título y entre filas; relleno del deslizador; fondo de barras de progreso |
| Acento | `#A0B4BE` | Gris azulado: botón de volver, iconos de las filas, opción elegida del selector, mando del deslizador |
| Botón | `#6E8A98` | Gris azulado oscuro: botones rellenos («SELECCIONAR») e icono de acción en reposo |
| Texto | `#000000` | Texto normal, círculos de las listas de opciones, flecha de volver |
| Encabezado | `#1B2D2D` | Encabezados grandes de un ajuste y textos del selector |
| Texto secundario | `#7D7D7D` | Descripciones y subtítulos |
| Pista | `#979797` | Textos de poca importancia, como la versión |
| Círculo apagado | `#777777` | Anillo sin marcar en listas al estilo de «Pantalla en reposo». En la lista de opciones de la ficha de un sensor el anillo es negro |
| Verde | `#0DBA75` | «CONECTADO», marcas de correcto, borde de la tarjeta conectada |
| Verde relleno | `#32E09A` | Relleno de batería y progreso |
| Naranja | `#F5A623` | Aviso: algo se hizo pero sin confirmar |
| Rojo | `#FF5252` | Errores y acciones destructivas |
| Rojo cancelar | `#D34343` | Botón de cancelar (✕) |
| Azul confirmar | `#214559` | Botón de confirmar (✓) activo |
| Gris desactivado | `#BCBCBC` | Botón de confirmar sin nada elegido; borde del recuadro numérico |

## Letra

- **Familia:** la sans-serif del sistema, sin fuentes propias: la app no indica ninguna y el Karoo pone la suya.
- **Cuál es:** en las capturas parece IBM Plex Sans, no Roboto (reconocida a ojo). Solo importa para dibujar maquetas fuera del Karoo.
- **Tamaños:**

| Pieza | Tamaño | Peso | Otros |
|---|---|---|---|
| Título de pantalla | 17 sp | Seminegrita | Mayúsculas, espaciado 0,5 sp, centrado, una línea |
| Cabecera de sección | 13 sp | Seminegrita | Mayúsculas |
| Encabezado de un ajuste | 20 sp | Normal | Color Encabezado, interlineado 24 sp |
| Etiqueta de fila | 16 sp | Normal | Interlineado 20 sp |
| Subtítulo de fila | 13 sp | Normal | Texto secundario, interlineado 16 sp |
| Valor de fila (ENCENDIDO) | 13 sp | Normal | Mayúsculas, espaciado 0,3 sp |
| Opción de una lista | 15 sp | Normal | |
| Selector | 14 sp | Normal | Color Encabezado |
| Descripción | 14 sp | Normal | Texto secundario, interlineado 17 sp |
| Versión | 12 sp | Normal | Color Pista, centrado |
| Etiqueta de recuadro numérico | 18 sp | Normal | Negro |
| Unidad de recuadro numérico | 14 sp | Normal | Color Pista |
| Número de recuadro numérico | 33 sp aprox. | Normal | Letra estrecha (*condensed*), negro, centrado |

## Piezas

Todas las medidas en dp. El margen lateral general es de **12 dp** (el texto empieza a unos 22 px del borde).

### Título de pantalla
- **Texto:** nombre de la pantalla, centrado y en mayúsculas (`PANTALLA`, `LUZ 22603`).
- **Márgenes:** 3 arriba, 2 abajo y 8 a los lados.
- **Línea:** separador de 1 dp justo debajo.
- **Desplazamiento:** queda fijo arriba y no se desplaza con el contenido.

### Separador
- **Línea completa:** 1 dp de alto, color Separador, de borde a borde.
- **Línea con sangría:** separa grupos dentro de una página. Lleva 12 dp de margen lateral y 10 dp arriba y abajo.

### Cabecera de sección
- **Banda:** color Banda, de borde a borde.
- **Texto:** en mayúsculas (`CONFIGURACIÓN DEL SENSOR`, `GESTIONAR SENSOR`), con margen de 10 a la izquierda, 12 a la derecha, 22 arriba y 14 abajo.
- **Descripción opcional:** 8 dp por debajo del texto, en Texto secundario.
- **Línea:** separador de 1 dp debajo.

### Fila
Es la pieza básica de las listas.

| Parte | Medida |
|---|---|
| Alto mínimo | 52 dp |
| Márgenes | 12 a la izquierda, 10 a la derecha, 14 arriba y abajo |
| Icono opcional | 22 dp, color Acento, 14 dp de hueco hasta el texto |
| Etiqueta y subtítulo | Ocupan el espacio libre |
| Valor opcional | A la derecha, en mayúsculas, 8 dp de hueco |
| Separador | 1 dp debajo, salvo que la fila encabece una lista de opciones |

Toda la fila se puede tocar.

### Interruptor en una lista
- **Forma:** es una fila con el valor `ENCENDIDO` o `APAGADO` a la derecha.
- **Uso:** al tocar la fila cambia el valor (como «Control automático»).
- **Lo que no se usa:** los interruptores deslizantes de Android.

### Fila que abre una página
- **Forma:** es la misma fila, con su valor a la derecha.
- **Uso:** al tocarla abre una página propia, como «Alertas de audio» en el Karoo.
- **Cuándo:** cuando el ajuste tiene otros que dependen de él.

### Encabezado de un ajuste
- **Uso:** dentro de una página, encima de un selector o deslizador (`☼ Brillo automático`).
- **Icono:** de 22 dp en color Encabezado, a 6 dp del texto.
- **Texto:** de 20 sp.
- **Márgenes:** 12 a los lados, 22 arriba y 12 abajo.

### Selector
Para dos o más opciones que se ven todas a la vez («Apagado | Encendido», «Oscuro | Luz | Automático»).

| Parte | Medida |
|---|---|
| Caja | 42 dp de alto, ancho completo menos 12 dp a cada lado, color Banda, esquinas de 21 dp (píldora) |
| Relleno interior | 2 dp |
| Opción elegida | Fondo color Acento con esquinas de 19 dp |
| Opciones sin elegir | Sin fondo |
| Texto | 14 sp, color Encabezado, centrado, una línea |
| Reparto | Todas las opciones con el mismo ancho |

Va justo debajo de su encabezado y encima de su descripción. Un Apagado/Encendido dentro de una página es este selector con «Apagado | Encendido», en ese orden.

### Lista de opciones
Como «Modo predeterminado» en la ficha de una luz del Karoo.

- **Encabezado:** una fila con icono y sin separador debajo, y encima un separador de 1 dp.
- **Cada opción:**
  - 40 dp de alto mínimo;
  - texto de 15 sp en negro, con sangría de 33 dp a la izquierda;
  - círculo a la derecha, a 22 dp del borde.
- **Círculo:** 20 dp, con borde negro de 2 dp aunque no esté marcado. Marcado, lleva un punto negro de 11 dp en el centro.
- **Final:** 8 dp de aire tras la última opción.

### Tarjeta con muestra
Para elegir viendo cómo queda cada opción, como los campos de «Seleccionar datos». Si basta con el nombre, se usa la lista de opciones.

| Parte | Sin elegir | Elegida |
|---|---|---|
| Borde | 2 px, Acento | 3 px, Verde |
| Círculo (38 px, unos 20 dp) | Vacío, anillo de 2 px color Pista | Relleno Verde con marca blanca |

- **Fondo de la página:** color Banda.
- **Tarjeta:** 444 px de ancho (18 px de margen a cada lado) y esquinas de unos 10 px. En el Karoo mide 201 px de alto y su fondo es Banda, porque va dentro de un grupo blanco.
- **Círculo:** arriba a la derecha, a 19 px del borde derecho y 15 px del superior.
- **Nombre:** arriba a la izquierda, en mayúsculas y peso medio, a unos 23 px del borde.
- **Descripción:** debajo, en negro y peso normal, en dos o tres líneas cortas.
- **Muestra:** a la derecha, 240 × 128 px, fondo blanco, borde fino gris y esquinas de unos 14 px, a 15 px del borde derecho y del inferior.
- **Uso:** se toca toda la tarjeta.

**Variante de Screens (en maqueta, sin probar en el aparato):** para elegir el estilo de una pantalla entera.
- Tarjeta blanca de 300 px de alto, directamente sobre el fondo Banda, con 10 px entre tarjetas. Caben dos; el resto, desplazando.
- Muestra de 198 × 264 px (la proporción del campo a página completa), a la izquierda del círculo.
- La muestra la dibuja la propia app con datos de ejemplo.
- Se elige una sola opción y se guarda al tocar, con el botón de volver y sin botones de cancelar y confirmar.

### Deslizador
Como «Nivel de brillo».

| Parte | Medida |
|---|---|
| Zona táctil | 48 dp de alto, ancho completo menos 12 dp a cada lado |
| Pista | 26 dp de alto, color Banda, esquinas de 13 dp |
| Parte recorrida | Igual, en color Separador, hasta el centro del mando |
| Mando | Círculo de 48 dp, color Acento, con un icono negro de 24 dp |

Responde a tocar y a arrastrar. El valor se guarda al soltar.

### Recuadro numérico
Para escribir un número, como FC en reposo, FC máx. y los límites de cada zona en «Zonas de frecuencia cardíaca».

- **Bloque:** fondo color Banda, con un separador de 1 dp bajo el título.
- **Fila:** etiqueta a la izquierda y, debajo, la unidad. Margen de 15 dp a cada lado.
- **Recuadro:** a la derecha, 65 × 43 dp, borde de 1 dp color Gris desactivado, esquinas de unos 10 dp y sin relleno (se ve la banda).
- **Número:** dentro del recuadro, centrado (ver la tabla de letra).

### Descripción
- **Texto:** 14 sp, interlineado 17 sp, color Texto secundario.
- **Márgenes:** 12 a los lados y 10 arriba y abajo.
- **Uso:** para explicar lo que no es evidente. Si algo se entiende solo, no se explica.

### Resultado de una acción
Por ejemplo, el botón ▶ de probar una luz.

- **En reposo:** icono color Botón.
- **Mientras se hace:** un círculo de carga en el mismo sitio.
- **Al terminar:** el icono cambia de color durante unos segundos y vuelve solo a su color de reposo:
  - Verde: hecho y confirmado;
  - Naranja: hecho, pero sin confirmar;
  - Rojo: ha fallado.
- **Sin texto:** el resultado no añade ni cambia líneas en la pantalla. El motivo de un fallo va al registro de la app (log), no a la pantalla.

### Tarjeta de estado
Arriba de la ficha de un sensor.

- **Borde:** 1 dp, verde si está conectado o color Separador si no.
- **Márgenes:** 12 a los lados y 12 arriba y abajo.
- **Primera línea:** icono de conexión, `CONECTADO` o `DESCONECTADO` (14 sp, peso medio, verde o gris) y el icono del sensor a la derecha.
- **Batería, si la hay:** etiqueta en mayúsculas de 16 sp seminegrita con el icono de batería, alineada a la derecha. Debajo, una barra de 8 dp con esquinas de 4 dp: fondo color Separador y relleno Verde relleno.

### Botón de volver
- **Forma:** media píldora de 54 × 54 dp, pegada al borde izquierdo, con las esquinas derechas redondeadas a 27 dp y las izquierdas rectas.
- **Color:** Acento.
- **Posición:** abajo a la izquierda, a 9 dp del borde inferior, a la altura del botón físico inferior izquierdo. Así lo táctil y lo físico quedan en el mismo sitio.
- **Flecha:** negra, de 18 dp, a 14 dp del borde izquierdo.
- **Siempre visible:** flota sobre el contenido.
- **Comportamiento:** hace lo mismo que el botón físico. En una página interior vuelve a la anterior; en la principal cierra la app.
- **Espacio libre:** el contenido que se desplaza deja 72 dp libres al final para que la última fila no quede tapada.

### Botones de cancelar y confirmar
Los usa el Karoo cuando se eligen varias cosas y se aplican juntas. Si cada cambio se guarda al momento, no se ponen: basta el botón de volver.

- **Forma:** medias píldoras de 101 × 101 px, como el botón de volver, una pegada a cada lado y a la misma altura.
- **Cancelar:** a la izquierda, Rojo cancelar, con una ✕ blanca.
- **Confirmar:** a la derecha, Azul confirmar, con una ✓ blanca. Sin nada elegido, Gris desactivado con la ✓ gris oscura.

## Cómo se monta una pantalla

1. **Título** fijo arriba, con su separador.
2. **Contenido** que se desplaza, con 72 dp libres al final.
3. **Secciones:** cabecera de sección y, debajo, sus filas.
4. **Ajustes que dependen de otro** van en una página propia:
   - en la lista principal, el ajuste es una fila con su valor (`ENCENDIDO`);
   - al tocarla se abre una página con el mismo título, que tiene encabezado, selector y descripción;
   - si está encendido, debajo aparece un separador con sangría y los ajustes que dependen de él, cada uno con su encabezado, selector y descripción;
   - si está apagado, los dependientes no se muestran.
5. **Versión** al final de la pantalla principal: `Versión X`, en color Pista, 16 dp por debajo del último elemento.
6. **Botón de volver** flotando abajo a la izquierda.

## Iconos

- **Estilo:** iconos de Material en versión de contorno (*outlined*), de 22 dp.
- **Color:** Acento en las filas y Encabezado en los encabezados de ajuste.
- **Equivalencia:** no son los del Karoo, pero son los que más se parecen.

## Criterios

Salen de lo que se pidió en LightControl.

- **Lo más parecido posible al Karoo,** para que la app quede integrada.
- **No explicar lo evidente.** Si algo funciona siempre (como el cambio de día a noche), ni se configura ni se avisa.
- **Solo hablar cuando algo va mal.** Una conexión que funciona no necesita mensaje. Tampoco se muestran datos de diagnóstico (horas de amanecer, estados internos) en la pantalla normal.
- **Textos cortos,** que quepan en una o dos líneas. Por ejemplo, «Radar» y no «Trasera con radar».
- **Mensajes que no muevan la pantalla.** Un resultado se indica cambiando el color de un icono, no añadiendo ni cambiando una línea que empuja el resto (ver «Resultado de una acción»).
- **En español,** con la ortografía correcta.
- **«El Karoo», en masculino,** porque es un ciclocomputador: «el Karoo», «del Karoo», «reinicia el Karoo». También en descripciones, mensajes y README.

## Pendiente de medir

- **Campos de datos en marcha:** letra, colores y cabecera de los campos nativos, de día y de noche. Hacen falta capturas de una página de datos del Karoo.
- **Aviso en ruta (`InRideAlert`):** cómo se ve el banner. Se puede capturar con LightControl: con «Avisar cambio de modo» activado, sale al cambiar de día a noche.
