/* AEmulator 1998 Edition, 2026-12-14: the 1998 desktop look - grey bevelled windows, navy title bars, a teal desktop and a
 * taskbar. A generic late-90s desktop style, drawn in Compose; no third-party artwork. GPL-3.0; see LICENSE and NOTICE.md. */
package app.aemu.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Shapes
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/** The 1998 palette. */
object Retro {
    val Silver = Color(0xFFC0C0C0)
    val Light = Color(0xFFDFDFDF)
    val White = Color(0xFFFFFFFF)
    val Shadow = Color(0xFF808080)
    val Dark = Color(0xFF000000)
    val Navy = Color(0xFF000080)
    val TitleEnd = Color(0xFF1084D0)
    val Desktop = Color(0xFF008080)
    val Tooltip = Color(0xFFFFFFE1)
}

/** true while the app wears the 1998 look; screens use it to swap in their 1998 chrome. */
val LocalRetro98 = staticCompositionLocalOf { false }

internal fun retroScheme(): ColorScheme = lightColorScheme(
    primary = Retro.Navy, onPrimary = Retro.White,
    primaryContainer = Retro.Navy, onPrimaryContainer = Retro.White,
    inversePrimary = Retro.TitleEnd,
    secondary = Retro.Shadow, onSecondary = Retro.White,
    secondaryContainer = Retro.Light, onSecondaryContainer = Retro.Dark,
    tertiary = Retro.Desktop, onTertiary = Retro.White,
    tertiaryContainer = Retro.Light, onTertiaryContainer = Retro.Dark,
    background = Retro.Silver, onBackground = Retro.Dark,
    surface = Retro.Silver, onSurface = Retro.Dark,
    surfaceVariant = Retro.Light, onSurfaceVariant = Color(0xFF404040),
    surfaceTint = Color.Transparent,
    surfaceBright = Retro.Light, surfaceDim = Retro.Shadow,
    surfaceContainerLowest = Retro.White, surfaceContainerLow = Retro.Light,
    surfaceContainer = Retro.Silver, surfaceContainerHigh = Retro.Silver, surfaceContainerHighest = Retro.Light,
    inverseSurface = Retro.Tooltip, inverseOnSurface = Retro.Dark,
    outline = Retro.Shadow, outlineVariant = Color(0xFFA0A0A0),
    error = Color(0xFFC00000), onError = Retro.White,
    errorContainer = Color(0xFFFFDADA), onErrorContainer = Color(0xFF600000),
    scrim = Color(0x99000000),
)

/** 1998 windows had square corners everywhere. */
private val Square = androidx.compose.foundation.shape.RoundedCornerShape(0.dp)
internal val RetroShapes = Shapes(
    extraSmall = Square, small = Square, medium = Square,
    large = Square, extraLarge = Square,
)

/** Small, plain sans-serif text with no letter spacing, like the system font of the era. */
internal val RetroType: Typography = Typography().let { b ->
    fun TextStyle.r(size: Int, bold: Boolean = false) =
        copy(fontFamily = FontFamily.SansSerif, fontSize = size.sp, lineHeight = (size + 4).sp, letterSpacing = 0.sp,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal)
    b.copy(
        displayLarge = b.displayLarge.r(40, true), displayMedium = b.displayMedium.r(34, true), displaySmall = b.displaySmall.r(28, true),
        headlineLarge = b.headlineLarge.r(24, true), headlineMedium = b.headlineMedium.r(22, true), headlineSmall = b.headlineSmall.r(19, true),
        titleLarge = b.titleLarge.r(17, true), titleMedium = b.titleMedium.r(15, true), titleSmall = b.titleSmall.r(13, true),
        bodyLarge = b.bodyLarge.r(15), bodyMedium = b.bodyMedium.r(13), bodySmall = b.bodySmall.r(12),
        labelLarge = b.labelLarge.r(14), labelMedium = b.labelMedium.r(12), labelSmall = b.labelSmall.r(11),
    )
}

/** The two-tone 3D edge of every 1998 control: [raised] for buttons and windows, sunken for fields and screens. */
fun Modifier.bevel(raised: Boolean = true, window: Boolean = false): Modifier = drawBehind {
    val w = 1.dp.toPx().coerceAtLeast(1.5f)
    val outerTL: Color; val outerBR: Color; val innerTL: Color; val innerBR: Color
    if (raised) {
        outerTL = if (window) Retro.Light else Retro.White; outerBR = Retro.Dark
        innerTL = if (window) Retro.White else Retro.Light; innerBR = Retro.Shadow
    } else {
        outerTL = Retro.Shadow; outerBR = Retro.White; innerTL = Retro.Dark; innerBR = Retro.Light
    }
    edge(0f, w, outerTL, outerBR)
    edge(w, w, innerTL, innerBR)
}

private fun DrawScope.edge(inset: Float, w: Float, tl: Color, br: Color) {
    val W = size.width - 2 * inset; val H = size.height - 2 * inset
    if (W <= 0 || H <= 0) return
    drawRect(br, Offset(inset, inset + H - w), Size(W, w))          // bottom
    drawRect(br, Offset(inset + W - w, inset), Size(w, H))          // right
    drawRect(tl, Offset(inset, inset), Size(W - w, w))              // top
    drawRect(tl, Offset(inset, inset), Size(w, H - w))              // left
}

