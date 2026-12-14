/* AEmulator 1998 Edition, 2026-12-14: Calm - a quiet full-screen pause: drifting stars on a night-blue sky and a soft circle
 * to breathe along with (4 s in, 6 s out). Tap anywhere to close. GPL-3.0; see LICENSE and NOTICE.md. */
package app.aemu.ui

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.withFrameMillis
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.aemu.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private class CalmStar(val x: Float, val y: Float, val r: Float, val speed: Float, val phase: Float)

/** One breath: 4 s in, 6 s out. Returns 0..1 (circle size) and whether it is breathing in. */
private fun breath(ms: Long): Pair<Float, Boolean> {
    val t = (ms % 10_000L).toFloat()
    return if (t < 4_000f) {
        val p = t / 4_000f
        (0.5f - 0.5f * cos(PI.toFloat() * p)) to true
    } else {
        val p = (t - 4_000f) / 6_000f
        (0.5f + 0.5f * cos(PI.toFloat() * p)) to false
    }
}

@Composable
fun RetroCalm(onClose: () -> Unit) {
    val stars = remember {
        val rnd = java.util.Random(1998)
        List(90) { CalmStar(rnd.nextFloat(), rnd.nextFloat(), 1f + rnd.nextFloat() * 2.2f, 0.004f + rnd.nextFloat() * 0.012f, rnd.nextFloat() * 6.28f) }
    }
    var now by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        val start = withFrameMillis { it }
        while (true) withFrameMillis { now = it - start }
    }
    BackHandler(onBack = onClose)
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(
            Modifier.fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color(0xFF000030), Color(0xFF000060), Color(0xFF0A2A5A))))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClose),
        ) {
            val (grow, inhale) = breath(now)
            val sec = now / 1000f
            Canvas(Modifier.fillMaxSize()) {
                // stars drift slowly upward and twinkle
                for (s in stars) {
                    val y = ((s.y - sec * s.speed) % 1f + 1f) % 1f
                    val a = 0.45f + 0.45f * sin(sec * 0.8f + s.phase)
                    drawCircle(Color.White.copy(alpha = a), s.r.dp.toPx(), Offset(s.x * this.size.width, y * this.size.height))
                }
                // the breathing circle: a soft glow and a ring
                val c = Offset(this.size.width / 2f, this.size.height * 0.42f)
                val base = minOf(this.size.width, this.size.height)
                val r = base * (0.14f + 0.14f * grow)
                drawCircle(Brush.radialGradient(listOf(Color(0x5580C8FF), Color(0x0080C8FF)), c, r * 1.8f), r * 1.8f, c)
                drawCircle(Color(0x6690D0FF), r, c)
                drawCircle(Color(0xCCB8E0FF), r, c, style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()))
            }
            Column(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 56.dp, start = 24.dp, end = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Text(stringResource(if (inhale) R.string.calm_in else R.string.calm_out), color = Color(0xFFDDEEFF), fontSize = 26.sp, textAlign = TextAlign.Center)
                Text(stringResource(R.string.calm_hint), color = Color(0x99DDEEFF), fontSize = 13.sp, textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 12.dp))
            }
        }
    }
}
