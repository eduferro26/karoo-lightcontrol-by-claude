package io.github.derstrassi.karoofirefly.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Sizes measured from Karoo OS screenshots (480x800 px, 1.875 px per dp).

/** Horizontal inset of headers and rows (text starts ~22 px from the edge). */
private val EdgePadding = 12.dp

/** Space to leave under scrolling content so the last row clears the back button. */
val KarooBackButtonClearance = 72.dp

/** Screen title: centred, upper case, with a 1 dp grey line under it ("PANTALLA", "LUZ 22603"). */
@Composable
fun KarooTitleBar(title: String) {
    Column(modifier = Modifier.fillMaxWidth().background(KarooColors.Background)) {
        Text(
            title.uppercase(),
            modifier = Modifier.fillMaxWidth().padding(top = 3.dp, bottom = 2.dp, start = 8.dp, end = 8.dp),
            textAlign = TextAlign.Center,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.5.sp,
            color = KarooColors.Text,
            maxLines = 1,
        )
        KarooDivider()
    }
}

@Composable
fun KarooDivider() {
    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(KarooColors.Divider))
}

/** Grey band with an upper-case label ("CONFIGURACIÓN DEL SENSOR", "GESTIONAR SENSOR"). */
@Composable
fun KarooSectionHeader(
    title: String,
    description: String? = null,
) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(KarooColors.Band)
                .padding(start = 10.dp, end = EdgePadding, top = 22.dp, bottom = 14.dp),
    ) {
        Text(title.uppercase(), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = KarooColors.Text)
        if (description != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(description, fontSize = 14.sp, color = KarooColors.TextSecondary, lineHeight = 17.sp)
        }
    }
    KarooDivider()
}

/** Plain grey explanatory text on white, as under Karoo's display settings. */
@Composable
fun KarooDescription(
    text: String,
    color: Color = KarooColors.TextSecondary,
) {
    Text(
        text,
        modifier = Modifier.fillMaxWidth().padding(horizontal = EdgePadding, vertical = 10.dp),
        fontSize = 14.sp,
        lineHeight = 17.sp,
        color = color,
    )
}

/**
 * A list row: optional slate icon, label (and optional sub-label), optional upper-case value on the
 * right ("Control automático   ENCENDIDO"), optional trailing content. Followed by a divider.
 */
@Composable
fun KarooRow(
    label: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    iconTint: Color = KarooColors.Accent,
    labelColor: Color = KarooColors.Text,
    subLabel: String? = null,
    subLabelColor: Color = KarooColors.TextSecondary,
    value: String? = null,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    showDivider: Boolean = true,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .background(KarooColors.Background)
                .let { if (onClick != null) it.clickable(onClick = onClick) else it }
                .padding(start = EdgePadding, end = 10.dp, top = 14.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.width(14.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(label, fontSize = 16.sp, color = labelColor, lineHeight = 20.sp)
            if (subLabel != null) {
                Text(subLabel, fontSize = 13.sp, color = subLabelColor, lineHeight = 16.sp)
            }
        }
        if (value != null) {
            Spacer(modifier = Modifier.width(8.dp))
            Text(value.uppercase(), fontSize = 13.sp, letterSpacing = 0.3.sp, color = KarooColors.Text)
        }
        trailing?.invoke()
    }
    if (showDivider) KarooDivider()
}

/** On/off setting shown the Karoo way: tap the row, the value reads ENCENDIDO / APAGADO. */
@Composable
fun KarooToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    icon: ImageVector? = null,
    subLabel: String? = null,
) {
    KarooRow(
        label = label,
        icon = icon,
        subLabel = subLabel,
        value = if (checked) "Encendido" else "Apagado",
        onClick = { onCheckedChange(!checked) },
    )
}

/**
 * Option in a mode list, as on Karoo's own light page ("Modo predeterminado"): label indented
 * under the heading row, black ring on the right, 40 dp rows.
 */
@Composable
fun KarooRadioRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 40.dp)
                .clickable(onClick = onClick)
                .padding(start = 33.dp, end = 22.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, fontSize = 15.sp, color = KarooColors.Text, modifier = Modifier.weight(1f))
        KarooRadio(selected)
    }
}

@Composable
private fun KarooRadio(selected: Boolean) {
    Box(
        modifier = Modifier.size(20.dp).border(2.dp, KarooColors.Text, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) Box(modifier = Modifier.size(11.dp).background(KarooColors.Text, CircleShape))
    }
}

/** Big setting heading with its icon ("☼ Brillo automático"), as on Karoo's display settings. */
@Composable
fun KarooHeading(
    text: String,
    icon: ImageVector? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = EdgePadding, end = EdgePadding, top = 22.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = KarooColors.Heading, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(text, fontSize = 20.sp, lineHeight = 24.sp, color = KarooColors.Heading)
    }
}

/** Grey line between setting groups, inset like the text. */
@Composable
fun KarooInsetDivider() {
    Box(
        modifier =
            Modifier
                .padding(horizontal = EdgePadding, vertical = 10.dp)
                .fillMaxWidth()
                .height(1.dp)
                .background(KarooColors.Divider),
    )
}

/**
 * Karoo's segmented selector ("Apagado | Encendido", "Oscuro | Luz | Automático"): grey pill, the
 * chosen option highlighted in slate.
 */
