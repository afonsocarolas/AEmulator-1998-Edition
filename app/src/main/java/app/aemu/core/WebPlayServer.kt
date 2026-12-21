/* AEmulator 1998 Edition, 2026-12-21: Play in browser - the guest's screen and touch in any web browser on the same Wi-Fi
 * (an iPhone's Safari, a laptop, another phone). GPL-3.0; see LICENSE and NOTICE.md. */
package app.aemu.core

import android.graphics.Bitmap
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.net.ServerSocket
import java.net.Socket

/**
 * A tiny web server: the page at /<key>/ shows the screen and sends the finger back.
 *
 * - /<key>/frame.jpg  the current frame as a JPEG (the page asks for the next one as soon as one has arrived)
 * - /<key>/t?e=d|m|u&x=&y=  finger down / move / up, x and y in 0..10000 of the screen's width and height
 * - /<key>/k?k=back|home  a key press
 *
 * Every address carries [key], a random word made for each session, so only someone who was shown the link can use it.
 */
class WebPlayServer(
    val port: Int,
    val key: String,
    private val width: Int,
    private val height: Int,
    private val name: String,
    private val frames: VncServer.FrameSource,
    private val input: InputService,
    private val log: (String) -> Unit,
) {
    @Volatile private var server: ServerSocket? = null
    private val grabLock = Any()
    private val px = IntArray(width * height)
    private var lastJpeg: ByteArray? = null
    private var lastAt = 0L
    private var fingerDown = false

    val running: Boolean get() = server != null

    fun start(): Boolean {
        if (server != null) return true
        return runCatching {
            val s = ServerSocket(port, 16)
            server = s
            Thread({ accept(s) }, "webplay-accept").apply { isDaemon = true }.start()
            log("webplay: listening on port $port")
        }.onFailure { log("webplay: cannot listen on port $port: ${it.message}") }.isSuccess
    }

    fun stop() {
        val s = server ?: return
        server = null
        runCatching { s.close() }
        if (fingerDown) { fingerDown = false; runCatching { input.touch(emptyList()) } }
        log("webplay: stopped")
    }

    private fun accept(s: ServerSocket) {
        while (server === s) {
            val c = runCatching { s.accept() }.getOrNull() ?: break
            Thread({
                runCatching { serve(c) }
                runCatching { c.close() }
            }, "webplay-client").apply { isDaemon = true }.start()
        }
    }

    private fun serve(c: Socket) {
        c.tcpNoDelay = true
        c.soTimeout = 15_000
        val inp = c.getInputStream().buffered()
        val out = c.getOutputStream().buffered(1 shl 16)
        while (server != null) {
            val line = readLine(inp) ?: return
            val parts = line.split(' ')
            var keepAlive = parts.getOrNull(2) == "HTTP/1.1"
            while (true) {
                val h = readLine(inp) ?: return
                if (h.isEmpty()) break
                val lower = h.lowercase()
                if (lower.startsWith("connection:")) keepAlive = !lower.contains("close")
            }
            if (parts.size < 2 || parts[0] != "GET") { reply(out, 405, "text/plain", "only GET".toByteArray(), false); return }
            handle(parts[1], out, keepAlive)
            out.flush()
            if (!keepAlive) return
        }
    }

    private fun handle(target: String, out: OutputStream, keepAlive: Boolean) {
        val path = target.substringBefore('?')
        val query = target.substringAfter('?', "").split('&').mapNotNull {
            val k = it.substringBefore('='); if (k.isEmpty()) null else k to java.net.URLDecoder.decode(it.substringAfter('=', ""), "UTF-8")
        }.toMap()
        val prefix = "/$key/"
        if (path == "/$key") { redirect(out, prefix, keepAlive); return }
        if (!path.startsWith(prefix)) { reply(out, 404, "text/plain", "not found".toByteArray(), keepAlive); return }
        when (path.removePrefix(prefix)) {
            "" -> reply(out, 200, "text/html; charset=utf-8", page().toByteArray(), keepAlive)
            "frame.jpg" -> {
                val jpeg = frame()
                if (jpeg == null) reply(out, 503, "text/plain", "no frame yet".toByteArray(), keepAlive)
                else reply(out, 200, "image/jpeg", jpeg, keepAlive)
            }
            "t" -> {
                val x = ((query["x"]?.toIntOrNull() ?: 0).coerceIn(0, 10000) * (width - 1L) / 10000).toInt()
                val y = ((query["y"]?.toIntOrNull() ?: 0).coerceIn(0, 10000) * (height - 1L) / 10000).toInt()
                when (query["e"]) {
                    "d", "m" -> { fingerDown = true; input.touch(listOf(InputService.P(0, x, y))) }
                    "u" -> { fingerDown = false; input.touch(emptyList()) }
                }
                reply(out, 204, "text/plain", ByteArray(0), keepAlive)
            }
            "k" -> {
                when (query["k"]) {
                    "back" -> input.press(InputService.KEY_BACK)
                    "home" -> Thread { input.home(true); Thread.sleep(80); input.home(false) }.start()
                }
                reply(out, 204, "text/plain", ByteArray(0), keepAlive)
            }
            else -> reply(out, 404, "text/plain", "not found".toByteArray(), keepAlive)
        }
    }

    /** The current frame as a JPEG, at most 720 pixels on its long side; one encode serves every request in the same 40 ms. */
    private fun frame(): ByteArray? = synchronized(grabLock) {
        val now = System.currentTimeMillis()
        lastJpeg?.let { if (now - lastAt < 40) return it }
        if (!frames.grab(px)) return lastJpeg
        val full = Bitmap.createBitmap(px, width, height, Bitmap.Config.ARGB_8888)
        val scale = minOf(1f, 720f / maxOf(width, height))
        val bmp = if (scale < 1f) Bitmap.createScaledBitmap(full, (width * scale).toInt().coerceAtLeast(1), (height * scale).toInt().coerceAtLeast(1), true) else full
        val bos = ByteArrayOutputStream(64 * 1024)
        bmp.compress(Bitmap.CompressFormat.JPEG, 70, bos)
        if (bmp !== full) bmp.recycle()
        full.recycle()
        lastJpeg = bos.toByteArray(); lastAt = now
        lastJpeg
    }

    private fun readLine(inp: java.io.InputStream): String? {
        val sb = StringBuilder()
        while (true) {
            val b = inp.read()
            if (b < 0) return if (sb.isEmpty()) null else sb.toString()
            if (b == '\n'.code) return sb.toString().trimEnd('\r')
            if (sb.length > 8192) return null
            sb.append(b.toChar())
        }
    }

    private fun reply(out: OutputStream, code: Int, type: String, body: ByteArray, keepAlive: Boolean) {
        val status = when (code) { 200 -> "OK"; 204 -> "No Content"; 302 -> "Found"; 404 -> "Not Found"; 405 -> "Method Not Allowed"; else -> "Service Unavailable" }
        val head = "HTTP/1.1 $code $status\r\nContent-Type: $type\r\nContent-Length: ${body.size}\r\n" +
            "Cache-Control: no-store\r\nConnection: ${if (keepAlive) "keep-alive" else "close"}\r\n\r\n"
        out.write(head.toByteArray()); out.write(body)
    }

    private fun redirect(out: OutputStream, to: String, keepAlive: Boolean) {
        val head = "HTTP/1.1 302 Found\r\nLocation: $to\r\nContent-Length: 0\r\nConnection: ${if (keepAlive) "keep-alive" else "close"}\r\n\r\n"
        out.write(head.toByteArray())
    }

    private fun page(): String {
        val title = name.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
        return """<!DOCTYPE html>
<html lang="en"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no">
<meta name="apple-mobile-web-app-capable" content="yes">
<title>$title - AEmulator 1998</title>
<style>
*{box-sizing:border-box}
html,body{margin:0;height:100%;background:#009977;font:14px Tahoma,Verdana,sans-serif;overscroll-behavior:none;-webkit-user-select:none;user-select:none;-webkit-touch-callout:none}
.win{position:fixed;inset:6px;display:flex;flex-direction:column;background:#c0c0c0;border:2px solid;border-color:#fff #000 #000 #fff;padding:3px}
.bar{background:linear-gradient(90deg,#000080,#1084d0);color:#fff;font-weight:bold;padding:4px 6px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}
.scr{flex:1;min-height:0;display:flex;align-items:center;justify-content:center;background:#000;margin:4px 0;border:2px solid;border-color:#808080 #fff #fff #808080}
img{max-width:100%;max-height:100%;touch-action:none;display:block}
.row{display:flex;gap:6px}
button{flex:1;min-height:44px;font:inherit;background:#c0c0c0;border:2px solid;border-color:#fff #000 #000 #fff;color:#000}
button:active{border-color:#000 #fff #fff #000}
.st{font-size:12px;padding:3px 4px 0}
</style></head><body>
<div class="win">
<div class="bar">$title - AEmulator 1998 Edition</div>
<div class="scr"><img id="s" alt="Phone screen"></div>
<div class="row"><button id="b">&#9664; Back</button><button id="h">&#9679; Home</button></div>
<div class="st" id="st">Connecting&hellip;</div>
</div>
<script>
{
const s=document.getElementById('s'),st=document.getElementById('st');
let n=0,fails=0;
function next(){s.src='frame.jpg?n='+(n++)}
s.onload=()=>{fails=0;st.textContent='Connected. Tap and swipe on the screen.';setTimeout(next,30)};
s.onerror=()=>{fails++;st.textContent=fails>3?'Waiting for the phone… (same Wi-Fi? Is Play in browser still on?)':'Loading…';setTimeout(next,fails>3?1000:200)};
next();
let q=Promise.resolve();
const send=u=>{q=q.then(()=>fetch(u,{cache:'no-store'}).catch(()=>{}))};
function pos(e){const r=s.getBoundingClientRect();
 return [Math.round(Math.min(1,Math.max(0,(e.clientX-r.left)/r.width))*10000),Math.round(Math.min(1,Math.max(0,(e.clientY-r.top)/r.height))*10000)]}
let down=false,lastMove=0;
s.addEventListener('pointerdown',e=>{e.preventDefault();s.setPointerCapture(e.pointerId);down=true;const[x,y]=pos(e);send('t?e=d&x='+x+'&y='+y)});
s.addEventListener('pointermove',e=>{if(!down)return;const t=performance.now();if(t-lastMove<30)return;lastMove=t;const[x,y]=pos(e);send('t?e=m&x='+x+'&y='+y)});
const up=e=>{if(!down)return;down=false;const[x,y]=pos(e);send('t?e=m&x='+x+'&y='+y);send('t?e=u')};
s.addEventListener('pointerup',up);s.addEventListener('pointercancel',up);
s.addEventListener('contextmenu',e=>e.preventDefault());
document.getElementById('b').onclick=()=>send('k?k=back');
document.getElementById('h').onclick=()=>send('k?k=home');
}
</script></body></html>"""
    }

    companion object {
        const val DEFAULT_PORT = 8098
        fun newKey(): String = (1..10).map { "abcdefghijkmnpqrstuvwxyz23456789".random() }.joinToString("")
    }
}
