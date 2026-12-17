/* AEmulator 1998 Edition, 2026-12-17: two otters asleep on calm water, holding paws so they don't drift apart. Tap the sky to
 * add a star (your stars stay there next time), tap the water for ripples. Original pixel art. GPL-3.0; see LICENSE and NOTICE.md. */
package app.aemu.ui

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.aemu.R
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.sin

/** A point of the scene in fractions of its size; [born] is when it appeared, in scene milliseconds. */
private class ScenePoint(val x: Float, val y: Float, val born: Long)

private const val SEA = 0.62f
private const val MAX_STARS = 200

private val Floating = listOf(
    ".DD......DD.",
    "DBBDDDDDDBBD",
    "DBBBBBBBBBBD",
    "DBBBBBBBBBBD",
    "DBBBBBBBBBBD",
    "DKKBCCCCBKKD",
    "DBBCCKKCCBBD",
    "DBCCCCCCCCBD",
    ".DCCCCCCCCD.",
    ".DBDCCCCDBD.",
    "DBBCCCCCCBBD",
    "DBBCCCCCCBBD",
    "DBBCCCCCCBBD",
    "DBBCCCCCCBBD",
    "DBBCCCCCCBBD",
    "DBBCCCCCCBBD",
)

private val FloatingRock = Floating.toMutableList().also {
    it[9] = ".DBDRRRRDBD."
    it[10] = "DBBRWWRRRBBD"
    it[11] = "DBDRWRRRRDBD"
    it[12] = "DBBDRRRRDBBD"
}

private val Zed = listOf("NNN", "..N", ".N.", "N..", "NNN")

private val DarkFur = mapOf('D' to Color(0xFF4A2E1A), 'B' to Color(0xFF8B5A34), 'C' to Color(0xFFEBD3AC),
    'K' to Color(0xFF15100C), 'R' to Retro.Shadow, 'W' to Retro.Light)
private val LightFur = DarkFur + mapOf('D' to Color(0xFF5C3D24), 'B' to Color(0xFFA8744A), 'C' to Color(0xFFF5E4C6))

private fun DrawScope.px(c: Color, x: Float, y: Float, w: Float, h: Float, alpha: Float = 1f) =
    drawRect(c, Offset(floor(x), floor(y)), Size(w, h), alpha.coerceIn(0f, 1f))

private fun DrawScope.sprite(rows: List<String>, colors: Map<Char, Color>, x: Float, y: Float, cell: Float, alpha: Float = 1f) =
    rows.forEachIndexed { j, row ->
        row.forEachIndexed { i, ch -> colors[ch]?.let { px(it, x + i * cell, y + j * cell, cell, cell, alpha) } }
    }

private fun starPrefs(ctx: Context) = ctx.getSharedPreferences("retro_otters", Context.MODE_PRIVATE)

private fun loadStars(ctx: Context): List<ScenePoint> =
    starPrefs(ctx).getString("stars", "").orEmpty().split(';').mapNotNull { s ->
        val p = s.split(',').mapNotNull { it.toFloatOrNull() }
        if (p.size == 2) ScenePoint(p[0], p[1], -10_000L) else null
    }.takeLast(MAX_STARS)

private fun saveStars(ctx: Context, stars: List<ScenePoint>) =
    starPrefs(ctx).edit().putString("stars", stars.joinToString(";") { "${it.x},${it.y}" }).apply()

@Composable
fun RetroOtters(onClose: () -> Unit) {
    val ctx = LocalContext.current
    val sky = remember {
        val rnd = java.util.Random(1998)
        List(70) { Triple(rnd.nextFloat(), rnd.nextFloat() * (SEA - 0.04f), rnd.nextFloat() * 6.28f) }
    }
    val mine = remember { mutableStateListOf<ScenePoint>().apply { addAll(loadStars(ctx)) } }
    val ripples = remember { mutableStateListOf<ScenePoint>() }
    var now by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        val start = withFrameMillis { it }
        while (true) withFrameMillis { now = it - start }
    }
    BackHandler(onBack = onClose)
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val about = stringResource(R.string.otters_about)
        Box(Modifier.fillMaxSize().background(Color(0xFF0D1638))) {
            Canvas(
                Modifier.fillMaxSize().semantics { contentDescription = about }
                    .pointerInput(Unit) {
                        detectTapGestures { at ->
                            val p = ScenePoint(at.x / size.width, at.y / size.height, now)
                            if (p.y < SEA) {
                                mine.add(p)
                                if (mine.size > MAX_STARS) mine.removeAt(0)
                                saveStars(ctx, mine)
                            } else {
                                ripples.removeAll { now - it.born > 1_600 }
                                ripples.add(p)
                            }
                        }
                    },
            ) { scene(now, sky, mine, ripples) }
            Box(Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(12.dp)) {
                RetroCaptionButton("×", stringResource(R.string.close), onClose)
            }
            Text(stringResource(R.string.otters_hint), color = Color(0xCCDDEEFF), fontSize = 14.sp, textAlign = TextAlign.Center,
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 40.dp, start = 24.dp, end = 24.dp))
        }
    }
}

