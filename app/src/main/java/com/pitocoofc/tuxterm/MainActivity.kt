package com.pitocoofc.tuxterm

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

/**
 * Main screen: lists the available Linux distributions, installs them and
 * offers the visual interface (browser at localhost:8080) for light systems.
 */
class MainActivity : Activity() {

    private val ui = Handler(Looper.getMainLooper())
    private lateinit var listContainer: LinearLayout
    private val installing = HashSet<String>()

    private val bgColor = Color.parseColor("#0B0F14")
    private val surfaceColor = Color.parseColor("#161B22")
    private val borderColor = Color.parseColor("#30363D")
    private val textColor = Color.parseColor("#E6EDF3")
    private val dimColor = Color.parseColor("#8B949E")
    private val bodyColor = Color.parseColor("#C9D1D9")
    private val greenColor = Color.parseColor("#238636")
    private val blueColor = Color.parseColor("#1F6FEB")
    private val accentColor = Color.parseColor("#3FB950")
    private val redColor = Color.parseColor("#FF7B72")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestNotificationPermission()
        buildUi()
        render()
    }

    override fun onResume() {
        super.onResume()
        if (installing.isEmpty()) render()
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            try {
                requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
            } catch (_: Throwable) {
            }
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun rounded(color: Int, radiusDp: Int, strokeColor: Int? = null): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(radiusDp).toFloat()
            setColor(color)
            if (strokeColor != null) setStroke(dp(1), strokeColor)
        }

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bgColor)
            setPadding(dp(16), dp(16), dp(16), 0)
        }

        root.addView(TextView(this).apply {
            text = "TuxTerm"
            textSize = 26f
            setTextColor(textColor)
            setTypeface(typeface, Typeface.BOLD)
        })

        root.addView(TextView(this).apply {
            text = "Linux no Android · sem root · sem Termux"
            textSize = 13f
            setTextColor(accentColor)
            setPadding(0, dp(2), 0, dp(8))
        })

        root.addView(TextView(this).apply {
            text = "Instale uma distribuição Linux completa (glibc, apt, bash) e use o terminal. " +
                "As imagens oficiais são baixadas na hora e conferidas com SHA-256. " +
                "Depois o app oferece pacotes essenciais e ferramentas Kali. " +
                "O terminal continua rodando em segundo plano, com notificação."
            textSize = 13f
            setTextColor(dimColor)
            setPadding(0, 0, 0, dp(14))
        })

        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
            isFillViewport = true
        }
        listContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        scroll.addView(listContainer)
        root.addView(scroll)

        root.addView(TextView(this).apply {
            text = "Dispositivo: ${RootfsManager.currentAbi()} · proot (GPL-2.0) · xterm.js (MIT)"
            textSize = 11f
            setTextColor(dimColor)
            setPadding(0, dp(8), 0, dp(10))
        })

        setContentView(root)
    }

    private fun render() {
        listContainer.removeAllViews()
        for (d in DistroCatalog.all) {
            listContainer.addView(buildCard(d))
        }
        listContainer.addView(buildRootCard())
    }

    private fun buildCard(d: Distro): View {
        val installed = RootfsManager.isInstalled(this, d)
        val supported = RootfsManager.supports(d)

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(surfaceColor, 14, borderColor)
            setPadding(dp(16), dp(14), dp(16), dp(14))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12) }
        }

        card.addView(TextView(this).apply {
            text = d.name
            textSize = 18f
            setTextColor(textColor)
            setTypeface(typeface, Typeface.BOLD)
        })
        card.addView(TextView(this).apply {
            text = d.tag
            textSize = 12f
            setTextColor(accentColor)
            setPadding(0, dp(1), 0, dp(6))
        })
        card.addView(TextView(this).apply {
            text = d.description
            textSize = 13f
            setTextColor(bodyColor)
            setLineSpacing(0f, 1.15f)
        })

        val status = TextView(this).apply {
            textSize = 12f
            setTextColor(dimColor)
            setPadding(0, dp(8), 0, dp(6))
        }
        card.addView(status)

        val progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(6))
        }
        card.addView(progress)

        val row1 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(10), 0, 0)
        }
        val row2 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(8), 0, 0)
        }
        val installBtn = button("Instalar", greenColor)
        val openBtn = button("Abrir terminal", blueColor)
        val webBtn = button("Interface visual", blueColor)
        val pkgBtn = button("Pacotes", greenColor)
        val deleteBtn = button("Excluir", borderColor, redColor)
        webBtn.visibility = View.GONE
        addWeighted(row1, installBtn, 0)
        addWeighted(row1, openBtn, 8)
        addWeighted(row1, webBtn, 8)
        addWeighted(row2, pkgBtn, 0)
        addWeighted(row2, deleteBtn, 8)
        card.addView(row1)
        card.addView(row2)

        when {
            installed -> {
                val installedPkgs = PackageCatalog.availablePackages(d).filter {
                    it.id in PackageInstaller.installedIds(this, d)
                }
                val names = installedPkgs.take(4).joinToString(", ") { it.name } +
                    if (installedPkgs.size > 4) ", ..." else ""
                status.text = if (installedPkgs.isEmpty()) {
                    "Instalado · sem pacotes essenciais"
                } else {
                    "Instalado · pacotes: $names"
                }
                installBtn.visibility = View.GONE
                if (d.light) {
                    webBtn.visibility = View.VISIBLE
                } else {
                    card.addView(TextView(this).apply {
                        text = "Interface visual no navegador (localhost:8080): disponível só nos sistemas leves (Alpine, Debian, Void)."
                        textSize = 11f
                        setTextColor(dimColor)
                        setPadding(0, dp(8), 0, 0)
                    })
                }
            }
            !supported -> {
                status.text = "ABI não suportada neste aparelho (${RootfsManager.currentAbi()}). " +
                    "Há builds para arm64-v8a e x86_64."
                installBtn.visibility = View.GONE
                openBtn.visibility = View.GONE
                webBtn.visibility = View.GONE
                pkgBtn.visibility = View.GONE
                deleteBtn.visibility = View.GONE
                row2.visibility = View.GONE
            }
            else -> {
                status.text = "Não instalado · ~${d.sizeMb} MB de download"
                openBtn.visibility = View.GONE
                webBtn.visibility = View.GONE
                pkgBtn.visibility = View.GONE
                deleteBtn.visibility = View.GONE
                row2.visibility = View.GONE
            }
        }

        installBtn.setOnClickListener {
            installBtn.isEnabled = false
            progress.visibility = View.VISIBLE
            progress.progress = 0
            status.text = "Preparando..."
            val appCtx = applicationContext
            installing.add(d.id)

            Thread({
                try {
                    RootfsManager.install(appCtx, d) { msg, pct ->
                        ui.post {
                            if (!isFinishing) {
                                status.text = msg
                                if (pct in 0..100) progress.progress = pct
                            }
                        }
                    }
                    ui.post {
                        installing.remove(d.id)
                        if (!isFinishing) {
                            Toast.makeText(this, "${d.name} instalado", Toast.LENGTH_SHORT).show()
                            render()
                            offerPackages(d)
                        }
                    }
                } catch (e: Throwable) {
                    ui.post {
                        installing.remove(d.id)
                        if (!isFinishing) {
                            progress.visibility = View.GONE
                            installBtn.isEnabled = true
                            status.text = "Falhou: ${e.message ?: e.javaClass.simpleName}"
                        }
                    }
                }
            }, "tuxterm-install-${d.id}").start()
        }

        openBtn.setOnClickListener {
            startActivity(
                Intent(this, TerminalActivity::class.java)
                    .putExtra(TerminalActivity.EXTRA_DISTRO, d.id)
            )
        }

        webBtn.setOnClickListener {
            val started = WebUiServer.start(applicationContext, d.id)
            try {
                TuxService.startWeb(this, d.id)
            } catch (_: Throwable) {
            }
            if (!started) {
                Toast.makeText(
                    this,
                    "Não foi possível abrir a porta ${WebUiServer.PORT}: ${WebUiServer.lastError ?: "erro"}",
                    Toast.LENGTH_LONG
                ).show()
                return@setOnClickListener
            }
            try {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(WebUiServer.URL)))
            } catch (_: Throwable) {
                Toast.makeText(this, "Abra ${WebUiServer.URL} no navegador", Toast.LENGTH_LONG).show()
            }
        }

        pkgBtn.setOnClickListener { openPackages(d) }

        deleteBtn.setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle("Excluir ${d.name}?")
                .setMessage("Todos os arquivos e pacotes instalados dentro desta distribuição serão apagados.")
                .setPositiveButton("Excluir") { _, _ ->
                    deleteBtn.isEnabled = false
                    status.text = "Excluindo..."
                    val appCtx = applicationContext
                    Thread({
                        RootfsManager.uninstall(appCtx, d)
                        ui.post { if (!isFinishing) render() }
                    }, "tuxterm-delete-${d.id}").start()
                }
                .setNegativeButton("Cancelar", null)
                .show()
        }

        return card
    }

    private fun buildRootCard(): View {
        val st = RootCheck.scan()
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(surfaceColor, 14, borderColor)
            setPadding(dp(16), dp(14), dp(16), dp(14))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12) }
        }
        card.addView(TextView(this).apply {
            text = "Permissão de administrador (root)"
            textSize = 16f
            setTextColor(textColor)
            setTypeface(typeface, Typeface.BOLD)
        })
        val androidLine = if (st.androidSuDetected) {
            "Android: su/Magisk detectado (${st.suPaths.firstOrNull()})."
        } else {
            "Android: nenhum su/Magisk detectado (aparelho sem root)."
        }
        val testLine = if (st.testKeys) " Build de teste (test-keys) detectado." else ""
        card.addView(TextView(this).apply {
            text = "$androidLine$testLine\n" +
                "O app não precisa de root: dentro de todas as distros você já é root " +
                "(uid 0 simulado pelo proot)."
            textSize = 12f
            setTextColor(bodyColor)
            setPadding(0, dp(4), 0, dp(4))
            setLineSpacing(0f, 1.15f)
        })
        val result = TextView(this).apply {
            text = "Teste do root real: não testado"
            textSize = 12f
            setTextColor(dimColor)
            setPadding(0, 0, 0, dp(8))
        }
        card.addView(result)
        val testBtn = button("Testar root real", borderColor)
        card.addView(
            testBtn,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )
        testBtn.setOnClickListener {
            testBtn.isEnabled = false
            result.text = "Testando... (pode aparecer um pedido de permissão do sistema)"
            Thread({
                val ok = RootCheck.testRealRoot()
                ui.post {
                    if (!isFinishing) {
                        testBtn.isEnabled = true
                        result.text = if (ok) {
                            "Root real: SIM (comando su rodou como uid 0)"
                        } else {
                            "Root real: não (su ausente ou permissão recusada)"
                        }
                    }
                }
            }, "tuxterm-root-test").start()
        }
        return card
    }

    private fun addWeighted(row: LinearLayout, btn: Button, leftMarginDp: Int) {
        val lp = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        lp.leftMargin = dp(leftMarginDp)
        row.addView(btn, lp)
    }

    private fun openPackages(d: Distro) {
        startActivity(
            Intent(this, PackagesActivity::class.java)
                .putExtra(PackagesActivity.EXTRA_DISTRO, d.id)
        )
    }

    private fun offerPackages(d: Distro) {
        AlertDialog.Builder(this)
            .setTitle("Instalar pacotes essenciais?")
            .setMessage(
                "${d.name} vem só com o básico. Quer escolher pacotes como nano, git, " +
                    "Python, pip, Node e outros para o app instalar sozinho? " +
                    "A próxima tela mostra o tamanho de cada pacote."
            )
            .setPositiveButton("Escolher pacotes") { _, _ -> openPackages(d) }
            .setNegativeButton("Agora não", null)
            .show()
    }

    private fun button(label: String, bg: Int, fg: Int = Color.WHITE): Button =
        Button(this).apply {
            text = label
            textSize = 12f
            isAllCaps = false
            setTextColor(fg)
            setTypeface(typeface, Typeface.BOLD)
            stateListAnimator = null
            background = rounded(bg, 10)
            setPadding(dp(8), dp(8), dp(8), dp(8))
            minHeight = 0
        }
}
