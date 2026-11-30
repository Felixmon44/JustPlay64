#include <jni.h>
#include <string>
#include <vector>
#include <thread>
#include <atomic>
#include <mutex>
#include <cstring>
#include <dlfcn.h>
#include <SDL.h>
#include <android/log.h>

#define M64P_CORE_PROTOTYPES
#include <api/m64p_common.h>
#include <api/m64p_frontend.h>
#include <api/m64p_types.h>
#include <api/m64p_config.h>

#define LOG_TAG "JustPlay64_Native"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO,  LOG_TAG, __VA_ARGS__)
#define LOGW(...) __android_log_print(ANDROID_LOG_WARN,  LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

// ---------------------------------------------------------------------------
// Declarations of plugin functions
// ---------------------------------------------------------------------------
extern "C" {
    m64p_error rsp_PluginStartup(m64p_dynlib_handle CoreLibHandle, void *Context, void (*DebugCallback)(void *, int, const char *));
    m64p_error audio_PluginStartup(m64p_dynlib_handle CoreLibHandle, void *Context, void (*DebugCallback)(void *, int, const char *));
    m64p_error input_PluginStartup(m64p_dynlib_handle CoreLibHandle, void *Context, void (*DebugCallback)(void *, int, const char *));
    m64p_error gfx_PluginStartup(m64p_dynlib_handle CoreLibHandle, void *Context, void (*DebugCallback)(void *, int, const char *));

    void SetTouchControllerState(uint32_t mask, int8_t xAxis, int8_t yAxis);
}

// ---------------------------------------------------------------------------
// Global state
// ---------------------------------------------------------------------------
static bool              g_coreInitialized = false;
static bool              g_romLoaded       = false;
static std::atomic<bool> g_isEmulating(false);
static std::thread       g_emuThread;
static std::mutex        g_emuMutex;
static std::string       g_romTitle;
static std::string       g_romMd5;

// ---------------------------------------------------------------------------
// Core callbacks
// ---------------------------------------------------------------------------
static void MupenDebugCallback(void* /*ctx*/, int level, const char* message) {
    switch (level) {
        case M64MSG_ERROR:   LOGE("[Core] %s", message); break;
        case M64MSG_WARNING: LOGW("[Core] %s", message); break;
        default:             LOGI("[Core] %s", message); break;
    }
}

static void MupenStateCallback(void* /*ctx*/, m64p_core_param param_type, int new_value) {
    LOGI("[CoreState] param=%d val=%d", param_type, new_value);
}

// ---------------------------------------------------------------------------
// Plugin attachment
// ---------------------------------------------------------------------------
static bool attachPlugins() {
    // 1. RSP HLE (handle 4)
    LOGI("--- Attaching RSP HLE ---");
    rsp_PluginStartup(RTLD_DEFAULT, nullptr, MupenDebugCallback);
    m64p_error rval = CoreAttachPlugin(M64PLUGIN_RSP, (m64p_dynlib_handle)4);
    if (rval != M64ERR_SUCCESS) {
        LOGE("CoreAttachPlugin(RSP) failed: %d", rval);
        return false;
    }
    LOGI("RSP attached OK");

    // 2. Audio SDL (handle 2)
    LOGI("--- Attaching Audio SDL ---");
    audio_PluginStartup(RTLD_DEFAULT, nullptr, MupenDebugCallback);
    rval = CoreAttachPlugin(M64PLUGIN_AUDIO, (m64p_dynlib_handle)2);
    if (rval != M64ERR_SUCCESS) {
        LOGE("CoreAttachPlugin(AUDIO) failed: %d", rval);
        return false;
    }
    LOGI("Audio attached OK");

    // 3. Input SDL (handle 3)
    LOGI("--- Attaching Input SDL ---");
    input_PluginStartup(RTLD_DEFAULT, nullptr, MupenDebugCallback);
    rval = CoreAttachPlugin(M64PLUGIN_INPUT, (m64p_dynlib_handle)3);
    if (rval != M64ERR_SUCCESS) {
        LOGE("CoreAttachPlugin(INPUT) failed: %d", rval);
        return false;
    }
    LOGI("Input attached OK");

    // 4. Video Rice (handle 1)
    LOGI("--- Attaching Video Rice ---");
    gfx_PluginStartup(RTLD_DEFAULT, nullptr, MupenDebugCallback);
    rval = CoreAttachPlugin(M64PLUGIN_GFX, (m64p_dynlib_handle)1);
    if (rval != M64ERR_SUCCESS) {
        LOGE("CoreAttachPlugin(GFX) failed: %d", rval);
        return false;
    }
    LOGI("Video Rice attached OK");

    return true;
}

