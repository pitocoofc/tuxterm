package com.pitocoofc.tuxterm

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Tiny HTTP server bound only to 127.0.0.1:8080. It serves the visual
 * interface (assets/webui) and a small JSON API for the light distros
 * installed in the app: file browser, command runner and system info.
 */
object WebUiServer {
    const val PORT = 8080
    const val URL = "http://localhost:$PORT"

    @Volatile
    private var server: ServerSocket? = null

    @Volatile
    private var selectedDistro: String? = null

    @Volatile
    var lastError: String? = null
        private set

    val isRunning: Boolean
        get() = server?.let { !it.isClosed && it.isBound } ?: false

    fun start(ctx: Context, distroId: String?): Boolean {
        val app = ctx.applicationContext
        if (distroId != null) selectedDistro = distroId
        synchronized(this) {
            if (isRunning) return true
            lastError = null
            try {
                val socket = ServerSocket()
                socket.reuseAddress = true
                socket.bind(
                    InetSocketAddress(
                        InetAddress.getByAddress(byteArrayOf(127, 0, 0, 1)),
                        PORT
                    )
                )
                server = socket
                Thread({ acceptLoop(app, socket) }, "tuxterm-web").apply {
                    isDaemon = true
                    start()
                }
                return true
            } catch (e: Throwable) {
                lastError = e.message ?: e.javaClass.simpleName
                try {
                    server?.close()
                } catch (_: Throwable) {
                }
                server = null
                return false
            }
        }
    }

    fun stop() {
        synchronized(this) {
            try {
                server?.close()
            } catch (_: Throwable) {
            }
            server = null
        }
    }

    private fun acceptLoop(ctx: Context, socket: ServerSocket) {
        while (!socket.isClosed) {
            val client = try {
                socket.accept()
            } catch (_: Throwable) {
                break
            }
            Thread({ handle(ctx, client) }, "tuxterm-web-conn").apply {
                isDaemon = true
                start()
            }
        }
    }

    private fun handle(ctx: Context, socket: Socket) {
        try {
            socket.soTimeout = 10_000
            val input = BufferedInputStream(socket.getInputStream())
            val head = readHead(input) ?: return
            val lines = head.split("\r\n")
            if (lines.isEmpty()) return
            val parts = lines[0].split(" ")
            if (parts.size < 2) return
            val method = parts[0].uppercase(Locale.US)
            val target = parts[1]

            var contentLength = 0
            for (i in 1 until lines.size) {
                val line = lines[i]
                val idx = line.indexOf(':')
                if (idx > 0 && line.substring(0, idx).trim().equals("content-length", ignoreCase = true)) {
                    contentLength = line.substring(idx + 1).trim().toIntOrNull() ?: 0
                }
            }
            if (contentLength < 0 || contentLength > 65536) contentLength = 0
            val body = if (contentLength > 0) readBody(input, contentLength) else ""

            val qIdx = target.indexOf('?')
            val path = if (qIdx >= 0) target.substring(0, qIdx) else target
            val query = if (qIdx >= 0) parseQuery(target.substring(qIdx + 1)) else emptyMap()

            val out = socket.getOutputStream()
            when {
                method == "GET" && (path == "/" || path == "/index.html") ->
                    serveAsset(ctx, out, "webui/index.html", "text/html; charset=utf-8")
                method == "GET" && path == "/style.css" ->
                    serveAsset(ctx, out, "webui/style.css", "text/css; charset=utf-8")
                method == "GET" && path == "/app.js" ->
                    serveAsset(ctx, out, "webui/app.js", "application/javascript; charset=utf-8")
                method == "GET" && path == "/api/info" ->
                    sendJson(out, apiInfo(ctx))
                method == "POST" && path == "/api/select" -> {
                    val id = body.trim()
                    val d = DistroCatalog.byId(id)
                    if (d != null && d.light && RootfsManager.isInstalled(ctx, d)) {
                        selectedDistro = id
                    }
                    sendJson(out, apiInfo(ctx))
                }
                method == "GET" && path == "/api/files" ->
                    sendJson(out, apiFiles(ctx, query))
                method == "GET" && path == "/api/file" ->
                    sendJson(out, apiFile(ctx, query))
                method == "POST" && path == "/api/exec" ->
                    sendJson(out, apiExec(ctx, body))
                else -> sendText(out, 404, "Não encontrado")
            }
        } catch (_: Throwable) {
        } finally {
            try {
                socket.close()
            } catch (_: Throwable) {
            }
        }
    }

