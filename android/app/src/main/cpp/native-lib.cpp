#include <jni.h>

extern "C" JNIEXPORT jstring JNICALL
Java_org_dx29_pes2017native_MainActivity_nativeStatus(JNIEnv* env, jclass) {
    constexpr char status[] = "PES2017 Android Native — ARM64 framework initialized";
    return env->NewStringUTF(status);
}
