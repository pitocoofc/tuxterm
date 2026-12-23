// ptybridge.c - JNI bridge that starts a command inside a pseudo terminal.
//
// Android's bionic libc provides forkpty()/openpty() since API 23 (see <pty.h>),
// so no external library is needed. The child gets a real TTY (line editing,
// job control, signals, colours), which is what interactive Linux tools expect.

#include <jni.h>
#include <errno.h>
#include <fcntl.h>
#include <pty.h>
#include <signal.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/ioctl.h>
#include <sys/wait.h>
#include <termios.h>
#include <unistd.h>

static char **to_string_array(JNIEnv *env, jobjectArray array) {
    if (array == NULL) {
        return NULL;
    }
    jsize len = (*env)->GetArrayLength(env, array);
    char **out = (char **) calloc((size_t) len + 1, sizeof(char *));
    if (out == NULL) {
        return NULL;
    }
    for (jsize i = 0; i < len; i++) {
        jstring s = (jstring) (*env)->GetObjectArrayElement(env, array, i);
        if (s == NULL) {
            continue;
        }
        const char *utf = (*env)->GetStringUTFChars(env, s, NULL);
        if (utf != NULL) {
            out[i] = strdup(utf);
            (*env)->ReleaseStringUTFChars(env, s, utf);
        }
        (*env)->DeleteLocalRef(env, s);
    }
    return out;
}

static void free_string_array(char **arr) {
    if (arr == NULL) {
        return;
    }
    for (int i = 0; arr[i] != NULL; i++) {
        free(arr[i]);
    }
    free(arr);
}

JNIEXPORT jint JNICALL
Java_com_pitocoofc_tuxterm_NativePty_nativeOpen(JNIEnv *env, jobject thiz,
        jint rows, jint cols, jobjectArray argvArray, jobjectArray envArray,
        jstring cwdString, jintArray pidOut) {
    (void) thiz;

    if (argvArray == NULL || envArray == NULL || cwdString == NULL || pidOut == NULL) {
        return -EINVAL;
    }
    if ((*env)->GetArrayLength(env, pidOut) < 1) {
        return -EINVAL;
    }

    char **argv = to_string_array(env, argvArray);
    char **envp = to_string_array(env, envArray);
    const char *cwd = (*env)->GetStringUTFChars(env, cwdString, NULL);

    if (argv == NULL || argv[0] == NULL || envp == NULL || cwd == NULL) {
        if (cwd != NULL) {
            (*env)->ReleaseStringUTFChars(env, cwdString, cwd);
        }
        free_string_array(argv);
        free_string_array(envp);
        return -ENOMEM;
    }

    struct winsize ws;
    memset(&ws, 0, sizeof(ws));
    ws.ws_row = (unsigned short) (rows > 0 ? rows : 24);
    ws.ws_col = (unsigned short) (cols > 0 ? cols : 80);

    int master = -1;
    pid_t pid = forkpty(&master, NULL, NULL, &ws);
    if (pid < 0) {
        int err = errno;
        (*env)->ReleaseStringUTFChars(env, cwdString, cwd);
        free_string_array(argv);
        free_string_array(envp);
        return -err;
    }

    if (pid == 0) {
        // Child: a real file descriptor leak is harmless here, close inherited fds.
        for (int fd = 3; fd < 256; fd++) {
            close(fd);
        }
        if (chdir(cwd) != 0) {
            // Keep going: the caller's working directory is only a fallback.
        }
        execve(argv[0], argv, envp);

        char msg[300];
        int n = snprintf(msg, sizeof(msg), "tuxterm: execve(%s) failed: %s\r\n",
                         argv[0], strerror(errno));
        if (n > 0) {
            ssize_t ignored = write(2, msg, (size_t) n);
            (void) ignored;
        }
        _exit(127);
    }

    jint value = (jint) pid;
    (*env)->SetIntArrayRegion(env, pidOut, 0, 1, &value);

    (*env)->ReleaseStringUTFChars(env, cwdString, cwd);
    free_string_array(argv);
    free_string_array(envp);
    return master;
}

JNIEXPORT jint JNICALL
Java_com_pitocoofc_tuxterm_NativePty_nativeRead(JNIEnv *env, jobject thiz,
        jint fd, jbyteArray buffer) {
    (void) thiz;
    if (buffer == NULL) {
        return -EINVAL;
    }
    jsize len = (*env)->GetArrayLength(env, buffer);
    if (len <= 0) {
        return 0;
    }
    jbyte *bytes = (*env)->GetByteArrayElements(env, buffer, NULL);
    if (bytes == NULL) {
        return -ENOMEM;
    }

    ssize_t n;
    do {
        n = read(fd, bytes, (size_t) len);
    } while (n < 0 && errno == EINTR);

    int err = (n < 0) ? errno : 0;
    (*env)->ReleaseByteArrayElements(env, buffer, bytes, 0);
    return (n < 0) ? -err : (jint) n;
}

JNIEXPORT jint JNICALL
Java_com_pitocoofc_tuxterm_NativePty_nativeWrite(JNIEnv *env, jobject thiz,
        jint fd, jbyteArray data) {
    (void) thiz;
    if (data == NULL) {
        return -EINVAL;
    }
    jsize len = (*env)->GetArrayLength(env, data);
    if (len <= 0) {
        return 0;
    }
    jbyte *bytes = (*env)->GetByteArrayElements(env, data, NULL);
    if (bytes == NULL) {
        return -ENOMEM;
    }

    ssize_t total = 0;
    while (total < len) {
        ssize_t n = write(fd, bytes + total, (size_t) (len - total));
        if (n < 0) {
            if (errno == EINTR) {
                continue;
            }
            int err = errno;
            (*env)->ReleaseByteArrayElements(env, data, bytes, 0);
            return -err;
        }
        if (n == 0) {
            break;
        }
        total += n;
    }

    (*env)->ReleaseByteArrayElements(env, data, bytes, 0);
    return (jint) total;
}

JNIEXPORT void JNICALL
Java_com_pitocoofc_tuxterm_NativePty_nativeResize(JNIEnv *env, jobject thiz,
        jint fd, jint rows, jint cols) {
    (void) env;
    (void) thiz;
    struct winsize ws;
    memset(&ws, 0, sizeof(ws));
    ws.ws_row = (unsigned short) (rows > 0 ? rows : 24);
    ws.ws_col = (unsigned short) (cols > 0 ? cols : 80);
    ioctl(fd, TIOCSWINSZ, &ws);
}

JNIEXPORT jint JNICALL
Java_com_pitocoofc_tuxterm_NativePty_nativeWait(JNIEnv *env, jobject thiz, jint pid) {
    (void) env;
    (void) thiz;
    int status = 0;
    pid_t r;
    do {
        r = waitpid((pid_t) pid, &status, 0);
    } while (r < 0 && errno == EINTR);

    if (r < 0) {
        return -1;
    }
    if (WIFEXITED(status)) {
        return WEXITSTATUS(status);
    }
    if (WIFSIGNALED(status)) {
        return 128 + WTERMSIG(status);
    }
    return 0;
}

JNIEXPORT void JNICALL
Java_com_pitocoofc_tuxterm_NativePty_nativeClose(JNIEnv *env, jobject thiz, jint fd) {
    (void) env;
    (void) thiz;
    close(fd);
}

JNIEXPORT void JNICALL
Java_com_pitocoofc_tuxterm_NativePty_nativeKill(JNIEnv *env, jobject thiz, jint pid, jint sig) {
    (void) env;
    (void) thiz;
    if (pid > 0) {
        kill((pid_t) pid, sig);
    }
}
