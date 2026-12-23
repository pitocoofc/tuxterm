package com.pitocoofc.tuxterm

import android.os.Build
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Checks administrator (root) permission. The app works without root: inside
 * every distro proot maps the user to uid 0 ("fake root"). These helpers tell
 * the user whether the Android device itself has root (su/Magisk).
 */
object RootCheck {

    data class Status(
        val androidSuDetected: Boolean,
        val suPaths: List<String>,
        val testKeys: Boolean
    )

    private val SU_PATHS = listOf(
        "/system/bin/su", "/system/xbin/su", "/sbin/su", "/su/bin/su",
        "/data/adb/magisk", "/system/app/Superuser.apk", "/cache/magisk.log"
    )

    /** Cheap check: looks for su/Magisk files. It never asks for root. */
    fun scan(): Status {
        val found = ArrayList<String>()
        for (path in SU_PATHS) {
            try {
                if (File(path).exists()) found.add(path)
            } catch (_: Throwable) {
            }
        }
        val tags = Build.TAGS ?: ""
        return Status(found.isNotEmpty(), found, tags.contains("test-keys"))
    }

    /**
     * Tries to run "su -c id". Android may show a permission prompt. Returns
     * true when the command runs as uid 0. Never call on the UI thread.
     */
    fun testRealRoot(): Boolean {
        return try {
            val pb = ProcessBuilder("/system/bin/su", "-c", "id")
            pb.redirectErrorStream(true)
            val process = pb.start()
            try {
                process.outputStream.close()
            } catch (_: Throwable) {
            }
            val finished = process.waitFor(15, TimeUnit.SECONDS)
            val out = try {
                process.inputStream.bufferedReader().use { it.readText() }
            } catch (_: Throwable) {
                ""
            }
            if (!finished) {
                try {
                    process.destroyForcibly()
                } catch (_: Throwable) {
                }
                return false
            }
            finished && process.exitValue() == 0 && out.contains("uid=0")
        } catch (_: Throwable) {
            false
        }
    }

    /** Inside any distro the app runs proot with -0, so the user is uid 0. */
    fun guestIsAdmin(): Boolean = true
}
