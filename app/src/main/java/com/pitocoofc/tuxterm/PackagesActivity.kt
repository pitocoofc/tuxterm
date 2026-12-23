package com.pitocoofc.tuxterm

import android.app.Activity
import android.app.AlertDialog
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

/**
 * Selection screen for essential packages and Kali security tools. The app
 * installs the chosen packages itself by running the distro package manager
 * (apt, apk or xbps) inside proot.
 */
class PackagesActivity : Activity() {

    private val ui = Handler(Looper.getMainLooper())
    private lateinit var distro: Distro
    private var installedIds: Set<String> = emptySet()
    private val selected = LinkedHashSet<String>()
    private val rows = HashMap<String, CheckBox>()
    private lateinit var listContainer: LinearLayout
    private lateinit var totalText: TextView
    private lateinit var installBtn: Button
    private lateinit var statusText: TextView
    private lateinit var logView: TextView
    private lateinit var logScroll: ScrollView
    private lateinit var progress: ProgressBar
    private val logLines = ArrayList<String>()

    @Volatile
    private var installing = false

    private val bgColor = Color.parseColor("#0B0F14")
    private val surfaceColor = Color.parseColor("#161B22")
    private val borderColor = Color.parseColor("#30363D")
    private val textColor = Color.parseColor("#E6EDF3")
    private val dimColor = Color.parseColor("#8B949E")
    private val bodyColor = Color.parseColor("#C9D1D9")
    private val greenColor = Color.parseColor("#238636")
    private val accentColor = Color.parseColor("#3FB950")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        distro = DistroCatalog.byId(intent.getStringExtra(EXTRA_DISTRO) ?: "")
            ?: DistroCatalog.all[0]
        installedIds = PackageInstaller.installedIds(this, distro)
        buildUi()
        buildRows()
        updateTotal()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun rounded(color: Int, radiusDp: Int, strokeColor: Int? = null): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(radiusDp).toFloat()
            setColor(color)
            if (strokeColor != null) setStroke(dp(1), strokeColor)
        }

    private fun managerName(): String = when (distro.family) {
        "alpine" -> "apk"
        "void" -> "xbps"
        else -> "apt"
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bgColor)
            setPadding(dp(16), dp(16), dp(16), dp(12))
        }

        root.addView(TextView(this).apply {
            text = "Pacotes essenciais"
            textSize = 24f
            setTextColor(textColor)
            setTypeface(typeface, Typeface.BOLD)
        })
        root.addView(TextView(this).apply {
            text = distro.name
            textSize = 13f
            setTextColor(accentColor)
            setPadding(0, dp(2), 0, dp(8))
        })
        root.addView(TextView(this).apply {
            text = "O ${distro.name} vem só com o básico. Marque o que quer instalar e o app " +
                "baixa e instala sozinho com o ${managerName()}. Precisa de internet e de espaço livre. " +
                "Os tamanhos são aproximados."
            textSize = 13f
            setTextColor(dimColor)
            setPadding(0, 0, 0, dp(10))
        })

        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
            isFillViewport = true
        }
        listContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(listContainer)
        root.addView(scroll)

        totalText = TextView(this).apply {
            textSize = 14f
            setTextColor(textColor)
            setTypeface(typeface, Typeface.BOLD)
            setPadding(0, dp(10), 0, dp(8))
        }
        root.addView(totalText)

        progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            isIndeterminate = true
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(6))
        }
        root.addView(progress)

        installBtn = Button(this).apply {
            text = "Instalar selecionados"
            textSize = 14f
            isAllCaps = false
            setTextColor(Color.WHITE)
            setTypeface(typeface, Typeface.BOLD)
            stateListAnimator = null
            background = rounded(greenColor, 12)
            setPadding(dp(14), dp(12), dp(14), dp(12))
            minHeight = 0
        }
        root.addView(
            installBtn,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )
        installBtn.setOnClickListener { confirmInstall() }

        statusText = TextView(this).apply {
            textSize = 12f
            setTextColor(dimColor)
            setPadding(0, dp(6), 0, dp(4))
        }
        root.addView(statusText)

        logScroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(120)
            )
            visibility = View.GONE
        }
        logView = TextView(this).apply {
            textSize = 10f
            setTextColor(bodyColor)
            typeface = Typeface.MONOSPACE
        }
        logScroll.addView(logView)
        root.addView(logScroll)

        setContentView(root)
    }

    private fun buildRows() {
        listContainer.removeAllViews()
        rows.clear()
        selected.clear()

        val packages = PackageCatalog.availablePackages(distro)
        var lastCategory: String? = null
        for (pkg in packages) {
            if (pkg.category != lastCategory) {
                lastCategory = pkg.category
                listContainer.addView(TextView(this).apply {
                    text = pkg.category
                    textSize = 14f
                    setTextColor(accentColor)
                    setTypeface(typeface, Typeface.BOLD)
                    setPadding(dp(2), dp(8), 0, dp(4))
                })
            }

            val installed = pkg.id in installedIds
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = rounded(surfaceColor, 12, borderColor)
                setPadding(dp(12), dp(10), dp(12), dp(10))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(8) }
            }

            val cb = CheckBox(this).apply {
                text = pkg.name
                textSize = 15f
                setTextColor(textColor)
                setTypeface(typeface, Typeface.BOLD)
                buttonTintList = ColorStateList.valueOf(if (installed) dimColor else accentColor)
                isChecked = installed
                isEnabled = !installed
                setPadding(0, 0, 0, 0)
            }
            card.addView(cb)

            val sizeMb = PackageCatalog.sizeMb(distro, pkg)
            card.addView(TextView(this).apply {
                text = if (installed) "Já instalado" else "${pkg.description} · ~$sizeMb MB"
                textSize = 12f
                setTextColor(if (installed) accentColor else bodyColor)
                setPadding(dp(28), 0, 0, 0)
                setLineSpacing(0f, 1.1f)
            })
            rows[pkg.id] = cb

            cb.setOnCheckedChangeListener { _, checked ->
                if (checked) {
                    selected.add(pkg.id)
                    for (req in pkg.requires) {
                        val reqCb = rows[req]
                        if (reqCb != null && reqCb.isEnabled && !reqCb.isChecked) {
                            reqCb.isChecked = true
                        }
                    }
                } else {
                    selected.remove(pkg.id)
                    for (other in packages) {
                        if (other.requires.contains(pkg.id) && selected.contains(other.id)) {
                            val otherCb = rows[other.id]
                            if (otherCb != null && otherCb.isEnabled) otherCb.isChecked = false
                        }
                    }
                }
                updateTotal()
            }
            listContainer.addView(card)
        }
        setCheckboxesEnabled(!installing)
    }

    private fun setCheckboxesEnabled(enabled: Boolean) {
        for ((id, cb) in rows) {
            cb.isEnabled = enabled && id !in installedIds
        }
    }

    private fun totalSelectedMb(): Int {
        var total = 0
        for (id in selected) {
            val pkg = PackageCatalog.byId(id) ?: continue
            total += PackageCatalog.sizeMb(distro, pkg)
        }
        return total
    }

    private fun updateTotal() {
        val total = totalSelectedMb()
        totalText.text = "Selecionado: ~$total MB"
        installBtn.text =
            if (selected.isEmpty()) "Instalar selecionados" else "Instalar selecionados (~$total MB)"
        installBtn.isEnabled = selected.isNotEmpty() && !installing
    }

    private fun confirmInstall() {
        if (installing || selected.isEmpty()) return
        val ids = selected.toList()
        val total = totalSelectedMb()
        val names = ids.joinToString(", ") { PackageCatalog.byId(it)?.name ?: it }
        AlertDialog.Builder(this)
            .setTitle("Instalar pacotes?")
            .setMessage(
                "$names\n\nTamanho aproximado do download: ~$total MB.\n" +
                    "O app instala agora com o ${managerName()}. Pode demorar alguns minutos."
            )
            .setPositiveButton("Instalar") { _, _ -> startInstall(ids.toSet()) }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun startInstall(ids: Set<String>) {
        installing = true
        logLines.clear()
        logView.text = ""
        logScroll.visibility = View.VISIBLE
        progress.visibility = View.VISIBLE
        statusText.text = "Instalando... isso pode demorar."
        setCheckboxesEnabled(false)
        updateTotal()
        val appCtx = applicationContext

        Thread({
            try {
                val code = PackageInstaller.install(appCtx, distro, ids) { line ->
                    ui.post { if (!isFinishing && !isDestroyed) appendLog(line) }
                }
                ui.post {
                    if (isFinishing || isDestroyed) return@post
                    installing = false
                    progress.visibility = View.GONE
                    if (code == 0) {
                        statusText.text = "Pacotes instalados com sucesso."
                        Toast.makeText(this, "Pacotes instalados", Toast.LENGTH_SHORT).show()
                        installedIds = PackageInstaller.installedIds(this, distro)
                        buildRows()
                        updateTotal()
                    } else {
                        statusText.text =
                            "Falhou (código $code). Veja o log acima e tente de novo."
                        setCheckboxesEnabled(true)
                        updateTotal()
                    }
                }
            } catch (e: Throwable) {
                ui.post {
                    if (isFinishing || isDestroyed) return@post
                    installing = false
                    progress.visibility = View.GONE
                    statusText.text = "Erro: ${e.message ?: e.javaClass.simpleName}"
                    setCheckboxesEnabled(true)
                    updateTotal()
                }
            }
        }, "tuxterm-pkgs-${distro.id}").start()
    }

    private fun appendLog(line: String) {
        logLines.add(line)
        if (logLines.size > 150) logLines.removeAt(0)
        logView.text = logLines.joinToString("\n")
        logScroll.post { logScroll.fullScroll(View.FOCUS_DOWN) }
    }

    companion object {
        const val EXTRA_DISTRO = "distro"
    }
}