private fun DrawScope.scene(now: Long, sky: List<Triple<Float, Float, Float>>, mine: List<ScenePoint>, ripples: List<ScenePoint>) {
    val w = size.width; val h = size.height
    val t = now / 1000f
    val cell = floor(minOf(w / 40f, h / 40f)).coerceAtLeast(1f)
    val dot = floor(cell / 4f).coerceAtLeast(1f)
    val sea = floor(h * SEA)

    px(Color(0xFF141F4A), 0f, h * 0.34f, w, h)
    px(Color(0xFF1B2A5C), 0f, h * 0.52f, w, h)
    sky.forEachIndexed { i, (x, y, phase) ->
        val s = if (i % 5 == 0) dot * 2 else dot
        px(Color(0xFFEEEDFE), x * w, y * h, s, s, 0.55f + 0.4f * sin(t * 1.1f + phase))
    }
    mine.forEach { s ->
        // a new star arrives big and settles
        val fresh = (1f - (now - s.born) / 1_200f).coerceIn(0f, 1f)
        val arm = dot * (2f + floor(fresh * 4f))
        val a = 0.7f + 0.3f * sin(t * 1.1f + s.x * 40f)
        val cx = floor(s.x * w); val cy = floor(s.y * h)
        px(Color(0xFFFAC775), cx - arm, cy, arm * 2 + dot, dot, a)
        px(Color(0xFFFAC775), cx, cy - arm, dot, arm * 2 + dot, a)
    }

    // the moon
    val mx = w * 0.68f; val my = h * 0.13f
    px(Color(0xFFFAEEDA), mx + cell, my, cell * 4, cell * 6)
    px(Color(0xFFFAEEDA), mx, my + cell, cell * 6, cell * 4)
    px(Color(0xFFE6D3AE), mx + cell, my + cell * 2, cell, cell)
    px(Color(0xFFE6D3AE), mx + cell * 3, my + cell * 3.5f, cell * 1.5f, cell)

    // the otters, paw in paw
    val x = floor((w - cell * 27) / 2)
    val y = sea - cell * 13 + floor(sin(t * 0.9f) * cell / 2)
    sprite(FloatingRock, DarkFur, x, y, cell)
    sprite(Floating, LightFur, x + cell * 15, y, cell)
    px(DarkFur.getValue('D'), x + cell * 11, y + cell * 9, cell * 5, cell)
    px(DarkFur.getValue('B'), x + cell * 11, y + cell * 10, cell * 2.5f, cell * 2)
    px(LightFur.getValue('B'), x + cell * 13.5f, y + cell * 10, cell * 2.5f, cell * 2)
    px(DarkFur.getValue('D'), x + cell * 11, y + cell * 12, cell * 5, cell)
    listOf(12f to 0f, 27f to 0.5f).forEach { (col, shift) ->
        val k = (t * 0.35f + shift) % 1f
        sprite(Zed, mapOf('N' to Color(0xFFB5D4F4)), x + cell * (col + k), y - cell * (1 + k * 3), floor(cell / 2), sin(k * PI.toFloat()))
    }

    // the water, with the moon on it
    var i = 0f
    while (i < w) {
        val u = i / cell
        val wave = floor((sin(u * 0.24f + t * 0.9f) * 0.5f + sin(u * 0.09f - t * 0.5f) * 0.35f) * dot * 2) + dot
        px(Color(0xFF185FA5), i, sea + wave, cell, h)
        px(Color(0xFF85B7EB), i, sea + wave, cell, dot)
        i += cell
    }
    px(Color(0xFF0C447C), 0f, sea + (h - sea) * 0.55f, w, h)
    repeat(9) { n ->
        val ry = sea + (h - sea) * (0.12f + n * 0.09f)
        val len = cell * (4 + (n * 37) % 5)
        px(Color(0xFFFAEEDA), mx + cell * 3 - len / 2 + sin(t * 0.8f + n) * cell, ry, len, dot, 0.35f)
        px(Color(0xFF85B7EB), (n * 0.17f * w + t * cell * 0.5f) % (w + cell * 8) - cell * 8, ry + cell, cell * 6, dot, 0.3f)
    }
    ripples.forEach { r ->
        val a = (now - r.born) / 1_600f
        if (a in 0f..1f) px(Color(0xFFB5D4F4), r.x * w - cell * (1 + a * 4), r.y * h, cell * (2 + a * 8), dot, 1f - a)
    }
}
