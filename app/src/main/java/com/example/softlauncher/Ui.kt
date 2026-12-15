package com.example.softlauncher

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val Accent = Color(0xFF7C9CFF)
val Dim = Color.White.copy(alpha = 0.7f)

fun bgColors(i: Int): List<Color> = when (i) {
    1 -> listOf(Color(0xFF0E2A33), Color(0xFF1F3B5C), Color(0xFF3A2A5C))
    2 -> listOf(Color(0xFF16181D), Color(0xFF23262E))
    else -> listOf(Color(0xFF0B1020), Color(0xFF1B1840))
}

fun Modifier.tactile(onLong: (() -> Unit)? = null, onTap: () -> Unit): Modifier = composed {
    var pressed by remember { mutableStateOf(false) }
    val sc by animateFloatAsState(
        if (pressed) 0.94f else 1f,
        spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium), label = "press"
    )
    val tap by rememberUpdatedState(onTap)
    val long by rememberUpdatedState(onLong)
    this.graphicsLayer { scaleX = sc; scaleY = sc }
        .pointerInput(onLong != null) {
            detectTapGestures(
                onPress = { pressed = true; tryAwaitRelease(); pressed = false },
                onLongPress = if (onLong != null) ({ _: Offset -> long?.invoke() }) else null,
                onTap = { tap() }
            )
        }
}

@Composable
fun Panel(
    st: S, modifier: Modifier = Modifier, pill: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = if (pill) CircleShape else RoundedCornerShape(minOf(st.corner, 28).dp)
    val fill: Color
    val border: Brush
    when (st.skin) {
        0 -> {
            fill = Color(0xFF1B2133).copy(alpha = st.opacity)
            border = Brush.linearGradient(listOf(Color.White.copy(.45f), Color.White.copy(.05f), Color.White.copy(.22f)))
        }
        1 -> {
            fill = Color(0xFF3A3D4A).copy(alpha = maxOf(0.92f, st.opacity))
            border = Brush.linearGradient(listOf(Color(0xFFC4C8D8), Color(0xFF555A6E)))
        }
        else -> {
            fill = Color(0xFF14171F)
            border = SolidColor(Color.Transparent)
        }
    }
    val bw = if (st.skin == 1) 2.dp else 1.dp
    Box(modifier.clip(shape).background(fill, shape).border(bw, border, shape), content = content)
}

@Composable
fun IconTile(st: S, app: App, size: Dp) {
    val shape = RoundedCornerShape(minOf(st.corner.dp, size / 2))
    Box(
        Modifier.size(size).clip(shape).background(Color.White.copy(.08f), shape)
            .border(1.dp, Color.White.copy(.15f), shape),
        contentAlignment = Alignment.Center
    ) {
        Image(bitmap = app.icon, contentDescription = app.label, modifier = Modifier.size(size * 0.78f))
    }
}

@Composable
fun Chip(text: String, selected: Boolean, onTap: () -> Unit) {
    Box(
        Modifier.tactile(onTap = onTap).clip(CircleShape)
            .background(if (selected) Accent.copy(.35f) else Color.White.copy(.08f))
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) { Text(text, color = Color.White, fontSize = 12.sp) }
}

@Composable
fun SliderRow(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Column {
        Text(label, color = Dim, fontSize = 12.sp)
        Slider(
            value = value.coerceIn(range.start, range.endInclusive), onValueChange = onChange, valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = Accent, activeTrackColor = Accent, inactiveTrackColor = Color.White.copy(.15f)
            )
        )
    }
}

@Composable
fun ToggleRow(label: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().tactile(onTap = { onChange(!on) }),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = Color.White, fontSize = 13.sp)
        Box(
            Modifier.width(42.dp).height(24.dp).clip(CircleShape)
                .background(if (on) Accent else Color.White.copy(.15f)).padding(3.dp),
            contentAlignment = if (on) Alignment.CenterEnd else Alignment.CenterStart
        ) { Box(Modifier.size(18.dp).clip(CircleShape).background(Color.White)) }
    }
}

@Composable
fun Stepper(label: String, value: Int, onChange: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = Color.White, fontSize = 13.sp)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Chip("−", false) { onChange(value - 1) }
            Text("$value", color = Color.White, fontSize = 14.sp)
            Chip("+", false) { onChange(value + 1) }
        }
    }
}

@Composable
fun MenuRow(text: String, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().tactile(onTap = onClick).clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(.07f)).padding(horizontal = 14.dp, vertical = 11.dp)
    ) { Text(text, color = Color.White, fontSize = 13.sp) }
}

@Composable
fun SearchPill(value: String, hint: String, modifier: Modifier, onChange: (String) -> Unit) {
    Row(
        modifier.clip(CircleShape).background(Color.White.copy(.09f)).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Default.Search, null, tint = Dim, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) Text(hint, color = Color.White.copy(.45f), fontSize = 13.sp)
            BasicTextField(
                value = value, onValueChange = onChange, singleLine = true,
                textStyle = TextStyle(color = Color.White, fontSize = 13.sp),
                cursorBrush = SolidColor(Accent), modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun Decor() {
    Canvas(Modifier.fillMaxSize()) {
        val step = 28.dp.toPx()
        var x = step / 2
        while (x < size.width) {
            var y = step / 2
            while (y < size.height) {
                drawCircle(Color.White.copy(.07f), 1.2.dp.toPx(), Offset(x, y))
                y += step
            }
            x += step
        }
        val r = size.height * 0.8f
        val c1 = Offset(size.width * 0.2f, size.height * 0.3f)
        drawCircle(Brush.radialGradient(listOf(Color(0x557C9CFF), Color.Transparent), center = c1, radius = r), r, c1)
        val c2 = Offset(size.width * 0.85f, size.height * 0.85f)
        drawCircle(Brush.radialGradient(listOf(Color(0x44C77CFF), Color.Transparent), center = c2, radius = r), r, c2)
    }
}

@Composable
fun StartLogo() {
    Canvas(Modifier.size(22.dp)) {
        val g = 2.dp.toPx(); val s = (size.width - g) / 2; val r = androidx.compose.ui.geometry.CornerRadius(5.dp.toPx())
        for (i in 0..1) for (j in 0..1)
            drawRoundRect(Accent, Offset(i * (s + g), j * (s + g)), androidx.compose.ui.geometry.Size(s, s), r)
    }
}

@Composable
fun AppLabel(text: String) {
    Text(text, color = Color.White, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
}
