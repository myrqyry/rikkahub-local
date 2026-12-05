#include <jni.h>
#include <stdint.h>
#include <stddef.h>
typedef struct Pcm Pcm;
extern uint8_t *symphonia_input_alloc_v1(size_t);
extern void symphonia_input_free_v1(uint8_t *, size_t);
extern Pcm *symphonia_pcm_bytes_v1(const uint8_t *, size_t, size_t);
extern void symphonia_pcm_close_v1(Pcm *);
extern const float *symphonia_pcm_data_v1(const Pcm *);
extern size_t symphonia_pcm_len_v1(const Pcm *);
extern uint32_t symphonia_pcm_rate_v1(const Pcm *);
extern size_t symphonia_pcm_channels_v1(const Pcm *);

static void reject(JNIEnv *env) {
    jclass error = (*env)->FindClass(env, "java/lang/IllegalArgumentException");
    if (error) (*env)->ThrowNew(env, error, "Audio decode rejected");
}

JNIEXPORT jobject JNICALL Java_me_rerere_rikkahub_data_rag_NativeAudioDecoder_decode(
    JNIEnv *env, jclass type, jbyteArray input, jint limit) {
    (void)type;
    if (!input || limit <= 0 || limit > 16000000) { reject(env); return NULL; }
    jsize len = (*env)->GetArrayLength(env, input);
    if (len <= 0 || len > 64 * 1024 * 1024) { reject(env); return NULL; }
    uint8_t *bytes = symphonia_input_alloc_v1((size_t)len);
    if (!bytes) { reject(env); return NULL; }
    (*env)->GetByteArrayRegion(env, input, 0, len, (jbyte *)bytes);
    if ((*env)->ExceptionCheck(env)) {
        symphonia_input_free_v1(bytes, (size_t)len);
        return NULL;
    }
    Pcm *pcm = symphonia_pcm_bytes_v1(bytes, (size_t)len, (size_t)limit);
    symphonia_input_free_v1(bytes, (size_t)len);
    if (!pcm) { reject(env); return NULL; }
    jobject result = NULL;
    size_t count = symphonia_pcm_len_v1(pcm);
    size_t channels = symphonia_pcm_channels_v1(pcm);
    uint32_t rate = symphonia_pcm_rate_v1(pcm);
    const float *data = symphonia_pcm_data_v1(pcm);
    if (!data || !count || count > (size_t)limit || !channels || channels > INT32_MAX ||
        count % channels || !rate || rate > INT32_MAX) {
        reject(env); goto done;
    }
    jfloatArray array = (*env)->NewFloatArray(env, (jsize)count);
    if (!array) goto done;
    (*env)->SetFloatArrayRegion(env, array, 0, (jsize)count, data);
    if ((*env)->ExceptionCheck(env)) goto done;
    jclass cls = (*env)->FindClass(env, "me/rerere/rikkahub/data/rag/NativeAudioDecoder$Pcm");
    if (!cls) goto done;
    jmethodID ctor = (*env)->GetMethodID(env, cls, "<init>", "(II[F)V");
    if (!ctor) goto done;
    result = (*env)->NewObject(env, cls, ctor, (jint)rate, (jint)channels, array);
done:
    symphonia_pcm_close_v1(pcm);
    return result;
}
