/* AEmulator 1998 Edition, 2026-12-17: the taskbar otter. He sits next to the clock, blinks, naps when nobody is around, and
 * holds up his favourite rock when tapped. Original pixel art, drawn in Compose. GPL-3.0; see LICENSE and NOTICE.md. */
package app.aemu.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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

private enum class OtterPose { Awake, Blink, Rock, Asleep, AsleepZ }

private const val COLS = 19
private const val ROWS = 16

private val Awake = listOf(
    "...DD......DD......",
    "..DBBDDDDDDBBD.....",
    "..DBBBBBBBBBBD.....",
    "..DBBBBBBBBBBD.....",
    "..DBKBBBBBBKBD.....",
    "..DBKBCCCCBKBD.....",
    "..DBBCCKKCCBBD.....",
    "..DBCCCCCCCCBD.....",
    "...DCCCCCCCCD......",
    "...DBDCCCCDBD......",
    "..DBBCCCCCCBBD.....",
    "..DBBCCCCCCBBD.....",
    "..DBBCCCCCCBBDD....",
    "..DBBCCCCCCBBDBD...",
    "..DBBBCCCCBBBDBD...",
    "...DDDDDDDDDDDD....",
)

private fun List<String>.with(vararg rows: Pair<Int, String>): List<String> =
    toMutableList().also { out -> rows.forEach { (i, row) -> out[i] = row } }

private val Blink = Awake.with(
    4 to "..DBBBBBBBBBBD.....",
    5 to "..DKKBCCCCBKKD.....",
)

private val Rock = Awake.with(
    9 to "...DBDRRRRDBD......",
    10 to "..DBBRWWRRRBBD.....",
    11 to "..DBDRWRRRRDBD.....",
    12 to "..DBBDRRRRDBBDD....",
)

private val AsleepZ = Blink.with(
    0 to "...DD......DD..NNN.",
    1 to "..DBBDDDDDDBBD...N.",
    2 to "..DBBBBBBBBBBD..N..",
    3 to "..DBBBBBBBBBBD.N...",
    4 to "..DBBBBBBBBBBD.NNN.",
)

/** 2026-12-18: on a VR headset (a Meta Quest) the otter wears one too. Its lenses glow while he is awake and go dark when he
 *  blinks or naps. Only the head columns are swapped, so the "z" of [AsleepZ] stays. */
private val Headset = listOf(
    2 to "..DBDDDDDDDDBD",
    3 to "..SGGGGGGGGGGS",
    4 to "..SGLLGGGGLLGS",
    5 to "..DBDDDDDDDDBD",
)

private fun List<String>.inHeadset(lit: Boolean): List<String> = toMutableList().also { out ->
    Headset.forEach { (i, head) -> out[i] = (if (lit) head else head.replace('L', 'K')) + out[i].substring(head.length) }
}

/** 2026-12-22: in December the otter wears a Santa hat (rows 0-2 of the head; a headset, if any, goes over the brim). */
private val SantaHat = listOf(
    0 to "...XXXXXXXXXHH",
    1 to "..XXXXXXXXXXX.",
    2 to "..HHHHHHHHHHHH",
)

private fun List<String>.inSantaHat(): List<String> = toMutableList().also { out ->
    SantaHat.forEach { (i, head) -> out[i] = head + out[i].substring(head.length) }
}

/** True on a Meta Quest (Horizon OS calls itself "Oculus"). */
private val onVrHeadset: Boolean =
    android.os.Build.MANUFACTURER.equals("Oculus", ignoreCase = true) || android.os.Build.MANUFACTURER.equals("Meta", ignoreCase = true)

private fun colorOf(c: Char): Color? = when (c) {
    'G' -> Color(0xFFF4F4F4)   // headset
    'X' -> Color(0xFFC8102E)   // Santa hat
    'H' -> Color(0xFFF7F7F7)   // its white fur and pom-pom
    'S' -> Color(0xFF3A3A3A)   // headset strap
    'L' -> Retro.Desktop       // glowing lenses
    'D' -> Color(0xFF4A2E1A)   // outline
    'B' -> Color(0xFF8B5A34)   // fur
    'C' -> Color(0xFFEBD3AC)   // face and belly
    'K' -> Retro.Dark          // eyes and nose
    'R' -> Retro.Shadow        // the rock
    'W' -> Retro.Light         // light on the rock
    'N' -> Retro.Navy          // "z"
    else -> null
}

/** The otter. Tap him to wake him up and see his rock; left alone, he dozes off after a while. */
@Composable
fun RetroOtter() {
    var taps by remember { mutableIntStateOf(0) }
    var pose by remember { mutableStateOf(OtterPose.Awake) }
    LaunchedEffect(taps) {
        if (taps > 0) { pose = OtterPose.Rock; delay(3_000) }
        repeat(6) {
            pose = OtterPose.Awake; delay(3_200)
            pose = OtterPose.Blink; delay(180)
        }
        while (true) {
            pose = OtterPose.Asleep; delay(1_400)
            pose = OtterPose.AsleepZ; delay(1_800)
        }
    }
    val name = stringResource(R.string.otter)
    Canvas(
        Modifier.size(38.dp, 32.dp)
            .clickable(remember { MutableInteractionSource() }, indication = null, role = Role.Button,
                onClickLabel = stringResource(R.string.otter_tap)) { taps++ }
            .semantics { contentDescription = name },
    ) {
        val art = when (pose) {
            OtterPose.Awake -> Awake
            OtterPose.Blink, OtterPose.Asleep -> Blink
            OtterPose.Rock -> Rock
            OtterPose.AsleepZ -> AsleepZ
        }.let { if (isDecember) it.inSantaHat() else it }.let { if (onVrHeadset) it.inHeadset(lit = pose == OtterPose.Awake || pose == OtterPose.Rock) else it }
        // whole-pixel squares, so no gaps show between them
        val cell = floor(minOf(size.width / COLS, size.height / ROWS)).coerceAtLeast(1f)
        val left = floor((size.width - cell * COLS) / 2)
        val top = floor(size.height - cell * ROWS)
        art.forEachIndexed { y, row ->
            row.forEachIndexed { x, c ->
                colorOf(c)?.let { drawRect(it, Offset(left + x * cell, top + y * cell), Size(cell, cell)) }
            }
        }
    }
}
