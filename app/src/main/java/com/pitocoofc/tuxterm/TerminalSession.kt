package com.pitocoofc.tuxterm

import java.io.InputStream
import java.io.InputStreamReader
import java.util.concurrent.atomic.AtomicBoolean

/**
 * One running PTY process. Reads output on a background thread, decodes it as
 * UTF-8 and sends it to [onOutput]. [onExit] runs once the child exits.
 */
class TerminalSession(
    private val fd: Int,
    private val pid: Int,
    private val onOutput: (String) -> Unit,
    private val onExit: (Int) -> Unit
) {
    private val closed = AtomicBoolean(false)

    init {
        Thread({
            var code = -1
            try {
                val input = InputStreamReader(FdInputStream(fd), Charsets.UTF_8)
                val buf = CharArray(4096)
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    if (n > 0) onOutput(String(buf, 0, n))
                }
            } catch (_: Throwable) {
            } finally {
                code = try {
                    NativePty.nativeWait(pid)
                } catch (_: Throwable) {
                    -1
                }
                if (closed.compareAndSet(false, true)) {
                    try {
                        NativePty.nativeClose(fd)
                    } catch (_: Throwable) {
                    }
                }
                onExit(code)
            }
        }, "tuxterm-reader").apply {
            isDaemon = true
            start()
        }
    }

    fun write(text: String) {
        if (closed.get() || text.isEmpty()) return
        try {
            NativePty.nativeWrite(fd, text.toByteArray(Charsets.UTF_8))
        } catch (_: Throwable) {
        }
    }

    fun resize(cols: Int, rows: Int) {
        if (closed.get() || cols <= 0 || rows <= 0) return
        try {
            NativePty.nativeResize(fd, rows, cols)
        } catch (_: Throwable) {
        }
    }

    /** Terminates the session and releases the PTY. */
    fun close() {
        if (closed.compareAndSet(false, true)) {
            try {
                NativePty.nativeKill(pid, 15) // SIGTERM
            } catch (_: Throwable) {
            }
            try {
                NativePty.nativeClose(fd)
            } catch (_: Throwable) {
            }
        }
    }

    private class FdInputStream(private val fd: Int) : InputStream() {
        override fun read(): Int {
            val one = ByteArray(1)
            val n = NativePty.nativeRead(fd, one)
            if (n <= 0) return -1
            return one[0].toInt() and 0xFF
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            if (len == 0) return 0
            val tmp = ByteArray(len)
            val n = NativePty.nativeRead(fd, tmp)
            if (n <= 0) return -1
            System.arraycopy(tmp, 0, b, off, n)
            return n
        }
    }
}
