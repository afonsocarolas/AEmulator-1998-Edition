/* AEmulator 1998 Edition, 2026-12-21: Browser - a 1998-style web browser window from the Start menu: Back, Forward, Home,
 * Reload, an address bar and the page. Typing words instead of an address searches for them. GPL-3.0; see LICENSE and NOTICE.md. */
package app.aemu.ui

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.aemu.R
import java.net.URLEncoder

private const val HOME = "https://duckduckgo.com/"

/** What the address bar holds, as a page to open: an address as it is (https:// added when missing), anything else as a search. */
internal fun browserTarget(input: String): String {
    val t = input.trim()
    if (t.isEmpty()) return HOME
    if (Regex("^[a-zA-Z][a-zA-Z0-9+.-]*://").containsMatchIn(t)) return t
    if (!t.contains(' ') && Regex("^[^/\\s]+\\.[a-zA-Z]{2,}(:\\d+)?(/.*)?$").matches(t)) return "https://$t"
    return "https://duckduckgo.com/?q=" + URLEncoder.encode(t, "UTF-8")
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun RetroBrowser(onClose: () -> Unit) {
    val ctx = LocalContext.current
    val focus = LocalFocusManager.current
    var address by remember { mutableStateOf(HOME) }
    var progress by remember { mutableIntStateOf(0) }
    var canBack by remember { mutableStateOf(false) }
    var canForward by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    val web = remember {
        WebView(ctx).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.loadWithOverviewMode = true
            settings.useWideViewPort = true
            settings.builtInZoomControls = true
            settings.displayZoomControls = false
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                    val s = request.url.scheme ?: return true
                    return s != "http" && s != "https" // links to apps (intent:, market:, mailto:...) are not followed
                }
                override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) { address = url }
                override fun doUpdateVisitedHistory(view: WebView, url: String, isReload: Boolean) {
                    address = url; canBack = view.canGoBack(); canForward = view.canGoForward()
                }
            }
            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView, newProgress: Int) { progress = newProgress }
                override fun onReceivedTitle(view: WebView, t: String?) { title = t ?: "" }
            }
            loadUrl(HOME)
        }
    }
    DisposableEffect(Unit) { onDispose { web.stopLoading(); web.destroy() } }
    fun go() { focus.clearFocus(); web.loadUrl(browserTarget(address)) }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        BackHandler { if (web.canGoBack()) web.goBack() else onClose() }
        Box(Modifier.fillMaxSize().background(Retro.Desktop).statusBarsPadding().navigationBarsPadding().padding(6.dp)) {
            RetroWindow(
                title = if (title.isBlank()) stringResource(R.string.browser) else "$title - ${stringResource(R.string.browser)}",
                modifier = Modifier.fillMaxSize(),
                icon = { RetroLogo(16) },
                buttons = { RetroCaptionButton("×", stringResource(R.string.browser_close), onClose) },
            ) {
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    RetroButton(onClick = { web.goBack() }, enabled = canBack) { Text("◀", fontSize = 14.sp) }
                    RetroButton(onClick = { web.goForward() }, enabled = canForward) { Text("▶", fontSize = 14.sp) }
                    RetroButton(onClick = { web.reload() }) { Text("⟳", fontSize = 14.sp) }
                    RetroButton(onClick = { address = HOME; web.loadUrl(HOME) }) { Text(stringResource(R.string.browser_home), fontSize = 13.sp) }
                }
                Row(Modifier.fillMaxWidth().padding(bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.browser_address), fontSize = 13.sp)
                    BasicTextField(
                        value = address, onValueChange = { address = it }, singleLine = true,
                        textStyle = TextStyle(color = Retro.Dark, fontSize = 15.sp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(onGo = { go() }),
                        modifier = Modifier.weight(1f).background(Retro.White).bevel(raised = false).padding(horizontal = 6.dp, vertical = 8.dp),
                    )
                    RetroButton(onClick = { go() }) { Text(stringResource(R.string.browser_go), fontSize = 13.sp) }
                }
                if (progress in 1..99) LinearProgressIndicator(progress = { progress / 100f }, color = Retro.Navy,
                    trackColor = Retro.Shadow, modifier = Modifier.fillMaxWidth().height(3.dp))
                Box(Modifier.fillMaxWidth().weight(1f).bevel(raised = false).padding(2.dp).background(Color.White)) {
                    AndroidView(factory = { web }, modifier = Modifier.fillMaxSize())
                }
            }
        }
    }
}