    private fun pickDistro(ctx: Context): Distro? {
        val selected = selectedDistro
        if (selected != null) {
            val d = DistroCatalog.byId(selected)
            if (d != null && d.light && RootfsManager.isInstalled(ctx, d)) return d
        }
        return DistroCatalog.all.firstOrNull { it.light && RootfsManager.isInstalled(ctx, it) }
    }

    private fun apiInfo(ctx: Context): JSONObject {
        val installedLight = DistroCatalog.all.filter { it.light && RootfsManager.isInstalled(ctx, it) }
        val active = pickDistro(ctx)
        val root = RootCheck.scan()
        val arr = JSONArray()
        for (d in installedLight) {
            arr.put(JSONObject().put("id", d.id).put("name", d.name).put("sizeMb", d.sizeMb))
        }
        return JSONObject()
            .put("port", PORT)
            .put("url", URL)
            .put("distros", arr)
            .put("active", active?.id ?: JSONObject.NULL)
            .put("activeName", active?.name ?: JSONObject.NULL)
            .put("androidRoot", root.androidSuDetected)
            .put("guestRoot", active != null)
    }

    private fun apiFiles(ctx: Context, query: Map<String, String>): JSONObject {
        val d = pickDistro(ctx)
            ?: return JSONObject().put("error", "Nenhum sistema leve instalado. Instale Alpine, Debian ou Void no app.")
        val root = RootfsManager.rootfsDir(ctx, d).canonicalFile
        val requested = query["path"] ?: "/root"
        val dir = resolveInside(root, requested)
            ?: return JSONObject().put("error", "Caminho inválido")
        if (!dir.exists() || !dir.isDirectory) {
            return JSONObject().put("error", "Pasta não encontrada")
        }
        val entries = JSONArray()
        val children = dir.listFiles()
            ?.sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase(Locale.US) }))
            ?: emptyList()
        for (f in children.take(500)) {
            entries.put(
                JSONObject()
                    .put("name", f.name)
                    .put("dir", f.isDirectory)
                    .put("size", if (f.isDirectory) 0L else f.length())
            )
        }
        val rel = root.toPath().relativize(dir.toPath()).toString().replace(File.separatorChar, '/')
        val outPath = if (rel.isEmpty()) "/" else "/$rel"
        return JSONObject()
            .put("distro", d.id)
            .put("path", outPath)
            .put("entries", entries)
    }

    private fun apiFile(ctx: Context, query: Map<String, String>): JSONObject {
        val d = pickDistro(ctx)
            ?: return JSONObject().put("error", "Nenhum sistema leve instalado. Instale Alpine, Debian ou Void no app.")
        val root = RootfsManager.rootfsDir(ctx, d).canonicalFile
        val path = query["path"] ?: return JSONObject().put("error", "Caminho ausente")
        val file = resolveInside(root, path) ?: return JSONObject().put("error", "Caminho inválido")
        if (!file.isFile) return JSONObject().put("error", "Arquivo não encontrado")
        if (file.length() > 262_144) {
            return JSONObject().put("error", "Arquivo muito grande para visualizar (máx. 256 KB)")
        }
        val bytes = try {
            file.readBytes()
        } catch (_: Throwable) {
            return JSONObject().put("error", "Não foi possível ler o arquivo")
        }
        if (bytes.any { it == 0.toByte() }) {
            return JSONObject().put("error", "Arquivo binário: não dá para mostrar como texto")
        }
        return JSONObject()
            .put("path", path)
            .put("content", String(bytes, Charsets.UTF_8))
    }

    private fun apiExec(ctx: Context, command: String): JSONObject {
        val d = pickDistro(ctx)
            ?: return JSONObject().put("error", "Nenhum sistema leve instalado. Instale Alpine, Debian ou Void no app.")
        val cmd = command.trim()
        if (cmd.isEmpty()) return JSONObject().put("error", "Comando vazio")
        if (cmd.length > 4000) return JSONObject().put("error", "Comando muito longo (máx. 4000 caracteres)")
        return runCommand(ctx, d, cmd)
    }

    private fun runCommand(ctx: Context, d: Distro, cmd: String): JSONObject {
        val launch = Proot.buildLaunch(ctx, d, cmd)
        val pb = ProcessBuilder(*launch.argv)
        pb.directory(ctx.filesDir)
        pb.redirectErrorStream(true)
        val env = pb.environment()
        env.clear()
        for (item in launch.env) {
            val i = item.indexOf('=')
            if (i > 0) env[item.substring(0, i)] = item.substring(i + 1)
        }
        val process = try {
            pb.start()
        } catch (e: Throwable) {
            return JSONObject().put("error", "Não foi possível iniciar o proot: ${e.message ?: e.javaClass.simpleName}")
        }
        try {
            process.outputStream.close()
        } catch (_: Throwable) {
        }
        val sb = StringBuilder()
        val lock = Any()
        val reader = Thread {
            try {
                process.inputStream.bufferedReader(Charsets.UTF_8).use { r ->
                    val buf = CharArray(1024)
                    while (true) {
                        val n = r.read(buf)
                        if (n < 0) break
                        synchronized(lock) {
                            if (sb.length < 200_000) sb.append(buf, 0, n)
                        }
                    }
                }
            } catch (_: Throwable) {
            }
        }.apply {
            isDaemon = true
            start()
        }
        val finished = try {
            process.waitFor(45, TimeUnit.SECONDS)
        } catch (_: Throwable) {
            false
        }
        if (!finished) {
            try {
                process.destroy()
                process.waitFor(2, TimeUnit.SECONDS)
            } catch (_: Throwable) {
            }
            if (process.isAlive) {
                try {
                    process.destroyForcibly()
                } catch (_: Throwable) {
                }
            }
        }
        try {
            reader.join(1500)
        } catch (_: Throwable) {
        }
        val code = if (finished) process.exitValue() else -1
        val output = synchronized(lock) { sb.toString() }
        return JSONObject()
            .put("code", code)
            .put("output", if (finished) output else output + "\n[tempo esgotado: 45 s]")
    }

    private fun resolveInside(root: File, rel: String): File? {
        val cleaned = rel.replace('\\', '/').trimStart('/')
        val file = if (cleaned.isEmpty()) root else File(root, cleaned)
        return try {
            val canonical = file.canonicalFile
            if (canonical.path == root.path || canonical.path.startsWith(root.path + File.separator)) {
                canonical
            } else {
                null
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun parseQuery(raw: String): Map<String, String> {
        val map = LinkedHashMap<String, String>()
        for (pair in raw.split("&")) {
            if (pair.isEmpty()) continue
            val i = pair.indexOf('=')
            val k = if (i >= 0) pair.substring(0, i) else pair
            val v = if (i >= 0) pair.substring(i + 1) else ""
            try {
                map[URLDecoder.decode(k, "UTF-8")] = URLDecoder.decode(v, "UTF-8")
            } catch (_: Throwable) {
            }
        }
        return map
    }

    private fun readHead(input: InputStream): String? {
        val bytes = ByteArrayOutputStream()
        var state = 0
        while (bytes.size() < 16384) {
            val b = input.read()
            if (b < 0) break
            bytes.write(b)
            state = when (state) {
                0 -> if (b == 13) 1 else 0
                1 -> if (b == 10) 2 else if (b == 13) 1 else 0
                2 -> if (b == 13) 3 else 0
                else -> if (b == 10) 4 else 0
            }
            if (state == 4) break
        }
        if (bytes.size() == 0) return null
        return String(bytes.toByteArray(), Charsets.ISO_8859_1)
    }

    private fun readBody(input: InputStream, length: Int): String {
        val buf = ByteArray(length)
        var read = 0
        while (read < length) {
            val n = input.read(buf, read, length - read)
            if (n < 0) break
            read += n
        }
        return String(buf, 0, read, Charsets.UTF_8)
    }

    private fun serveAsset(ctx: Context, out: OutputStream, assetPath: String, contentType: String) {
        val bytes = try {
            ctx.assets.open(assetPath).use { it.readBytes() }
        } catch (_: Throwable) {
            null
        }
        if (bytes == null) {
            sendText(out, 404, "Arquivo não encontrado")
            return
        }
        writeResponse(out, "200 OK", contentType, bytes)
    }

    private fun sendJson(out: OutputStream, value: JSONObject) {
        writeResponse(
            out,
            "200 OK",
            "application/json; charset=utf-8",
            value.toString().toByteArray(Charsets.UTF_8)
        )
    }

    private fun sendText(out: OutputStream, status: Int, text: String) {
        val reason = if (status == 404) "Not Found" else "OK"
        writeResponse(
            out,
            "$status $reason",
            "text/plain; charset=utf-8",
            text.toByteArray(Charsets.UTF_8)
        )
    }

    private fun writeResponse(out: OutputStream, status: String, contentType: String, body: ByteArray) {
        val head = "HTTP/1.1 $status\r\n" +
            "Content-Type: $contentType\r\n" +
            "Content-Length: ${body.size}\r\n" +
            "Cache-Control: no-store\r\n" +
            "X-Content-Type-Options: nosniff\r\n" +
            "Connection: close\r\n\r\n"
        out.write(head.toByteArray(Charsets.US_ASCII))
        out.write(body)
        out.flush()
    }
}
