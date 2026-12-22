/* AEmulator 1998 Edition, 2026-12-22: Mia, a brown tabby, naps on the taskbar next to the otter. Tap her and she wakes up,
 * looks at you with her green eyes and gives you a slow blink (a cat smile), then goes back to sleep. Drawn after the
 * real Mia, with her owner's permission. Original pixel art, drawn in Compose. GPL-3.0; see LICENSE and NOTICE.md.
 * Also here: the December snow on the desktop. */
package app.aemu.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.aemu.R
import kotlinx.coroutines.delay
import kotlin.math.floor
import kotlin.math.sin

private enum class MiaPose { Asleep, AsleepZ, Awake, SlowBlink }

private const val MIA_COLS = 20
private const val MIA_ROWS = 12

private val MiaAsleep = listOf(
    "....................",
    "....................",
    "....................",
    ".D...D..............",
    "DBD.DBD.............",
    "DBBDBBD.DDDDDDDD....",
    "DSBSBSBDBSBBSBBSDD..",
    "DBKKBKKDBSBBSBBSBBD.",
    "DBBPPBBDBBBBBBBBBBBD",
    ".DCCCCDBCCCCCCBBBSBD",
    "DBSBSBSBSBSDDDDDDDD.",
    ".DDDDDDDDDD.........",
)

private fun List<String>.miaWith(vararg rows: Pair<Int, String>): List<String> =
    toMutableList().also { out -> rows.forEach { (i, row) -> out[i] = row } }

private val MiaAsleepZ = MiaAsleep.miaWith(
    0 to "...............NNN..",
    1 to "................N...",
    2 to "...............NNN..",
)

private val MiaAwake = MiaAsleep.miaWith(
    7 to "DBEKBEKDBSBBSBBSBBD.",
)

/** Half-closed eyes: the slow blink. */
private val MiaSlowBlink = MiaAsleep.miaWith(
    7 to "DBEEBEEDBSBBSBBSBBD.",
)

private fun miaColor(c: Char): Color? = when (c) {
    'D' -> Color(0xFF2E251B)   // outline
    'B' -> Color(0xFF7D6B52)   // tabby fur
    'S' -> Color(0xFF3B3023)   // stripes
    'C' -> Color(0xFFC9B08C)   // light tummy and muzzle
    'P' -> Color(0xFFB07A68)   // pink nose
    'E' -> Color(0xFF9BB86A)   // green eyes
    'K' -> Retro.Dark          // closed eyes and pupils
    'N' -> Retro.Navy          // "z"
    else -> null
}

@Composable
fun RetroMia() {
    var taps by remember { mutableIntStateOf(0) }
    var pose by remember { mutableStateOf(MiaPose.Asleep) }
    LaunchedEffect(taps) {
        if (taps > 0) {
            pose = MiaPose.Awake; delay(1_600)
            pose = MiaPose.SlowBlink; delay(700)
            pose = MiaPose.Awake; delay(1_600)
        }
        while (true) {
            pose = MiaPose.Asleep; delay(1_600)
            pose = MiaPose.AsleepZ; delay(2_000)
        }
    }
    val name = stringResource(R.string.mia)
    Canvas(
        Modifier.size(40.dp, 32.dp)
            .clickable(remember { MutableInteractionSource() }, indication = null, role = Role.Button,
                onClickLabel = stringResource(R.string.mia_tap)) { taps++ }
            .semantics { contentDescription = name },
    ) {
        val art = when (pose) {
            MiaPose.Asleep -> MiaAsleep
            MiaPose.AsleepZ -> MiaAsleepZ
            MiaPose.Awake -> MiaAwake
            MiaPose.SlowBlink -> MiaSlowBlink
        }
        val cell = floor(minOf(size.width / MIA_COLS, size.height / MIA_ROWS)).coerceAtLeast(1f)
        val left = floor((size.width - cell * MIA_COLS) / 2)
        val top = floor(size.height - cell * MIA_ROWS)
        art.forEachIndexed { y, row ->
            row.forEachIndexed { x, c ->
                miaColor(c)?.let { drawRect(it, Offset(left + x * cell, top + y * cell), Size(cell, cell)) }
            }
        }
    }
}

/** True in December: snow on the desktop and a Santa hat on the otter. */
val isDecember: Boolean get() = java.util.Calendar.getInstance().get(java.util.Calendar.MONTH) == java.util.Calendar.DECEMBER

private class Flake(var x: Float, var y: Float, val r: Float, val speed: Float, val phase: Float)

/** Gentle pixel snow over the desktop, drawn behind the firmware cards. Takes no touches. */
@Composable
fun RetroSnow(modifier: Modifier) {
    val flakes = remember {
        val rnd = java.util.Random(1998)
        List(46) { Flake(rnd.nextFloat(), rnd.nextFloat(), 1.5f + rnd.nextFloat() * 1.5f, 0.018f + rnd.nextFloat() * 0.03f, rnd.nextFloat() * 6f) }
    }
    var tick by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        var last = 0L
        while (true) withFrameMillis { now ->
            val dt = if (last == 0L) 0f else ((now - last).coerceAtMost(100)) / 1000f
            last = now
            flakes.forEach { f ->
                f.y += f.speed * dt
                if (f.y > 1.02f) { f.y = -0.02f; f.x = (f.x + 0.37f) % 1f }
            }
            tick = now
        }
    }
    Canvas(modifier) {
        val t = tick / 1000f
        val px = 1.dp.toPx()
        flakes.forEach { f ->
            val s = floor(f.r * px).coerceAtLeast(2f)
            val x = floor((f.x * size.width + sin(t * 0.6f + f.phase) * 6f * px))
            val y = floor(f.y * size.height)
            drawRect(Color(0xDDFFFFFF), Offset(x, y), Size(s, s))
        }
    }
}