@Composable
fun KarooSegmented(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    Row(
        modifier =
            Modifier
                .padding(horizontal = EdgePadding)
                .fillMaxWidth()
                .height(42.dp)
                .background(KarooColors.Band, RoundedCornerShape(21.dp))
                .padding(2.dp),
    ) {
        options.forEachIndexed { index, option ->
            val selected = index == selectedIndex
            Box(
                modifier =
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(if (selected) KarooColors.Accent else Color.Transparent, RoundedCornerShape(19.dp))
                        .clickable { if (!selected) onSelect(index) },
                contentAlignment = Alignment.Center,
            ) {
                Text(option, fontSize = 14.sp, color = KarooColors.Heading, maxLines = 1)
            }
        }
    }
}

/** On/off as Karoo shows it on a settings page: "Apagado | Encendido". */
@Composable
fun KarooOnOff(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    KarooSegmented(listOf("Apagado", "Encendido"), if (checked) 1 else 0) { onCheckedChange(it == 1) }
}

/** Karoo's slider ("Nivel de brillo"): grey rounded track, darker fill, big slate knob with an icon. */
@Composable
fun KarooSlider(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    icon: ImageVector,
) {
    val onChange by rememberUpdatedState(onValueChange)
    val onFinished by rememberUpdatedState(onValueChangeFinished)
    val span = (valueRange.endInclusive - valueRange.start).takeIf { it > 0f } ?: 1f
    val fraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)
    BoxWithConstraints(modifier = Modifier.padding(horizontal = EdgePadding).fillMaxWidth().height(48.dp)) {
        val density = LocalDensity.current
        val widthPx = constraints.maxWidth.toFloat()
        val thumbPx = with(density) { 48.dp.toPx() }
        val travelPx = (widthPx - thumbPx).coerceAtLeast(1f)

        fun valueAt(x: Float): Float = valueRange.start + ((x - thumbPx / 2f) / travelPx).coerceIn(0f, 1f) * span

        val thumbOffsetPx = fraction * travelPx
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .pointerInput(widthPx) {
                        detectTapGestures { offset ->
                            onChange(valueAt(offset.x))
                            onFinished()
                        }
                    }.pointerInput(widthPx) {
                        detectHorizontalDragGestures(
                            onDragEnd = { onFinished() },
                            onDragCancel = { onFinished() },
                        ) { change, _ ->
                            change.consume()
                            onChange(valueAt(change.position.x))
                        }
                    },
        ) {
            Box(
                modifier =
                    Modifier
                        .align(Alignment.CenterStart)
                        .fillMaxWidth()
                        .height(26.dp)
                        .background(KarooColors.Band, RoundedCornerShape(13.dp)),
            )
            Box(
                modifier =
                    Modifier
                        .align(Alignment.CenterStart)
                        .width(with(density) { (thumbOffsetPx + thumbPx / 2f).toDp() })
                        .height(26.dp)
                        .background(KarooColors.Divider, RoundedCornerShape(13.dp)),
            )
            Box(
                modifier =
                    Modifier
                        .offset { IntOffset(thumbOffsetPx.roundToInt(), 0) }
                        .size(48.dp)
                        .background(KarooColors.Accent, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = KarooColors.Text, modifier = Modifier.size(24.dp))
            }
        }
    }
}

/** Status card at the top of a sensor page: green outline and text when connected. */
@Composable
fun KarooStatusCard(
    connected: Boolean,
    batteryLabel: String?,
    batteryPercent: Int?,
    icon: ImageVector,
) {
    val color = if (connected) KarooColors.Green else KarooColors.TextSecondary
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .border(1.dp, if (connected) KarooColors.Green else KarooColors.Divider)
                .padding(horizontal = EdgePadding, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Share, contentDescription = null, tint = color, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                if (connected) "CONECTADO" else "DESCONECTADO",
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = color,
                modifier = Modifier.weight(1f),
            )
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(22.dp))
        }
        if (batteryLabel != null) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    batteryLabel.uppercase(),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = KarooColors.Text,
                )
                Icon(Icons.Filled.BatteryStd, contentDescription = null, tint = KarooColors.Text, modifier = Modifier.size(22.dp))
            }
            Spacer(modifier = Modifier.height(4.dp))
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .background(KarooColors.Divider, RoundedCornerShape(4.dp)),
            ) {
                val fraction = ((batteryPercent ?: 0).coerceIn(0, 100)) / 100f
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth(fraction)
                            .height(8.dp)
                            .background(KarooColors.GreenFill, RoundedCornerShape(4.dp)),
                )
            }
        }
    }
}

/**
 * Karoo's back control: a 54 dp half-pill flush with the left edge, 9 dp above the bottom, level
 * with the lower-left hardware button, black arrow. Karoo hides Android's navigation bar.
 */
@Composable
fun KarooBackButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier =
            modifier
                .padding(bottom = 9.dp)
                .size(54.dp)
                .background(
                    KarooColors.Accent,
                    RoundedCornerShape(topStart = 0.dp, bottomStart = 0.dp, topEnd = 27.dp, bottomEnd = 27.dp),
                ).clickable(onClick = onClick)
                .padding(start = 14.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Icon(
            Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = "Atrás",
            tint = KarooColors.Text,
            modifier = Modifier.size(18.dp),
        )
    }
}
