#define _GNU_SOURCE
#include <jni.h>
#include <errno.h>
#include <fcntl.h>
#include <unistd.h>

/*
 * Fast block pre-allocation for the storage filler file.
 * Returns 0 on success, or a negative errno value on failure.
 */
JNIEXPORT jint JNICALL
Java_com_memexpand_full_FastFill_nativeFallocate(JNIEnv *env, jclass cls,
                                                 jint fd, jint mode,
                                                 jlong offset, jlong length) {
    (void) env;
    (void) cls;
    if (length <= 0) return 0;
    int r = fallocate((int) fd, (int) mode, (off_t) offset, (off_t) length);
    if (r == 0) return 0;
    return errno > 0 ? -errno : -1;
}
