#include <jni.h>
#include <stdlib.h>
#include <lame.h>
#define F(name) Java_com_aveonix_app_ui_screens_Mp3_##name

JNIEXPORT jlong JNICALL F(open)(JNIEnv *env, jobject self, jint rate, jint channels, jint kbps) {
    lame_t l = lame_init();
    if (!l) return 0;
    lame_set_in_samplerate(l, rate);
    lame_set_num_channels(l, channels);
    if (channels == 1) lame_set_mode(l, MONO);
    lame_set_brate(l, kbps);
    lame_set_quality(l, 2);
    lame_set_bWriteVbrTag(l, 0);
    if (lame_init_params(l) < 0) { lame_close(l); return 0; }
    return (jlong)(intptr_t)l;
}

static jbyteArray bytes(JNIEnv *env, unsigned char *out, int n) {
    jbyteArray a = (*env)->NewByteArray(env, n < 0 ? 0 : n);
    if (n > 0) (*env)->SetByteArrayRegion(env, a, 0, n, (jbyte *)out);
    free(out);
    return a;
}

JNIEXPORT jbyteArray JNICALL F(encode)(JNIEnv *env, jobject self, jlong h, jshortArray pcm) {
    lame_t l = (lame_t)(intptr_t)h;
    int count = (*env)->GetArrayLength(env, pcm), channels = lame_get_num_channels(l);
    int frames = count / channels, room = frames * 2 + 7200;
    unsigned char *out = malloc(room);
    jshort *in = (*env)->GetShortArrayElements(env, pcm, NULL);
    int n = channels == 2 ? lame_encode_buffer_interleaved(l, in, frames, out, room)
                          : lame_encode_buffer(l, in, in, frames, out, room);
    (*env)->ReleaseShortArrayElements(env, pcm, in, JNI_ABORT);
    return bytes(env, out, n);
}

JNIEXPORT jbyteArray JNICALL F(close)(JNIEnv *env, jobject self, jlong h) {
    lame_t l = (lame_t)(intptr_t)h;
    unsigned char *out = malloc(7200);
    int n = lame_encode_flush(l, out, 7200);
    lame_close(l);
    return bytes(env, out, n);
}
