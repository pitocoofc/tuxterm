package com.pitocoofc.tuxterm

/**
 * JNI bridge to a pseudo terminal (PTY).
 * The native implementation is in src/main/cpp/ptybridge.c.
 */
object NativePty {
    init {
        System.loadLibrary("ptybridge")
    }

    /**
     * Forks a child inside a new PTY and executes [argv] with [env] (keys "K=V").
     * Returns the PTY master file descriptor (>= 0) and writes the child PID to
     * pidOut[0]. Returns a negative errno on failure.
     */
    external fun nativeOpen(
        rows: Int,
        cols: Int,
        argv: Array<String>,
        env: Array<String>,
        cwd: String,
        pidOut: IntArray
    ): Int

    /** Reads up to buffer.size bytes. Returns bytes read, 0/negative on EOF or error. */
    external fun nativeRead(fd: Int, buffer: ByteArray): Int

    /** Writes all bytes. Returns bytes written or a negative errno. */
    external fun nativeWrite(fd: Int, data: ByteArray): Int

    /** Updates the terminal window size (TIOCSWINSZ). */
    external fun nativeResize(fd: Int, rows: Int, cols: Int)

    /** Waits for the child PID. Returns its exit code (128 + signal if killed). */
    external fun nativeWait(pid: Int): Int

    /** Closes a file descriptor. */
    external fun nativeClose(fd: Int)

    /** Sends a signal to a PID. */
    external fun nativeKill(pid: Int, signal: Int)
}
