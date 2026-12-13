package app.ntv.player.core.data

import android.net.Uri
import android.os.Handler
import android.os.Looper
import app.ntv.player.core.model.PlaylistConfig
import java.io.InputStreamReader
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.util.concurrent.atomic.AtomicBoolean

class PlaylistReceiver(private val onConfig: (PlaylistConfig) -> Unit) {
    private var server: ServerSocket? = null
    private val running = AtomicBoolean(false)
    private val main = Handler(Looper.getMainLooper())

    val url: String?
        get() = server?.let { s -> lanIp()?.let { "http://$it:${s.localPort}/" } }

    fun start(): String? {
        if (running.get()) return url
        val s = (8899..8909).firstNotNullOfOrNull { port ->
            runCatching { ServerSocket(port, 8, InetAddress.getByName("0.0.0.0")) }.getOrNull()
        } ?: return null
        server = s
        running.set(true)
        Thread {
            while (running.get()) {
                val sock = runCatching { s.accept() }.getOrNull() ?: break
                runCatching { handle(sock) }
                runCatching { sock.close() }
            }
        }.apply { isDaemon = true }.start()
        return url
    }

    fun stop() {
        running.set(false)
        runCatching { server?.close() }
        server = null
    }

    private fun handle(sock: Socket) {
        val reader = InputStreamReader(sock.getInputStream(), Charsets.UTF_8).buffered()
        val requestLine = reader.readLine() ?: return
        val parts = requestLine.split(" ")
        if (parts.size < 2) return
        val method = parts[0]
        val path = parts[1].substringBefore('?')
        var length = 0
        while (true) {
            val line = reader.readLine() ?: break
            if (line.isEmpty()) break
            if (line.startsWith("Content-Length:", true)) length = line.substringAfter(':').trim().toIntOrNull() ?: 0
        }
        val body = if (length > 0) {
            val buf = CharArray(length)
            var off = 0
            while (off < length) {
                val n = reader.read(buf, off, length - off)
                if (n < 0) break
                off += n
            }
            String(buf, 0, off)
        } else ""
        val out = sock.getOutputStream()
        when {
            method == "GET" && path == "/" -> respond(out, 200, formPage(null))
            method == "POST" && path == "/send" -> {
                val config = configOf(parseForm(body))
                if (config == null) {
                    respond(out, 200, formPage("Preencha o link da lista ou servidor, usuário e senha."))
                } else {
                    main.post { onConfig(config) }
                    respond(out, 200, donePage())
                }
            }
            else -> respond(out, 404, "<html><body>404</body></html>")
        }
        out.flush()
    }

    private fun respond(out: java.io.OutputStream, code: Int, html: String) {
        val bytes = html.toByteArray(Charsets.UTF_8)
        val status = if (code == 200) "OK" else "Not Found"
        out.write(
            ("HTTP/1.1 $code $status\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n")
                .toByteArray(Charsets.UTF_8),
        )
        out.write(bytes)
    }

    private fun parseForm(body: String): Map<String, String> =
        body.split("&").mapNotNull { kv ->
            val i = kv.indexOf('=')
            if (i < 0) null else URLDecoder.decode(kv.substring(0, i), "UTF-8") to URLDecoder.decode(kv.substring(i + 1), "UTF-8")
        }.toMap()

    private fun configOf(form: Map<String, String>): PlaylistConfig? {
        val server = form["server"].orEmpty().trim()
        val user = form["username"].orEmpty().trim()
        val pass = form["password"].orEmpty().trim()
        val link = form["url"].orEmpty().trim()
        if (server.isNotBlank() && user.isNotBlank() && pass.isNotBlank()) {
            return PlaylistConfig.Xtream("Lista do celular", server, user, pass)
        }
        if (link.isNotBlank()) {
            val uri = runCatching { Uri.parse(link) }.getOrNull()
            val qUser = uri?.getQueryParameter("username")
            val qPass = uri?.getQueryParameter("password")
            if (qUser != null && qPass != null) {
                val base = link.substringBefore("/player_api.php").substringBefore("/get.php").substringBefore("/xmltv.php").trimEnd('/')
                return PlaylistConfig.Xtream("Lista do celular", base, qUser, qPass)
            }
            if (link.startsWith("http://") || link.startsWith("https://")) {
                return PlaylistConfig.M3u("Lista do celular", link, null)
            }
        }
        return null
    }

    private fun lanIp(): String? {
        val ifaces = runCatching { NetworkInterface.getNetworkInterfaces() }.getOrNull() ?: return null
        for (iface in ifaces.toList()) {
            if (!iface.isUp || iface.isLoopback) continue
            for (addr in iface.inetAddresses.toList()) {
                if (addr is Inet4Address && addr.isSiteLocalAddress) return addr.hostAddress
            }
        }
        return runCatching {
            DatagramSocket().use { d ->
                d.connect(InetAddress.getByName("8.8.8.8"), 53)
                d.localAddress.hostAddress
            }
        }.getOrNull()
    }

    private fun page(title: String, body: String): String = """
<!doctype html><html lang="pt-BR"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>NTV · $title</title><style>
body{margin:0;background:#0B0A0C;color:#F7F4F5;font-family:system-ui,sans-serif;display:flex;justify-content:center}
main{width:100%;max-width:420px;padding:28px 20px}
h1{color:#D31F26;font-size:28px;margin:0 0 4px}
p{color:#B3ACAF;font-size:14px;line-height:1.5}
label{display:block;margin:14px 0 4px;font-size:13px;color:#B3ACAF}
input{width:100%;box-sizing:border-box;padding:12px;border-radius:10px;border:1px solid #322E33;background:#151316;color:#F7F4F5;font-size:15px}
button{width:100%;margin-top:20px;padding:14px;border:0;border-radius:12px;background:#D31F26;color:#fff;font-size:16px;font-weight:700}
.err{color:#FF4D6D;font-size:13px;margin-top:12px}
.ou{margin:18px 0 0;font-size:12px;letter-spacing:1px;text-transform:uppercase}
</style></head><body><main>$body</main></body></html>
""".trimIndent()

    private fun formPage(error: String?): String = page(
        "Enviar lista",
        """
<h1>NTV</h1><p>Envie a lista do celular para esta TV.</p>
<form method="post" action="/send">
<label>Link da lista (M3U ou link Xtream completo)</label>
<input name="url" type="text" inputmode="url" placeholder="http://...">
<p class="ou">ou Xtream manual</p>
<label>Servidor</label><input name="server" type="text" placeholder="http://dns.exemplo.com:80">
<label>Usuário</label><input name="username" type="text">
<label>Senha</label><input name="password" type="password">
<button>Enviar para a TV</button>
</form>
${if (error != null) "<p class=\"err\">$error</p>" else ""}
""".trimIndent(),
    )

    private fun donePage(): String = page(
        "Lista enviada",
        "<h1>NTV</h1><p>Lista recebida! A TV já está conectando.</p><p>Pode fechar esta página.</p>",
    )
}