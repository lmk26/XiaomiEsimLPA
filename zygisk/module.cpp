#include <android/log.h>
#include <cstring>
#include <sys/system_properties.h>
#include "zygisk.hpp"
#include "dex.h"

namespace {
bool property(const char *key, const char *value) {
    char buffer[PROP_VALUE_MAX] = {};
    return __system_property_get(key, buffer) > 0 && strcmp(buffer, value) == 0;
}

// The DEX only uses framework classes. Look up MIUI classes later through the
// activity's own loader after the application has been bound.
bool install(JNIEnv *env, jstring process) {
    auto loader = env->FindClass("java/lang/ClassLoader");
    auto memory = env->FindClass("dalvik/system/InMemoryDexClassLoader");
    auto thread = env->FindClass("android/app/ActivityThread");
    if (!loader || !memory || !thread) return false;
    auto system = env->GetStaticMethodID(loader, "getSystemClassLoader", "()Ljava/lang/ClassLoader;");
    auto ctor = env->GetMethodID(memory, "<init>", "(Ljava/nio/ByteBuffer;Ljava/lang/ClassLoader;)V");
    auto load = env->GetMethodID(loader, "loadClass", "(Ljava/lang/String;)Ljava/lang/Class;");
    auto current = env->GetStaticMethodID(thread, "currentApplication", "()Landroid/app/Application;");
    if (!system || !ctor || !load || !current) return false;
    auto parent = env->CallStaticObjectMethod(loader, system);
    if (env->ExceptionCheck() || !parent) return false;
    auto buf = env->NewDirectByteBuffer(dex, sizeof(dex));
    if (!buf) return false;
    auto cl = env->NewObject(memory, ctor, buf, parent);
    if (!cl) return false;
    auto name = env->NewStringUTF("local.esim.Compat");
    if (!name) return false;
    auto entry = static_cast<jclass>(env->CallObjectMethod(cl, load, name));
    if (env->ExceptionCheck() || !entry) return false;
    auto start = env->GetStaticMethodID(entry, "start", "(Ljava/lang/String;Ljava/lang/reflect/Method;)V");
    if (!start) return false;
    auto getter = env->ToReflectedMethod(thread, current, JNI_TRUE);
    if (!getter) return false;
    env->CallStaticVoidMethod(entry, start, process, getter);
    return !env->ExceptionCheck();
}

class K40Module final : public zygisk::ModuleBase {
    zygisk::Api *api = nullptr;
    JNIEnv *env = nullptr;
    bool enabled = false;
public:
    void onLoad(zygisk::Api *a, JNIEnv *e) override { api = a; env = e; }

    void preServerSpecialize(zygisk::ServerSpecializeArgs *) override {
        api->setOption(zygisk::DLCLOSE_MODULE_LIBRARY);
    }

    void preAppSpecialize(zygisk::AppSpecializeArgs *args) override {
        if (args->nice_name && args->uid / 100000 == 0) {
            const char *name = env->GetStringUTFChars(args->nice_name, nullptr);
            if (name) {
                enabled = ((!strcmp(name, "com.android.phone") && args->uid == 1001)
                        || !strcmp(name, "com.miui.euicc"))
                        && property("ro.product.device", "alioth")
                        && property("ro.build.version.sdk", "33")
                        && property("ro.miui.ui.version.name", "V140")
                        && property("ro.vendor.miui.support_esim", "true");
                env->ReleaseStringUTFChars(args->nice_name, name);
            }
        }
        if (!enabled) api->setOption(zygisk::DLCLOSE_MODULE_LIBRARY);
    }

    void postAppSpecialize(const zygisk::AppSpecializeArgs *args) override {
        if (!enabled) return;
        if (!install(env, args->nice_name)) {
            if (env->ExceptionCheck()) env->ExceptionClear();
            __android_log_print(ANDROID_LOG_WARN, "K40LPA", "Could not load compatibility code");
        }
    }
};
}
REGISTER_ZYGISK_MODULE(K40Module)
