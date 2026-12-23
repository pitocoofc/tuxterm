package com.pitocoofc.tuxterm

import android.content.Context
import java.io.File

/**
 * Builds the argument vector and environment used to start proot.
 *
 * The proot binary and its loader are bundled as jniLibs (libproot.so,
 * libproot-loader.so). Android only allows executing files from
 * nativeLibraryDir, so both must live there. The guest distribution runs
 * inside the app's private rootfs directory.
 */
object Proot {

    data class Launch(val argv: Array<String>, val env: Array<String>)

    private val CANDIDATE_BINDS = listOf(
        "/dev", "/proc", "/sys", "/system", "/apex", "/sdcard", "/storage", "/mnt"
    )

    fun prootPath(ctx: Context): File = File(ctx.applicationInfo.nativeLibraryDir, "libproot.so")

    fun loaderPath(ctx: Context): File = File(ctx.applicationInfo.nativeLibraryDir, "libproot-loader.so")

    /**
     * Builds the proot launch. When [command] is not null the shell runs it
     * with "-c" (used for non-interactive tasks such as package installs).
     */
    fun buildLaunch(ctx: Context, d: Distro, command: String? = null): Launch {
        val proot = prootPath(ctx)
        val loader = loaderPath(ctx)
        val loader32 = File(ctx.applicationInfo.nativeLibraryDir, "libproot-loader32.so")
        val rootfs = RootfsManager.rootfsDir(ctx, d)

        val tmpDir = File(rootfs, "tmp").apply { mkdirs() }
        tmpDir.setReadable(true, false)
        tmpDir.setWritable(true, false)
        tmpDir.setExecutable(true, false)

        val shell = if (File(rootfs, "bin/bash").exists()) "/bin/bash" else "/bin/sh"

        val argv = ArrayList<String>()
        argv += proot.absolutePath
        argv += "-0"                       // fake root (uid 0) inside the guest
        argv += "-L"                       // fix symlink size extension (Termux patch)
        argv += "-r"
        argv += rootfs.absolutePath
        argv += "-w"
        argv += "/root"
        argv += "--link2symlink"
        argv += "--sysvipc"
        argv += "--kill-on-exit"
        for (path in CANDIDATE_BINDS) {
            if (File(path).exists()) {
                argv += "-b"
                argv += path
            }
        }
        argv += shell
        argv += "-l"
        if (command != null) {
            argv += "-c"
            argv += command
        }

        // Start from the app's environment but drop loader variables that would
        // leak Android host paths into the guest.
        val envMap = LinkedHashMap<String, String>()
        for ((key, value) in System.getenv()) {
            if (key.startsWith("LD_")) continue
            envMap[key] = value
        }
        envMap["HOME"] = "/root"
        envMap["USER"] = "root"
        envMap["LOGNAME"] = "root"
        envMap["SHELL"] = shell
        envMap["PATH"] =
            "/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin:/system/bin:/system/xbin"
        envMap["TERM"] = "xterm-256color"
        envMap["COLORTERM"] = "truecolor"
        envMap["LANG"] = "C.UTF-8"
        envMap["LC_ALL"] = "C.UTF-8"
        envMap["TMPDIR"] = "/tmp"
        envMap["PROOT_LOADER"] = loader.absolutePath
        envMap["PROOT_TMP_DIR"] = tmpDir.absolutePath
        if (loader32.exists()) {
            envMap["PROOT_LOADER_32"] = loader32.absolutePath
        }

        val env = envMap.map { (k, v) -> "$k=$v" }.toTypedArray()
        return Launch(argv.toTypedArray(), env)
    }
}