// ---------------------------------------------------------------------------
// Core init
// ---------------------------------------------------------------------------
static bool initCoreInternal(const char* configDir, const char* dataDir) {
    std::lock_guard<std::mutex> lock(g_emuMutex);
    if (g_coreInitialized) return true;

    int v0 = 0, v1 = 0, v2 = 0, v3 = 0;
    CoreGetAPIVersions(&v0, &v1, &v2, &v3);
    LOGI("Core API: %08X", v0);

    m64p_error err = CoreStartup(
            0x020106, configDir, dataDir,
            nullptr, MupenDebugCallback,
            nullptr, MupenStateCallback);
    if (err != M64ERR_SUCCESS) {
        LOGE("CoreStartup failed: %d", err);
        return false;
    }

    g_coreInitialized = true;
    LOGI("CoreStartup OK");
    return true;
}

// ---------------------------------------------------------------------------
// ROM loading
// ---------------------------------------------------------------------------
static bool loadRomInternal(const char* romPath) {
    std::lock_guard<std::mutex> lock(g_emuMutex);

    if (!g_coreInitialized) { LOGE("Core not initialized"); return false; }
    if (g_isEmulating.load()) { LOGE("Cannot load ROM while emulating"); return false; }

    if (g_romLoaded) {
        CoreDoCommand(M64CMD_ROM_CLOSE, 0, nullptr);
        g_romLoaded = false;
        g_romTitle.clear();
        g_romMd5.clear();
    }

    FILE* f = fopen(romPath, "rb");
    if (!f) { LOGE("Cannot open: %s", romPath); return false; }

    fseek(f, 0, SEEK_END);
    long fileSize = ftell(f);
    fseek(f, 0, SEEK_SET);

    if (fileSize <= 4096) { LOGE("ROM too small: %ld", fileSize); fclose(f); return false; }

    std::vector<unsigned char> buf(fileSize);
    size_t n = fread(buf.data(), 1, fileSize, f);
    fclose(f);

    if (n != static_cast<size_t>(fileSize)) {
        LOGE("Short read: %zu / %ld", n, fileSize);
        return false;
    }

    m64p_error err = CoreDoCommand(M64CMD_ROM_OPEN, static_cast<int>(fileSize), buf.data());
    if (err != M64ERR_SUCCESS) { LOGE("ROM_OPEN failed: %d", err); return false; }

    g_romLoaded = true;

    m64p_rom_settings settings;
    memset(&settings, 0, sizeof(settings));
    if (CoreDoCommand(M64CMD_ROM_GET_SETTINGS, sizeof(settings), &settings) == M64ERR_SUCCESS) {
        g_romTitle = settings.goodname;
        g_romMd5   = settings.MD5;
        LOGI("ROM: '%s' (MD5: %s)", g_romTitle.c_str(), g_romMd5.c_str());
    }

    if (g_romTitle.empty()) {
        m64p_rom_header header;
        memset(&header, 0, sizeof(header));
        if (CoreDoCommand(M64CMD_ROM_GET_HEADER, sizeof(header), &header) == M64ERR_SUCCESS) {
            char name[21] = {0};
            memcpy(name, header.Name, 20);
            g_romTitle = name;
        }
    }

    LOGI("ROM loaded: %s", g_romTitle.c_str());
    return true;
}

// ---------------------------------------------------------------------------
// Emulation start / stop
// ---------------------------------------------------------------------------
static bool startEmulationInternal() {
    std::lock_guard<std::mutex> lock(g_emuMutex);

    if (!g_romLoaded) { LOGE("No ROM loaded"); return false; }
    if (g_isEmulating.load()) { LOGI("Already emulating"); return true; }

    if (g_emuThread.joinable()) g_emuThread.join();

    if (!attachPlugins()) {
        LOGE("Plugin attachment failed");
        return false;
    }

    g_isEmulating.store(true);
    g_emuThread = std::thread([]() {
        LOGI("Emu thread started");
        m64p_error err = CoreDoCommand(M64CMD_EXECUTE, 0, nullptr);
        LOGI("Emu thread done: %d", err);
        g_isEmulating.store(false);
    });

    return true;
}

static bool stopEmulationInternal() {
    if (g_isEmulating.load()) {
        LOGI("Stopping...");
        CoreDoCommand(M64CMD_STOP, 0, nullptr);
    }
    if (g_emuThread.joinable()) g_emuThread.join();
    g_isEmulating.store(false);
    LOGI("Stopped");
    return true;
}

// ---------------------------------------------------------------------------
// Save state / Load state / Speed
// ---------------------------------------------------------------------------
static bool saveStateInternal(const char* filepath) {
    if (!g_isEmulating.load()) return false;
    m64p_error err = CoreDoCommand(M64CMD_STATE_SAVE, 1, (void*)filepath);
    return err == M64ERR_SUCCESS;
}