/** A push button: grey and raised, sunken while it is held. */
@Composable
fun RetroButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
                content: @Composable RowScope.() -> Unit) {
    val src = remember { MutableInteractionSource() }
    val down by src.collectIsPressedAsState()
    Row(
        modifier
            .defaultMinSize(minHeight = 32.dp)
            .background(Retro.Silver)
            .bevel(raised = !down)
            .clickable(interactionSource = src, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp)
            .offset(if (down) 1.dp else 0.dp, if (down) 1.dp else 0.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides if (enabled) Retro.Dark else Retro.Shadow) { content() }
    }
}

/** One of the little square buttons at the right end of a title bar. */
@Composable
fun RetroCaptionButton(glyph: String, description: String, onClick: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    val down by src.collectIsPressedAsState()
    Box(
        Modifier.size(width = 26.dp, height = 22.dp).background(Retro.Silver).bevel(raised = !down)
            .clickable(interactionSource = src, indication = null, role = Role.Button, onClickLabel = description, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(glyph, color = Retro.Dark, fontSize = 13.sp, lineHeight = 13.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.offset(if (down) 1.dp else 0.dp, if (down) 1.dp else 0.dp))
    }
}

/** The navy-to-blue title bar of a window. */
@Composable
fun RetroTitleBar(title: String, modifier: Modifier = Modifier, active: Boolean = true,
                  icon: (@Composable () -> Unit)? = null, buttons: @Composable RowScope.() -> Unit = {}) {
    val colors = if (active) listOf(Retro.Navy, Retro.TitleEnd) else listOf(Retro.Shadow, Color(0xFFB5B5B5))
    Row(
        modifier.fillMaxWidth().background(Brush.horizontalGradient(colors)).padding(horizontal = 4.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        if (icon != null) { icon(); Spacer(Modifier.width(2.dp)) }
        Text(title, color = Retro.White, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1,
            overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        buttons()
    }
}

/** A window: raised grey frame, a title bar, then the content. */
@Composable
fun RetroWindow(title: String, modifier: Modifier = Modifier, active: Boolean = true,
                icon: (@Composable () -> Unit)? = null, buttons: @Composable RowScope.() -> Unit = {},
                content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.background(Retro.Silver).bevel(window = true).padding(4.dp)) {
        RetroTitleBar(title, active = active, icon = icon, buttons = buttons)
        CompositionLocalProvider(LocalContentColor provides Retro.Dark) { content() }
    }
}

/** A menu-bar word ("Catalog", "Help"...): flat until pressed, like the menus of the era. */
@Composable
fun RetroMenuItem(label: String, onClick: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    val down by src.collectIsPressedAsState()
    Box(
        Modifier.then(if (down) Modifier.bevel(raised = false) else Modifier)
            .clickable(interactionSource = src, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) { Text(label, color = Retro.Dark, fontSize = 14.sp) }
}

/** The app's main window frame at the top of the screen: title bar plus a menu bar. */
@Composable
fun RetroAppHeader(title: String, menu: (@Composable RowScope.() -> Unit)?, buttons: @Composable RowScope.() -> Unit = {}) {
    Column(Modifier.fillMaxWidth().background(Retro.Silver).statusBarsPadding().padding(start = 3.dp, end = 3.dp, top = 3.dp)) {
        RetroTitleBar(title, icon = { RetroLogo(16) }, buttons = buttons)
        if (menu != null) Row(Modifier.fillMaxWidth().padding(vertical = 1.dp), verticalAlignment = Alignment.CenterVertically) { menu() }
        else Spacer(Modifier.height(3.dp))
        Box(Modifier.fillMaxWidth().height(2.dp).bevel(raised = false))
    }
}

/** A tiny logo: a grey box with a teal screen, so the title bar has an icon. */
@Composable
fun RetroLogo(sizeDp: Int) {
    Box(Modifier.size(sizeDp.dp).background(Retro.Silver).bevel(), contentAlignment = Alignment.Center) {
        Box(Modifier.size((sizeDp * 0.55f).dp, (sizeDp * 0.45f).dp).background(Retro.Desktop))
    }
}

/** The bar along the bottom: a start button that opens [onStart]'s menu, and a clock in a sunken tray. */
@Composable
fun RetroTaskbar(startLabel: String, onStart: () -> Unit, startMenu: @Composable () -> Unit = {},
                 middle: @Composable RowScope.() -> Unit = {}) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { now = System.currentTimeMillis(); delay(15_000) } }
    val clock = remember(now) {
        java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(java.util.Date(now))
    }
    Column(Modifier.fillMaxWidth().background(Retro.Silver)) {
        Box(Modifier.fillMaxWidth().height(1.5.dp).background(Retro.Light))
        Box(Modifier.fillMaxWidth().height(1.5.dp).background(Retro.White))
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box {
                RetroButton(onClick = onStart) {
                    RetroLogo(18)
                    Spacer(Modifier.width(6.dp))
                    Text(startLabel, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
                startMenu()
            }
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) { middle() }
            RetroMia()
            RetroOtter()
            Box(Modifier.bevel(raised = false).padding(horizontal = 10.dp, vertical = 6.dp)) {
                Text(clock, color = Retro.Dark, fontSize = 13.sp)
            }
        }
    }
}
