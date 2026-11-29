package com.example.iosdroid

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val Card = Color(0xCC1C1C1E)

@Composable
fun AnalogClock(tz: TimeZone = TimeZone.getDefault(), modifier: Modifier = Modifier, face: Color = Color.Transparent) {
    val now by produceState(System.currentTimeMillis()) { while (true) { value = System.currentTimeMillis(); delay(100) } }
    val cal = Calendar.getInstance(tz).apply { timeInMillis = now }
    val s = cal.get(Calendar.SECOND) + cal.get(Calendar.MILLISECOND) / 1000f
    val m = cal.get(Calendar.MINUTE) + s / 60f
    val h = (cal.get(Calendar.HOUR) % 12) + m / 60f

    Canvas(modifier) {
        val r = size.minDimension / 2
        val c = center
        fun dir(deg: Float): Offset { val a = deg * PI.toFloat() / 180f; return Offset(sin(a), -cos(a)) }
        fun hand(deg: Float, len: Float, w: Float, col: Color) =
            drawLine(col, c, c + dir(deg) * (r * len), w, StrokeCap.Round)

        if (face != Color.Transparent) drawCircle(face, r)
        for (i in 0 until 12) {
            val d = dir(i * 30f)
            val big = i % 3 == 0
            drawLine(Color.White.copy(alpha = if (big) 1f else 0.55f), c + d * (r * 0.82f), c + d * (r * 0.94f),
                if (big) r * 0.05f else r * 0.025f, StrokeCap.Round)
        }
        hand(h * 30f, 0.5f, r * 0.075f, Color.White)
        hand(m * 6f, 0.78f, r * 0.055f, Color.White)
        hand(s * 6f, 0.86f, r * 0.025f, Color(0xFFFF9F0A))
        drawCircle(Color(0xFFFF9F0A), r * 0.05f, c)
    }
}

@Composable
fun AnalogWidget(modifier: Modifier = Modifier) {
    Box(modifier.clip(RoundedCornerShape(24.dp)).background(Card).padding(14.dp)) { AnalogClock(modifier = Modifier.fillMaxSize()) }
}

@Composable
fun DigitalWidget(modifier: Modifier = Modifier) {
    val now by produceState(Date()) { while (true) { value = Date(); delay(1000) } }
    Column(modifier.clip(RoundedCornerShape(24.dp)).background(Card).padding(14.dp),
        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(SimpleDateFormat("H:mm", Locale.getDefault()).format(now), color = Color.White, fontSize = 46.sp, fontWeight = FontWeight.Bold)
        Text(SimpleDateFormat("EEE, d MMM", Locale.getDefault()).format(now), color = Color(0xFFFF9F0A), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun WorldClockWidget(modifier: Modifier = Modifier) {
    val cities = listOf("Local" to TimeZone.getDefault(), "New York" to TimeZone.getTimeZone("America/New_York"),
        "London" to TimeZone.getTimeZone("Europe/London"), "Tokyo" to TimeZone.getTimeZone("Asia/Tokyo"))
    val now = System.currentTimeMillis()
    val local = TimeZone.getDefault().getOffset(now)
    Row(modifier.clip(RoundedCornerShape(24.dp)).background(Card).padding(12.dp),
        horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
        cities.forEach { (name, tz) ->
            val diff = (tz.getOffset(now) - local) / 3600000.0
            val label = if (name == "Local") "Today" else
                (if (diff >= 0) "+" else "") + (if (diff % 1.0 == 0.0) diff.toInt().toString() else diff.toString()) + "HRS"
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                AnalogClock(tz, Modifier.size(58.dp), face = Color(0xFF2C2C2E))
                Text(name, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp))
                Text(label, color = Color(0xFF9A9A9F), fontSize = 10.sp)
            }
        }
    }
}

/** Left-most pager page, like iOS "Today View". */
@Composable
fun TodayPage() {
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Today", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AnalogWidget(Modifier.weight(1f).aspectRatio(1f))
            DigitalWidget(Modifier.weight(1f).aspectRatio(1f))
        }
        WorldClockWidget(Modifier.fillMaxWidth())
    }
}