static bool loadStateInternal(const char* filepath) {
    if (!g_isEmulating.load()) return false;
    m64p_error err = CoreDoCommand(M64CMD_STATE_LOAD, 1, (void*)filepath);
    return err == M64ERR_SUCCESS;
}

static bool setSpeedInternal(int speedFactor) {
    int percentage = speedFactor * 100;
    m64p_error err = CoreDoCommand(M64CMD_CORE_STATE_SET, M64CORE_SPEED_FACTOR, &percentage);
    return err == M64ERR_SUCCESS;
}

// ---------------------------------------------------------------------------
// Status helper
// ---------------------------------------------------------------------------
static std::string getStatusMessage() {
    int v0 = 0, v1 = 0, v2 = 0, v3 = 0;
    CoreGetAPIVersions(&v0, &v1, &v2, &v3);
    const char* rev = SDL_GetRevision();
    return "JustPlay64 OK | CoreAPI: " + std::to_string(v0) +
           " | SDL: " + (rev ? rev : "unknown");
}

// ---------------------------------------------------------------------------
// JNI exports
// ---------------------------------------------------------------------------
extern "C" {

JNIEXPORT jstring JNICALL
Java_com_justplay64_android_MainActivity_stringFromJNI(JNIEnv* env, jobject) {
    return env->NewStringUTF(getStatusMessage().c_str());
}

JNIEXPORT jstring JNICALL
Java_com_justplay64_android_ui_viewmodel_EmulatorViewModel_stringFromJNI(JNIEnv* env, jobject) {
    return env->NewStringUTF(getStatusMessage().c_str());
}

JNIEXPORT jboolean JNICALL
Java_com_justplay64_android_ui_viewmodel_EmulatorViewModel_nativeInitCore(
        JNIEnv* env, jobject,
        jstring jConfigDir, jstring jDataDir) {
    const char* cfg  = env->GetStringUTFChars(jConfigDir, nullptr);
    const char* data = env->GetStringUTFChars(jDataDir,   nullptr);
    bool result = initCoreInternal(cfg, data);
    env->ReleaseStringUTFChars(jConfigDir, cfg);
    env->ReleaseStringUTFChars(jDataDir,   data);
    return result ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_justplay64_android_ui_viewmodel_EmulatorViewModel_nativeLoadRom(
        JNIEnv* env, jobject, jstring jPath) {
    const char* path = env->GetStringUTFChars(jPath, nullptr);
    bool result = loadRomInternal(path);
    env->ReleaseStringUTFChars(jPath, path);
    return result ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jstring JNICALL
Java_com_justplay64_android_ui_viewmodel_EmulatorViewModel_nativeGetRomTitle(
        JNIEnv* env, jobject) {
    return env->NewStringUTF(g_romTitle.c_str());
}

JNIEXPORT jboolean JNICALL
Java_com_justplay64_android_ui_viewmodel_EmulatorViewModel_nativeStartEmulation(
        JNIEnv* env, jobject) {
    return startEmulationInternal() ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_justplay64_android_ui_viewmodel_EmulatorViewModel_nativeStopEmulation(
        JNIEnv* env, jobject) {
    return stopEmulationInternal() ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_justplay64_android_ui_viewmodel_EmulatorViewModel_nativeSetControllerState(
        JNIEnv*, jobject, jint buttonMask, jint xAxis, jint yAxis) {
    SetTouchControllerState(static_cast<uint32_t>(buttonMask),
                            static_cast<int8_t>(xAxis),
                            static_cast<int8_t>(yAxis));
}

JNIEXPORT jboolean JNICALL
Java_com_justplay64_android_ui_viewmodel_EmulatorViewModel_nativeSaveState(
        JNIEnv* env, jobject, jstring jPath) {
    const char* path = env->GetStringUTFChars(jPath, nullptr);
    bool result = saveStateInternal(path);
    env->ReleaseStringUTFChars(jPath, path);
    return result ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_justplay64_android_ui_viewmodel_EmulatorViewModel_nativeLoadState(
        JNIEnv* env, jobject, jstring jPath) {
    const char* path = env->GetStringUTFChars(jPath, nullptr);
    bool result = loadStateInternal(path);
    env->ReleaseStringUTFChars(jPath, path);
    return result ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_justplay64_android_ui_viewmodel_EmulatorViewModel_nativeSetSpeed(
        JNIEnv*, jobject, jint speedFactor) {
    return setSpeedInternal(speedFactor) ? JNI_TRUE : JNI_FALSE;
}

} // extern "C"
