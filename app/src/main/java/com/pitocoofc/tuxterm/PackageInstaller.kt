package com.pitocoofc.tuxterm

import android.content.Context
import java.io.File
import java.io.IOException

/**
 * Runs the distribution package manager (apt or apk) inside proot to install
 * the chosen essential packages. Progress lines are sent to [install]'s
 * callback; the exit code is returned (0 means success).
 */
object PackageInstaller {

    private const val MARKER = ".tuxterm-pkgs"
    private val ANSI = Regex("\u001B\\[[0-9;?]*[ -/]*[@-~]")

    private fun marker(ctx: Context, d: Distro): File =
        File(RootfsManager.rootfsDir(ctx, d), MARKER)

    /** IDs of essential packages installed through the app. */
    fun installedIds(ctx: Context, d: Distro): Set<String> {
        val file = marker(ctx, d)
        if (!file.isFile) return emptySet()
        return try {
            file.readLines().map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        } catch (_: Throwable) {
            emptySet()
        }
    }

    private fun markInstalled(ctx: Context, d: Distro, ids: Set<String>) {
        val all = (installedIds(ctx, d) + ids).toSortedSet()
        try {
            marker(ctx, d).writeText(all.joinToString("\n", postfix = "\n"))
        } catch (_: Throwable) {
        }
    }

    fun install(ctx: Context, d: Distro, ids: Set<String>, onLine: (String) -> Unit): Int {
        if (!RootfsManager.isInstalled(ctx, d)) {
            throw IOException("${d.name} não está instalado")
        }
        val resolved = PackageCatalog.resolveIds(ids)
        val script = PackageCatalog.installScript(d, ids) ?: return 0
        val launch = Proot.buildLaunch(ctx, d, script)
        val pidOut = IntArray(1)
        val fd = NativePty.nativeOpen(
            24, 100, launch.argv, launch.env, ctx.filesDir.absolutePath, pidOut
        )
        if (fd < 0) {
            throw IOException("Não foi possível iniciar o proot (erro ${-fd})")
        }
        val pid = pidOut[0]
        val line = StringBuilder()
        val code: Int
        try {
            val buf = ByteArray(4096)
            while (true) {
                val n = NativePty.nativeRead(fd, buf)
                if (n <= 0) break
                val text = stripAnsi(String(buf, 0, n, Charsets.UTF_8))
                for (ch in text) {
                    when (ch) {
                        '\n', '\r' -> emit(line, onLine)
                        '\u0008' -> if (line.isNotEmpty()) line.deleteCharAt(line.length - 1)
                        else -> if (ch >= ' ' || ch == '\t') line.append(ch)
                    }
                }
            }
            emit(line, onLine)
            code = NativePty.nativeWait(pid)
        } finally {
            try {
                NativePty.nativeClose(fd)
            } catch (_: Throwable) {
            }
        }
        if (code == 0) {
            markInstalled(ctx, d, resolved.map { it.id }.toSet())
        }
        return code
    }

    private fun emit(line: StringBuilder, onLine: (String) -> Unit) {
        if (line.isEmpty()) return
        val text = line.toString().trim()
        line.setLength(0)
        if (text.isNotEmpty()) onLine(text)
    }

    private fun stripAnsi(text: String): String = ANSI.replace(text, "")
}
