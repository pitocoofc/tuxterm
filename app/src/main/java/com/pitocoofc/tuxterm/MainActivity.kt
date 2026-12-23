package com.pitocoofc.tuxterm

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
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
 * Main screen: lists the available Linux distributions and installs them.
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
        buildUi()
        render()
    }

    override fun onResume() {
        super.onResume()
        if (installing.isEmpty()) render()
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
                "Depois o app oferece pacotes essenciais (nano, git, Python, pip, Node...) para instalar sozinho."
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

        val buttons = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(10), 0, 0)
        }
        val installBtn = button("Instalar", greenColor)
        val openBtn = button("Abrir terminal", blueColor)
        val pkgBtn = button("Pacotes", greenColor)
        val deleteBtn = button("Excluir", borderColor, redColor)
        buttons.addView(installBtn)
        buttons.addView(openBtn)
        buttons.addView(pkgBtn)
        buttons.addView(deleteBtn)
        (openBtn.layoutParams as LinearLayout.LayoutParams).leftMargin = dp(8)
        (pkgBtn.layoutParams as LinearLayout.LayoutParams).leftMargin = dp(8)
        (deleteBtn.layoutParams as LinearLayout.LayoutParams).leftMargin = dp(8)
        card.addView(buttons)

        when {
            installed -> {
                val pkgs = PackageCatalog.essentials.filter {
                    it.id in PackageInstaller.installedIds(this, d)
                }
                status.text = if (pkgs.isEmpty()) {
                    "Instalado · sem pacotes essenciais"
                } else {
                    "Instalado · pacotes: ${pkgs.joinToString(", ") { it.name }}"
                }
                installBtn.visibility = View.GONE
            }
            !supported -> {
                status.text = "ABI não suportada neste aparelho (${RootfsManager.currentAbi()}). " +
                    "Há builds para arm64-v8a e x86_64."
                installBtn.visibility = View.GONE
                openBtn.visibility = View.GONE
                pkgBtn.visibility = View.GONE
                deleteBtn.visibility = View.GONE
            }
            else -> {
                status.text = "Não instalado · ~${d.sizeMb} MB de download"
                openBtn.visibility = View.GONE
                pkgBtn.visibility = View.GONE
                deleteBtn.visibility = View.GONE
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
                            progress.visibility = View.GONE
                            status.text = "Instalado · sem pacotes essenciais"
                            installBtn.visibility = View.GONE
                            openBtn.visibility = View.VISIBLE
                            pkgBtn.visibility = View.VISIBLE
                            deleteBtn.visibility = View.VISIBLE
                            Toast.makeText(this, "${d.name} instalado", Toast.LENGTH_SHORT).show()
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
            textSize = 13f
            isAllCaps = false
            setTextColor(fg)
            setTypeface(typeface, Typeface.BOLD)
            stateListAnimator = null
            background = rounded(bg, 10)
            setPadding(dp(10), dp(8), dp(10), dp(8))
            minHeight = 0
        }
}
