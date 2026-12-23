package com.pitocoofc.tuxterm

import android.content.Context
import android.os.Build
import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.gzip.GzipCompressorInputStream
import org.apache.commons.compress.compressors.xz.XZCompressorInputStream
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.file.Files
import java.nio.file.Paths
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.Locale

/**
 * Downloads, verifies and extracts Linux rootfs archives into the app's
 * private storage (filesDir/rootfs/<id>). No root is needed: all files live
 * inside the app sandbox and proot translates paths for the guest.
 */
object RootfsManager {

    private const val MARKER = ".tuxterm-installed"

    fun normalizeAbi(abi: String): String = when {
        abi.startsWith("arm64") -> "arm64-v8a"
        abi == "x86_64" || abi == "x86-64" -> "x86_64"
        else -> abi
    }

    fun currentAbi(): String = normalizeAbi(Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64-v8a")

    fun supports(d: Distro): Boolean = d.artifacts.containsKey(currentAbi())

    fun baseDir(ctx: Context): File = File(ctx.filesDir, "rootfs")

    fun rootfsDir(ctx: Context, d: Distro): File = File(baseDir(ctx), d.id)

    fun downloadsDir(ctx: Context): File = File(ctx.filesDir, "downloads")

    fun isInstalled(ctx: Context, d: Distro): Boolean {
        val root = rootfsDir(ctx, d)
        return root.isDirectory && File(root, MARKER).isFile
    }

    /**
     * Downloads (if needed), verifies, extracts and prepares [d].
     * Calls [onProgress] from the calling (background) thread.
     */
    fun install(ctx: Context, d: Distro, onProgress: (String, Int) -> Unit) {
        val abi = currentAbi()
        val artifact = d.artifacts[abi]
            ?: throw IllegalStateException("ABI não suportada: $abi")

        val dlDir = downloadsDir(ctx).apply { mkdirs() }
        val ext = if (artifact.url.endsWith(".xz")) "tar.xz" else "tar.gz"
        val archive = File(dlDir, "${d.id}-${abi}.$ext")

        val validCached = archive.isFile && archive.length() > 0 &&
            sha256(archive).equals(artifact.sha256, ignoreCase = true)
        if (!validCached) {
            download(artifact.url, artifact.sha256, archive, onProgress)
        } else {
            onProgress("Usando download anterior de ${d.name}", 90)
        }

        onProgress("Extraindo ${d.name}...", 92)
        val tmp = File(ctx.filesDir, "rootfs-install-${d.id}")
        if (tmp.exists()) {
            makeWritable(tmp)
            tmp.deleteRecursively()
        }
        tmp.mkdirs()
        try {
            extract(archive, tmp) { count ->
                onProgress("Extraindo ${d.name}... $count arquivos", 92 + ((count / 500).coerceAtMost(6)))
            }
        } catch (e: Throwable) {
            makeWritable(tmp)
            tmp.deleteRecursively()
            throw e
        }

        val dest = rootfsDir(ctx, d)
        if (dest.exists()) {
            makeWritable(dest)
            dest.deleteRecursively()
        }
        dest.parentFile?.mkdirs()
        if (!tmp.renameTo(dest)) {
            tmp.copyRecursively(dest, overwrite = true)
            makeWritable(tmp)
            tmp.deleteRecursively()
        }

        prepare(dest, d)
        archive.delete()
        onProgress("Pronto", 100)
    }

    /** Removes the installed rootfs and any cached archive of [d]. */
    fun uninstall(ctx: Context, d: Distro) {
        val root = rootfsDir(ctx, d)
        if (root.exists()) {
            makeWritable(root)
            root.deleteRecursively()
        }
        val tmp = File(ctx.filesDir, "rootfs-install-${d.id}")
        if (tmp.exists()) {
            makeWritable(tmp)
            tmp.deleteRecursively()
        }
        downloadsDir(ctx).listFiles()?.forEach { file ->
            if (file.name.startsWith("${d.id}-")) file.delete()
        }
    }

    /** Writes DNS/hosts files and makes sure essential directories exist. */
    private fun prepare(root: File, d: Distro) {
        val dirs = listOf("dev", "proc", "sys", "tmp", "root", "etc", "var/tmp")
        for (dir in dirs) File(root, dir).mkdirs()

        val tmp = File(root, "tmp")
        tmp.setReadable(true, false)
        tmp.setWritable(true, false)
        tmp.setExecutable(true, false)

        val etc = File(root, "etc").apply { mkdirs() }
        val resolv = File(etc, "resolv.conf")
        deletePath(resolv)
        resolv.writeText("nameserver 1.1.1.1\nnameserver 8.8.8.8\nnameserver 9.9.9.9\n")

        val hosts = File(etc, "hosts")
        deletePath(hosts)
        hosts.writeText("127.0.0.1 localhost\n::1 localhost\n")

        File(root, MARKER).writeText("${d.id}\n")
    }

    private fun deletePath(file: File) {
        try {
            Files.deleteIfExists(file.toPath())
        } catch (_: Throwable) {
            if (file.isDirectory) {
                makeWritable(file)
                file.deleteRecursively()
            } else {
                file.delete()
            }
        }
    }

    private fun download(url: String, expectedSha: String, dest: File, onProgress: (String, Int) -> Unit) {
        val part = File(dest.parentFile, dest.name + ".part")
        if (part.exists()) part.delete()

        onProgress("Baixando ${dest.name}...", 0)
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 30_000
            readTimeout = 60_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "TuxTerm/1.0 (Android)")
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IOException("HTTP $code ao baixar ${dest.name}")
            }
            val total = conn.contentLengthLong
            conn.inputStream.use { input ->
                FileOutputStream(part).use { output ->
                    val buf = ByteArray(64 * 1024)
                    var done = 0L
                    var lastPct = -1
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        output.write(buf, 0, n)
                        done += n
                        if (total > 0) {
                            val pct = (done * 90 / total).toInt()
                            if (pct != lastPct) {
                                lastPct = pct
                                onProgress(
                                    "Baixando ${dest.name}: ${formatBytes(done)} de ${formatBytes(total)}",
                                    pct
                                )
                            }
                        }
                    }
                    output.fd.sync()
                }
            }
        } finally {
            conn.disconnect()
        }

        val actual = sha256(part)
        if (!actual.equals(expectedSha, ignoreCase = true)) {
            part.delete()
            throw IOException("SHA-256 inválido para ${dest.name}")
        }
        if (dest.exists()) dest.delete()
        if (!part.renameTo(dest)) {
            part.delete()
            throw IOException("Não foi possível salvar ${dest.name}")
        }
    }

    /** Extracts a .tar.gz/.tar.xz rootfs preserving symlinks, hardlinks and modes. */
    private fun extract(archive: File, dest: File, onCount: (Int) -> Unit) {
        val raw = BufferedInputStream(FileInputStream(archive), 64 * 1024)
        val decompressed: InputStream =
            if (archive.name.endsWith(".xz")) XZCompressorInputStream(raw)
            else GzipCompressorInputStream(raw)

        val destCanonical = dest.canonicalFile
        val destPrefix = destCanonical.path + File.separator
        val pendingDirs = ArrayList<Pair<File, Int>>()
        var count = 0

        TarArchiveInputStream(decompressed).use { tar ->
            while (true) {
                val entry = tar.nextEntry as? TarArchiveEntry ?: break
                count++
                if (count % 300 == 0) onCount(count)

                val name = cleanName(entry.name)
                if (name.isEmpty()) continue
                val out = File(destCanonical, name).toPath().normalize().toFile()
                if (out.path != destCanonical.path && !out.path.startsWith(destPrefix)) continue

                val rawMode = entry.mode and 0xFFF
                val mode = if (rawMode != 0) rawMode else if (entry.isDirectory) 0b111_101_101 else 0b110_100_100

                when {
                    entry.isDirectory -> {
                        out.mkdirs()
                        pendingDirs.add(out to mode)
                    }

                    entry.isSymbolicLink -> {
                        if (out.exists() || Files.isSymbolicLink(out.toPath())) deletePath(out)
                        out.parentFile?.mkdirs()
                        try {
                            Files.createSymbolicLink(out.toPath(), Paths.get(entry.linkName))
                        } catch (_: Throwable) {
                            // Skip links we cannot create (e.g. unsupported names).
                        }
                    }

                    entry.isLink -> {
                        // Hard links are materialised as independent copies. proot's
                        // link2symlink emulation treats hard links as symlinks, so a
                        // real hard link would alias inodes the guest expects separate.
                        val targetName = cleanName(entry.linkName)
                        val target = File(destCanonical, targetName)
                        if (targetName.isNotEmpty() && target.isFile) {
                            out.parentFile?.mkdirs()
                            try {
                                Files.copy(
                                    target.toPath(), out.toPath(),
                                    StandardCopyOption.REPLACE_EXISTING
                                )
                                applyMode(out, mode)
                            } catch (_: Throwable) {
                            }
                        } else if (targetName.isNotEmpty()) {
                            // Target not extracted yet: create an empty placeholder.
                            out.parentFile?.mkdirs()
                            try {
                                FileOutputStream(out).use { }
                                applyMode(out, mode)
                            } catch (_: Throwable) {
                            }
                        }
                    }

                    entry.isCharacterDevice || entry.isBlockDevice || entry.isFIFO -> {
                        // Device nodes need root; proot binds the host /dev instead.
                    }

                    else -> {
                        out.parentFile?.mkdirs()
                        if (out.exists() || Files.isSymbolicLink(out.toPath())) deletePath(out)
                        FileOutputStream(out).use { output -> tar.copyTo(output, 64 * 1024) }
                        applyMode(out, mode)
                    }
                }
            }
        }

        // Apply directory modes after all children were created; deepest first.
        pendingDirs.sortedByDescending { it.first.path.length }.forEach { (dir, mode) ->
            applyMode(dir, mode)
        }
        onCount(count)
    }

    private fun cleanName(raw: String): String {
        var n = raw.replace('\\', '/')
        while (n.startsWith("./")) n = n.substring(2)
        n = n.trimStart('/')
        if (n == "." || n.isEmpty()) return ""
        return n.trimEnd('/')
    }

    private fun applyMode(file: File, mode: Int) {
        try {
            file.setReadable((mode and 0b100_100_100) != 0, false)
            file.setWritable((mode and 0b010_010_010) != 0, false)
            file.setExecutable((mode and 0b001_001_001) != 0, false)
        } catch (_: Throwable) {
        }
    }

    /** Makes a tree writable so deleteRecursively() can remove read-only dirs. */
    private fun makeWritable(root: File) {
        try {
            root.setReadable(true, false)
            root.setWritable(true, false)
            root.setExecutable(true, false)
            if (!root.isDirectory) return
            val children = root.listFiles() ?: return
            for (child in children) {
                if (Files.isSymbolicLink(child.toPath())) continue
                if (child.isDirectory) makeWritable(child) else {
                    child.setReadable(true, false)
                    child.setWritable(true, false)
                }
            }
        } catch (_: Throwable) {
        }
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buf = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                digest.update(buf, 0, n)
            }
        }
        return digest.digest().joinToString("") { String.format(Locale.US, "%02x", it) }
    }

    private fun formatBytes(bytes: Long): String =
        String.format(Locale.US, "%.1f MB", bytes / 1048576.0)
}
