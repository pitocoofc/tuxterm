package com.pitocoofc.tuxterm

import android.app.Activity
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import org.json.JSONObject

/**
 * Full screen terminal. The UI is xterm.js inside a WebView; the shell runs in
 * a real PTY through proot. Output is buffered until the page is ready.
 */
class TerminalActivity : Activity() {

    private lateinit var webView: WebView
    private var session: TerminalSession? = null
    private var pageReady = false
    private val main = Handler(Looper.getMainLooper())
    private val pending = StringBuilder()
    private val pendingLock = Any()

    @Volatile
    private var destroyed = false

    private val distro: Distro by lazy {
        DistroCatalog.byId(intent.getStringExtra(EXTRA_DISTRO) ?: "") ?: DistroCatalog.all[0]
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val wv = WebView(this)
        wv.setBackgroundColor(Color.parseColor("#0B0F14"))
        wv.settings.javaScriptEnabled = true
        wv.settings.domStorageEnabled = true
        wv.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                pageReady = true
                flushPending()
            }
        }
        wv.addJavascriptInterface(JsBridge(), "TuxTerm")
        webView = wv
        setContentView(wv)
        wv.loadUrl("file:///android_asset/www/index.html")

        startSession()
    }

    private fun startSession() {
        if (!RootfsManager.isInstalled(this, distro)) {
            pushToTerminal("\u001b[31mDistribuição não instalada. Volte e instale primeiro.\u001b[0m\r\n")
            return
        }

        try {
            TuxService.startBackground(this)
        } catch (_: Throwable) {
        }

        val launch = Proot.buildLaunch(this, distro)
        val pidOut = IntArray(1)
        val fd = try {
            NativePty.nativeOpen(30, 80, launch.argv, launch.env, filesDir.absolutePath, pidOut)
        } catch (e: Throwable) {
            pushToTerminal("\u001b[31mBiblioteca nativa indisponível: ${e.message}\u001b[0m\r\n")
            return
        }
        if (fd < 0) {
            pushToTerminal("\u001b[31mNão foi possível iniciar o proot (erro ${-fd}).\u001b[0m\r\n")
            return
        }

        session = TerminalSession(
            fd = fd,
            pid = pidOut[0],
            onOutput = { text -> main.post { pushToTerminal(text) } },
            onExit = { code ->
                main.post {
                    pushToTerminal("\r\n\u001b[33m[shell encerrado · código $code]\u001b[0m\r\n")
                }
            }
        )
    }

    private fun flushPending() {
        if (!pageReady || destroyed) return
        val text = synchronized(pendingLock) {
            if (pending.isEmpty()) return
            val copy = pending.toString()
            pending.setLength(0)
            copy
        }
        evaluateWrite(text)
    }

    private fun pushToTerminal(text: String) {
        if (text.isEmpty() || destroyed) return
        if (!pageReady) {
            synchronized(pendingLock) { pending.append(text) }
            return
        }
        evaluateWrite(text)
    }

    private fun evaluateWrite(text: String) {
        if (destroyed) return
        val js = "window.tuxWrite && window.tuxWrite(" + JSONObject.quote(text) + ");"
        webView.evaluateJavascript(js, null)
    }

    override fun onDestroy() {
        destroyed = true
        session?.close()
        session = null
        if (::webView.isInitialized) {
            webView.removeJavascriptInterface("TuxTerm")
        }
        if (!WebUiServer.isRunning) {
            try {
                TuxService.stop(this)
            } catch (_: Throwable) {
            }
        }
        super.onDestroy()
    }

    /** Methods exposed to xterm.js as window.TuxTerm. */
    inner class JsBridge {
        @JavascriptInterface
        fun send(data: String) {
            session?.write(data)
        }

        @JavascriptInterface
        fun resize(cols: Int, rows: Int) {
            session?.resize(cols, rows)
        }

        @JavascriptInterface
        fun pasteFromClipboard() {
            main.post {
                try {
                    val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return@post
                    val text = cm.primaryClip?.getItemAt(0)?.coerceToText(this@TerminalActivity)?.toString()
                    if (!text.isNullOrEmpty()) session?.write(text)
                } catch (_: Throwable) {
                }
            }
        }
    }

    companion object {
        const val EXTRA_DISTRO = "distro"
    }
}
