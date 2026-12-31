/**
 * @file scene3d_xc_plugin.cpp
 * @brief libscene3d_xc.so：XComponent OnFrame → scene3d_ohos_bridge_*（dlsym）。
 * 禁止直调 kmp_wgpu_*。
 */
#include "scene3d_ohos_bridge.h"
#include "scene3d_xc_host.h"

#include <ace/xcomponent/native_interface_xcomponent.h>
#include <hilog/log.h>
#include <napi/native_api.h>
#include <native_window/external_window.h>

#include <algorithm>
#include <cmath>
#include <cstring>
#include <mutex>
#include <string>
#include <vector>

#undef LOG_DOMAIN
#undef LOG_TAG
#define LOG_DOMAIN 0x3300
#define LOG_TAG "Scene3dXc"

namespace {

constexpr double kNsPerSec = 1e9;

Scene3dOhosBridgeApi g_bridgeApi {};
bool g_bridgeResolved = false;

bool EnsureBridgeResolved()
{
    if (g_bridgeResolved) {
        return true;
    }
    g_bridgeResolved = Scene3dOhosBridgeResolve(&g_bridgeApi);
    return g_bridgeResolved;
}

const Scene3dOhosBridgeApi &Bridge()
{
    return g_bridgeApi;
}

bool NapiOk(napi_status status)
{
    return status == napi_ok;
}

bool ReadUtf8Arg(napi_env env, napi_value arg, std::string &out)
{
    out.clear();
    if (arg == nullptr) {
        return false;
    }
    napi_valuetype t = napi_undefined;
    if (!NapiOk(napi_typeof(env, arg, &t)) || t != napi_string) {
        return false;
    }
    size_t length = 0;
    if (!NapiOk(napi_get_value_string_utf8(env, arg, nullptr, 0, &length))) {
        return false;
    }
    std::vector<char> buf(length + 1, '\0');
    size_t written = 0;
    if (!NapiOk(napi_get_value_string_utf8(env, arg, buf.data(), buf.size(), &written))) {
        return false;
    }
    out.assign(buf.data(), written);
    return true;
}

void FireJsObject(napi_env env, napi_ref ref, napi_value payload)
{
    if (env == nullptr || ref == nullptr || payload == nullptr) {
        return;
    }
    napi_value cb = nullptr;
    if (!NapiOk(napi_get_reference_value(env, ref, &cb)) || cb == nullptr) {
        return;
    }
    napi_valuetype t = napi_undefined;
    if (!NapiOk(napi_typeof(env, cb, &t)) || t != napi_function) {
        return;
    }
    napi_value undefined = nullptr;
    napi_get_undefined(env, &undefined);
    napi_value result = nullptr;
    napi_call_function(env, undefined, cb, 1, &payload, &result);
}

void FireError(Scene3dXcHost &host, const char *code, const char *message)
{
    OH_LOG_ERROR(LOG_APP, "FireError %{public}s: %{public}s", code != nullptr ? code : "",
                 message != nullptr ? message : "");
    if (host.deferJs) {
        host.pendingError = true;
        host.pendingErrCode = code != nullptr ? code : "";
        host.pendingErrMsg = message != nullptr ? message : "";
        return;
    }
    if (host.env == nullptr || host.onErrorRef == nullptr) {
        return;
    }
    napi_value obj = nullptr;
    if (!NapiOk(napi_create_object(host.env, &obj))) {
        return;
    }
    napi_value codeV = nullptr;
    napi_value msgV = nullptr;
    napi_create_string_utf8(host.env, code != nullptr ? code : "", NAPI_AUTO_LENGTH, &codeV);
    napi_create_string_utf8(host.env, message != nullptr ? message : "", NAPI_AUTO_LENGTH, &msgV);
    napi_set_named_property(host.env, obj, "code", codeV);
    napi_set_named_property(host.env, obj, "message", msgV);
    FireJsObject(host.env, host.onErrorRef, obj);
}

void FireReady(Scene3dXcHost &host, const char *backend)
{
    if (host.deferJs) {
        host.pendingReady = true;
        host.pendingReadyBackend = backend != nullptr ? backend : "wgpu-m0";
        return;
    }
    if (host.env == nullptr || host.onReadyRef == nullptr) {
        return;
    }
    napi_value obj = nullptr;
    if (!NapiOk(napi_create_object(host.env, &obj))) {
        return;
    }
    napi_value backendV = nullptr;
    napi_create_string_utf8(host.env, backend != nullptr ? backend : "wgpu-m0", NAPI_AUTO_LENGTH, &backendV);
    napi_set_named_property(host.env, obj, "backend", backendV);
    FireJsObject(host.env, host.onReadyRef, obj);
}

void SyncPerfEnabled(Scene3dXcHost &host)
{
    if (host.sessionHandle == 0 || !EnsureBridgeResolved() || Bridge().setPerfEnabled == nullptr) {
        return;
    }
    const int32_t enabled = host.onPerfRef != nullptr ? 1 : 0;
    Bridge().setPerfEnabled(host.sessionHandle, enabled);
}

void FirePick(Scene3dXcHost &host, const char *nodeName, float distance, float x, float y, float z)
{
    if (host.env == nullptr || host.onPickRef == nullptr) {
        return;
    }
    napi_value obj = nullptr;
    if (!NapiOk(napi_create_object(host.env, &obj))) {
        return;
    }
    napi_value nameV = nullptr;
    napi_value distV = nullptr;
    napi_value xV = nullptr;
    napi_value yV = nullptr;
    napi_value zV = nullptr;
    napi_create_string_utf8(host.env, nodeName != nullptr ? nodeName : "", NAPI_AUTO_LENGTH, &nameV);
    napi_create_double(host.env, static_cast<double>(distance), &distV);
    napi_create_double(host.env, static_cast<double>(x), &xV);
    napi_create_double(host.env, static_cast<double>(y), &yV);
    napi_create_double(host.env, static_cast<double>(z), &zV);
    napi_set_named_property(host.env, obj, "nodeName", nameV);
    napi_set_named_property(host.env, obj, "distance", distV);
    napi_set_named_property(host.env, obj, "x", xV);
    napi_set_named_property(host.env, obj, "y", yV);
    napi_set_named_property(host.env, obj, "z", zV);
    FireJsObject(host.env, host.onPickRef, obj);
}

void FirePerf(Scene3dXcHost &host, float fps, float frameMs, int32_t drawCalls, int32_t tris)
{
    if (host.env == nullptr || host.onPerfRef == nullptr) {
        return;
    }
    napi_value obj = nullptr;
    if (!NapiOk(napi_create_object(host.env, &obj))) {
        return;
    }
    napi_value fpsV = nullptr;
    napi_value msV = nullptr;
    napi_value drawsV = nullptr;
    napi_value trisV = nullptr;
    napi_create_double(host.env, static_cast<double>(fps), &fpsV);
    napi_create_double(host.env, static_cast<double>(frameMs), &msV);
    napi_create_int32(host.env, drawCalls, &drawsV);
    napi_create_int32(host.env, tris, &trisV);
    napi_set_named_property(host.env, obj, "fps", fpsV);
    napi_set_named_property(host.env, obj, "frameMs", msV);
    napi_set_named_property(host.env, obj, "drawCalls", drawsV);
    napi_set_named_property(host.env, obj, "triangleApprox", trisV);
    FireJsObject(host.env, host.onPerfRef, obj);
}

void PollPerf(Scene3dXcHost &host)
{
    if (host.onPerfRef == nullptr || host.sessionHandle == 0 || Bridge().takePerf == nullptr) {
        return;
    }
    float fps = 0.f;
    float frameMs = 0.f;
    int32_t drawCalls = 0;
    int32_t tris = 0;
    if (Bridge().takePerf(host.sessionHandle, &fps, &frameMs, &drawCalls, &tris) == 1) {
        FirePerf(host, fps, frameMs, drawCalls, tris);
    }
}

void FlushDeferredJs(Scene3dXcHost &host)
{
    host.deferJs = false;
    if (host.pendingReady) {
        host.pendingReady = false;
        const std::string backend = host.pendingReadyBackend;
        FireReady(host, backend.c_str());
    }
    if (host.pendingError) {
        host.pendingError = false;
        const std::string code = host.pendingErrCode;
        const std::string msg = host.pendingErrMsg;
        FireError(host, code.c_str(), msg.c_str());
    }
}

void GetSurfaceSize(Scene3dXcHost &host, void *window, uint32_t &outW, uint32_t &outH)
{
    uint64_t width = 1;
    uint64_t height = 1;
    if (host.component != nullptr && window != nullptr) {
        OH_NativeXComponent_GetXComponentSize(host.component, window, &width, &height);
    }
    outW = static_cast<uint32_t>(std::max<uint64_t>(1, width));
    outH = static_cast<uint32_t>(std::max<uint64_t>(1, height));
    if (window != nullptr) {
        auto *nw = reinterpret_cast<OHNativeWindow *>(window);
        const int32_t code = OH_NativeWindow_NativeWindowHandleOpt(
            nw, SET_BUFFER_GEOMETRY, static_cast<int32_t>(outW), static_cast<int32_t>(outH));
        if (code != 0) {
            OH_LOG_WARN(LOG_APP,
                        "SET_BUFFER_GEOMETRY %{public}ux%{public}u failed code=%{public}d",
                        outW, outH, code);
        }
    }
}

void UnregisterFrame(Scene3dXcHost &host)
{
    if (host.component != nullptr && host.frameRegistered) {
        OH_NativeXComponent_UnregisterOnFrameCallback(host.component);
        host.frameRegistered = false;
    }
}

void DestroySession(Scene3dXcHost &host)
{
    UnregisterFrame(host);
    if (host.sessionHandle != 0 && EnsureBridgeResolved() && Bridge().destroy != nullptr) {
        Bridge().destroy(host.sessionHandle);
    }
    host.sessionHandle = 0;
}

void EnsureFrameRegistered(Scene3dXcHost &host);

void StartSessionIfNeeded(Scene3dXcHost &host, void *window)
{
    if (window == nullptr) {
        FireError(host, "BLOCKED", "OHNativeWindow null");
        return;
    }
    if (host.sessionHandle != 0) {
        return;
    }
    if (!EnsureBridgeResolved()) {
        FireError(host, "BLOCKED",
                  "scene3d_ohos_bridge unresolved (libshared not loaded / missing @CName)");
        host.blockedNotified = true;
        return;
    }

    uint32_t w = 1;
    uint32_t h = 1;
    GetSurfaceSize(host, window, w, h);
    OH_LOG_INFO(LOG_APP, "StartSession size=%{public}u x %{public}u contentIdLen=%{public}zu", w, h,
                host.contentId.size());

    int64_t handle = Bridge().create(window, static_cast<int32_t>(w), static_cast<int32_t>(h));
    if (handle == 0) {
        char createErr[512] = {0};
        Bridge().lastCreateError(createErr, static_cast<int32_t>(sizeof(createErr)));
        const char *msg = createErr[0] ? createErr : "scene3d_ohos_bridge_create failed";
        FireError(host, "CREATE_FAILED", msg);
        host.blockedNotified = true;
        FireReady(host, "wgpu-blocked");
        return;
    }
    host.sessionHandle = handle;
    host.nativeWindow = window;
    OH_LOG_INFO(LOG_APP, "StartSession ok handle=%{public}lld", static_cast<long long>(handle));

    char backendBuf[64] = {0};
    Bridge().backendId(handle, backendBuf, static_cast<int32_t>(sizeof(backendBuf)));
    const char *backend = backendBuf[0] != '\0' ? backendBuf : "wgpu-m0";

    SyncPerfEnabled(host);
    EnsureFrameRegistered(host);
    if (!host.readyFired) {
        host.readyFired = true;
        host.blockedNotified = false;
        FireReady(host, backend);
    }
}

void OnFramePump(OH_NativeXComponent *component, uint64_t timestamp, uint64_t /*targetTimestamp*/)
{
    char idBuf[OH_XCOMPONENT_ID_LEN_MAX + 1] = {0};
    uint64_t idSize = OH_XCOMPONENT_ID_LEN_MAX + 1;
    if (OH_NativeXComponent_GetXComponentId(component, idBuf, &idSize) != OH_NATIVEXCOMPONENT_RESULT_SUCCESS) {
        return;
    }
    std::lock_guard<std::mutex> lock(Scene3dXcMutex());
    auto &map = Scene3dXcHosts();
    auto it = map.find(idBuf);
    if (it == map.end()) {
        OH_LOG_WARN(LOG_APP, "OnFrame: host missing id=%{public}s", idBuf);
        return;
    }
    Scene3dXcHost &host = it->second;
    host.frameCount += 1;
    const bool logFrame = host.frameCount <= 3 || (host.frameCount % 60) == 0;
    if (!host.playing || host.sessionHandle == 0 || host.contentId.empty()) {
        if (logFrame) {
            OH_LOG_WARN(LOG_APP,
                        "OnFrame skip#%{public}llu playing=%{public}d session=%{public}lld contentLen=%{public}zu",
                        static_cast<unsigned long long>(host.frameCount), host.playing ? 1 : 0,
                        static_cast<long long>(host.sessionHandle), host.contentId.size());
        }
        return;
    }
    if (!EnsureBridgeResolved()) {
        return;
    }

    float dt = 1.0f / 60.0f;
    if (host.lastFrameTsNs != 0 && timestamp > host.lastFrameTsNs) {
        dt = static_cast<float>(static_cast<double>(timestamp - host.lastFrameTsNs) / kNsPerSec);
        if (dt > 0.1f) {
            dt = 0.1f;
        }
        if (dt < 0.f) {
            dt = 1.0f / 60.0f;
        }
    }
    host.lastFrameTsNs = timestamp;

    const int tickOk = Bridge().tick(host.sessionHandle, host.contentId.c_str(), dt);
    if (logFrame) {
        char tickErr[256] = {0};
        if (Bridge().lastTickError != nullptr) {
            Bridge().lastTickError(tickErr, static_cast<int32_t>(sizeof(tickErr)));
        }
        OH_LOG_INFO(LOG_APP, "OnFrame#%{public}llu tick=%{public}d err=%{public}s",
                    static_cast<unsigned long long>(host.frameCount), tickOk,
                    tickErr[0] ? tickErr : "-");
    }
    if (tickOk == 0) {
        char tickErr[512] = {0};
        if (Bridge().lastTickError != nullptr) {
            Bridge().lastTickError(tickErr, static_cast<int32_t>(sizeof(tickErr)));
        }
        if (!host.blockedNotified) {
            host.blockedNotified = true;
            FireError(host, "RENDER_FAILED",
                      tickErr[0] ? tickErr : "scene3d_ohos_bridge_tick failed");
        }
    } else {
        PollPerf(host);
    }
}

void EnsureFrameRegistered(Scene3dXcHost &host)
{
    if (host.component == nullptr || host.frameRegistered) {
        return;
    }
    const int32_t rc = OH_NativeXComponent_RegisterOnFrameCallback(host.component, OnFramePump);
    if (rc != OH_NATIVEXCOMPONENT_RESULT_SUCCESS) {
        OH_LOG_ERROR(LOG_APP, "RegisterOnFrameCallback failed rc=%{public}d", static_cast<int>(rc));
        return;
    }
    host.frameRegistered = true;
    OH_LOG_INFO(LOG_APP, "RegisterOnFrameCallback ok");
    OH_NativeXComponent_ExpectedRateRange range {};
    range.min = 1;
    range.max = 120;
    range.expected = 60;
    OH_NativeXComponent_SetExpectedFrameRateRange(host.component, &range);
}

std::string ReadXcId(OH_NativeXComponent *component)
{
    char idBuf[OH_XCOMPONENT_ID_LEN_MAX + 1] = {0};
    uint64_t idSize = OH_XCOMPONENT_ID_LEN_MAX + 1;
    if (OH_NativeXComponent_GetXComponentId(component, idBuf, &idSize) != OH_NATIVEXCOMPONENT_RESULT_SUCCESS) {
        return {};
    }
    return std::string(idBuf);
}

void OnSurfaceCreated(OH_NativeXComponent *component, void *window)
{
    std::string id = ReadXcId(component);
    if (id.empty()) {
        OH_LOG_ERROR(LOG_APP, "OnSurfaceCreated: empty id");
        return;
    }
    std::unique_lock<std::mutex> lock(Scene3dXcMutex());
    Scene3dXcHost &host = Scene3dXcEnsure(id);
    host.component = component;
    host.nativeWindow = window;
    host.deferJs = true;
    StartSessionIfNeeded(host, window);
    lock.unlock();
    FlushDeferredJs(host);
}

void OnSurfaceChanged(OH_NativeXComponent *component, void *window)
{
    std::string id = ReadXcId(component);
    if (id.empty()) {
        return;
    }
    std::lock_guard<std::mutex> lock(Scene3dXcMutex());
    auto it = Scene3dXcHosts().find(id);
    if (it == Scene3dXcHosts().end()) {
        return;
    }
    Scene3dXcHost &host = it->second;
    host.component = component;
    host.nativeWindow = window;

    uint32_t w = 1;
    uint32_t h = 1;
    GetSurfaceSize(host, window, w, h);

    if (host.sessionHandle == 0) {
        StartSessionIfNeeded(host, window);
        return;
    }
    if (EnsureBridgeResolved()) {
        Bridge().resize(host.sessionHandle, static_cast<int32_t>(w), static_cast<int32_t>(h));
    }
}

void OnSurfaceDestroyed(OH_NativeXComponent *component, void * /*window*/)
{
    std::string id = ReadXcId(component);
    if (id.empty()) {
        return;
    }
    std::lock_guard<std::mutex> lock(Scene3dXcMutex());
    auto it = Scene3dXcHosts().find(id);
    if (it == Scene3dXcHosts().end()) {
        return;
    }
    DestroySession(it->second);
    it->second.component = nullptr;
    it->second.nativeWindow = nullptr;
    it->second.readyFired = false;
}

/**
 * 配 libraryname 时 ArkTS onTouch 不触发；触摸仅走本回调。
 * 语义对齐 Android：单指轨道、双指捏合 + 平移；短触 onPick。
 */
void DispatchTouchEvent(OH_NativeXComponent *component, void *window)
{
    if (component == nullptr) {
        return;
    }
    OH_NativeXComponent_TouchEvent touchEvent;
    std::memset(&touchEvent, 0, sizeof(touchEvent));
    if (OH_NativeXComponent_GetTouchEvent(component, window, &touchEvent) !=
        OH_NATIVEXCOMPONENT_RESULT_SUCCESS) {
        return;
    }
    std::string id = ReadXcId(component);
    if (id.empty()) {
        return;
    }
    std::lock_guard<std::mutex> lock(Scene3dXcMutex());
    auto it = Scene3dXcHosts().find(id);
    if (it == Scene3dXcHosts().end()) {
        return;
    }
    Scene3dXcHost &host = it->second;
    if (host.contentId.empty() || !EnsureBridgeResolved()) {
        return;
    }
    const char *cid = host.contentId.c_str();
    const uint32_t n = touchEvent.numPoints;
    constexpr float kTapSlopPx = 12.f;
    auto pointXY = [&](uint32_t i, float &ox, float &oy) {
        if (i < n && i < OH_NATIVE_XCOMPONENT_MAX_TOUCH_POINTS_NUMBER) {
            ox = touchEvent.touchPoints[i].x;
            oy = touchEvent.touchPoints[i].y;
        } else {
            ox = touchEvent.x;
            oy = touchEvent.y;
        }
    };

    switch (touchEvent.type) {
        case OH_NATIVEXCOMPONENT_DOWN: {
            host.touchNumPoints = n > 0 ? n : 1u;
            float x0 = 0.f;
            float y0 = 0.f;
            pointXY(0, x0, y0);
            host.touchLastX = x0;
            host.touchLastY = y0;
            host.touchDownX = x0;
            host.touchDownY = y0;
            host.touchDragged = false;
            if (host.touchNumPoints >= 2) {
                host.touchDragged = true;
                float x1 = 0.f;
                float y1 = 0.f;
                pointXY(1, x1, y1);
                host.touchLastPanX = (x0 + x1) * 0.5f;
                host.touchLastPanY = (y0 + y1) * 0.5f;
                const float dx = x1 - x0;
                const float dy = y1 - y0;
                host.touchLastPinchDist = std::sqrt(dx * dx + dy * dy);
            }
            break;
        }
        case OH_NATIVEXCOMPONENT_MOVE: {
            if (n >= 2) {
                host.touchDragged = true;
                if (!host.gesturesEnabled) {
                    break;
                }
                float x0 = 0.f;
                float y0 = 0.f;
                float x1 = 0.f;
                float y1 = 0.f;
                pointXY(0, x0, y0);
                pointXY(1, x1, y1);
                const float cx = (x0 + x1) * 0.5f;
                const float cy = (y0 + y1) * 0.5f;
                const float dxPair = x1 - x0;
                const float dyPair = y1 - y0;
                const float dist = std::sqrt(dxPair * dxPair + dyPair * dyPair);
                // 1→2 指：只重建基准，本帧不施加，避免 pan/zoom 跳飞
                if (host.touchNumPoints < 2 || host.touchLastPinchDist <= 1.f) {
                    host.touchLastPanX = cx;
                    host.touchLastPanY = cy;
                    host.touchLastPinchDist = dist;
                    host.touchNumPoints = n;
                    break;
                }
                // 对齐 Android zoom(1/sf)：sf=dist/last → 乘 last/dist
                const float factor =
                    (dist > 1.f) ? (host.touchLastPinchDist / dist) : 1.f;
                // 对齐 Android：捏合进行中不 pan
                const bool pinching = std::fabs(factor - 1.f) > 0.02f;
                if (pinching && Bridge().zoomByFactor != nullptr) {
                    Bridge().zoomByFactor(cid, factor);
                } else if (!pinching && Bridge().panByPixels != nullptr) {
                    Bridge().panByPixels(cid, cx - host.touchLastPanX, cy - host.touchLastPanY);
                }
                host.touchLastPinchDist = dist;
                host.touchLastPanX = cx;
                host.touchLastPanY = cy;
                host.touchNumPoints = n;
            } else {
                float x0 = 0.f;
                float y0 = 0.f;
                pointXY(0, x0, y0);
                // 2→1 指：重建单指基准，本帧不 orbit
                if (host.touchNumPoints >= 2) {
                    host.touchLastX = x0;
                    host.touchLastY = y0;
                    host.touchNumPoints = 1;
                    host.touchLastPinchDist = 0.f;
                    break;
                }
                const float totalDx = x0 - host.touchDownX;
                const float totalDy = y0 - host.touchDownY;
                if (std::fabs(totalDx) > kTapSlopPx || std::fabs(totalDy) > kTapSlopPx) {
                    host.touchDragged = true;
                }
                if (host.gesturesEnabled && Bridge().orbitByPixels != nullptr) {
                    Bridge().orbitByPixels(cid, x0 - host.touchLastX, y0 - host.touchLastY);
                }
                host.touchLastX = x0;
                host.touchLastY = y0;
                host.touchNumPoints = 1;
            }
            break;
        }
        case OH_NATIVEXCOMPONENT_UP: {
            float x0 = 0.f;
            float y0 = 0.f;
            pointXY(0, x0, y0);
            const float travelDx = x0 - host.touchDownX;
            const float travelDy = y0 - host.touchDownY;
            const float travel = std::sqrt(travelDx * travelDx + travelDy * travelDy);
            if (!host.touchDragged && travel < kTapSlopPx && host.onPickRef != nullptr &&
                host.sessionHandle != 0 && Bridge().pick != nullptr) {
                char nodeName[128] = {0};
                float distance = 0.f;
                float wx = 0.f;
                float wy = 0.f;
                float wz = 0.f;
                if (Bridge().pick(
                        host.sessionHandle,
                        cid,
                        x0,
                        y0,
                        nodeName,
                        static_cast<int32_t>(sizeof(nodeName)),
                        &distance,
                        &wx,
                        &wy,
                        &wz) == 1) {
                    FirePick(host, nodeName, distance, wx, wy, wz);
                }
            }
            host.touchNumPoints = 0;
            host.touchLastPinchDist = 0.f;
            host.touchDragged = false;
            break;
        }
        case OH_NATIVEXCOMPONENT_CANCEL:
            host.touchNumPoints = 0;
            host.touchLastPinchDist = 0.f;
            host.touchDragged = false;
            break;
        default:
            break;
    }
}

OH_NativeXComponent_Callback gXcCallback = {
    .OnSurfaceCreated = OnSurfaceCreated,
    .OnSurfaceChanged = OnSurfaceChanged,
    .OnSurfaceDestroyed = OnSurfaceDestroyed,
    .DispatchTouchEvent = DispatchTouchEvent,
};

Scene3dXcHost *HostFromArg0(napi_env env, napi_callback_info info, size_t minArgs)
{
    size_t argc = 4;
    napi_value args[4] = {nullptr};
    if (!NapiOk(napi_get_cb_info(env, info, &argc, args, nullptr, nullptr)) || argc < minArgs) {
        return nullptr;
    }
    std::string id;
    if (!ReadUtf8Arg(env, args[0], id) || id.empty()) {
        return nullptr;
    }
    Scene3dXcHost &host = Scene3dXcEnsure(id);
    host.env = env;
    return &host;
}

napi_value NapiEnsureHost(napi_env env, napi_callback_info info)
{
    std::lock_guard<std::mutex> lock(Scene3dXcMutex());
    Scene3dXcHost *host = HostFromArg0(env, info, 1);
    napi_value result = nullptr;
    napi_get_boolean(env, host != nullptr, &result);
    return result;
}

napi_value NapiSetContentId(napi_env env, napi_callback_info info)
{
    size_t argc = 2;
    napi_value args[2] = {nullptr};
    napi_get_cb_info(env, info, &argc, args, nullptr, nullptr);
    napi_value undefined = nullptr;
    napi_get_undefined(env, &undefined);
    std::lock_guard<std::mutex> lock(Scene3dXcMutex());
    Scene3dXcHost *host = HostFromArg0(env, info, 2);
    if (host == nullptr) {
        return undefined;
    }
    std::string contentId;
    ReadUtf8Arg(env, args[1], contentId);
    // Compose 拥有 Scene3dContentRegistry；壳侧改 contentId 不得 unregister，否则 Ark 重建会掏空登记 → 黑屏
    if (contentId != host->contentId && EnsureBridgeResolved() && Bridge().invalidateOrbit != nullptr) {
        if (!host->contentId.empty()) {
            Bridge().invalidateOrbit(host->contentId.c_str());
        }
    }
    host->contentId = contentId;
    host->blockedNotified = false;
    host->touchNumPoints = 0;
    return undefined;
}

napi_value NapiSetGesturesEnabled(napi_env env, napi_callback_info info)
{
    size_t argc = 2;
    napi_value args[2] = {nullptr};
    napi_get_cb_info(env, info, &argc, args, nullptr, nullptr);
    napi_value undefined = nullptr;
    napi_get_undefined(env, &undefined);
    std::lock_guard<std::mutex> lock(Scene3dXcMutex());
    Scene3dXcHost *host = HostFromArg0(env, info, 2);
    if (host == nullptr) {
        return undefined;
    }
    bool enabled = true;
    if (argc >= 2 && args[1] != nullptr) {
        napi_valuetype t = napi_undefined;
        napi_typeof(env, args[1], &t);
        if (t == napi_boolean) {
            napi_get_value_bool(env, args[1], &enabled);
        } else if (t == napi_number) {
            double n = 1.0;
            napi_get_value_double(env, args[1], &n);
            enabled = n != 0.0;
        }
    }
    host->gesturesEnabled = enabled;
    return undefined;
}

napi_value NapiSetPlaying(napi_env env, napi_callback_info info)
{
    size_t argc = 2;
    napi_value args[2] = {nullptr};
    napi_get_cb_info(env, info, &argc, args, nullptr, nullptr);
    napi_value undefined = nullptr;
    napi_get_undefined(env, &undefined);
    std::lock_guard<std::mutex> lock(Scene3dXcMutex());
    Scene3dXcHost *host = HostFromArg0(env, info, 2);
    if (host == nullptr) {
        return undefined;
    }
    bool playing = true;
    if (argc >= 2 && args[1] != nullptr) {
        napi_valuetype t = napi_undefined;
        napi_typeof(env, args[1], &t);
        if (t == napi_boolean) {
            napi_get_value_bool(env, args[1], &playing);
        } else if (t == napi_number) {
            double n = 0;
            napi_get_value_double(env, args[1], &n);
            playing = n != 0.0;
        }
    }
    host->playing = playing;
    if (!playing) {
        host->lastFrameTsNs = 0;
    }
    return undefined;
}

napi_value NapiSetCallbacks(napi_env env, napi_callback_info info)
{
    size_t argc = 5;
    napi_value args[5] = {nullptr};
    napi_get_cb_info(env, info, &argc, args, nullptr, nullptr);
    napi_value undefined = nullptr;
    napi_get_undefined(env, &undefined);
    std::lock_guard<std::mutex> lock(Scene3dXcMutex());
    Scene3dXcHost *host = HostFromArg0(env, info, 1);
    if (host == nullptr) {
        return undefined;
    }
    auto replaceRef = [&](napi_ref &slot, size_t idx) {
        if (slot != nullptr) {
            napi_delete_reference(env, slot);
            slot = nullptr;
        }
        if (idx >= argc || args[idx] == nullptr) {
            return;
        }
        napi_valuetype t = napi_undefined;
        napi_typeof(env, args[idx], &t);
        if (t == napi_function) {
            napi_create_reference(env, args[idx], 1, &slot);
        }
    };
    replaceRef(host->onReadyRef, 1);
    replaceRef(host->onErrorRef, 2);
    replaceRef(host->onPerfRef, 3);
    replaceRef(host->onPickRef, 4);
    host->env = env;
    SyncPerfEnabled(*host);
    return undefined;
}

napi_value NapiDestroyHost(napi_env env, napi_callback_info info)
{
    size_t argc = 1;
    napi_value args[1] = {nullptr};
    napi_get_cb_info(env, info, &argc, args, nullptr, nullptr);
    std::string id;
    ReadUtf8Arg(env, args[0], id);
    std::lock_guard<std::mutex> lock(Scene3dXcMutex());
    auto it = Scene3dXcHosts().find(id);
    if (it != Scene3dXcHosts().end()) {
        // 不 unregister ContentRegistry：登记属 Compose；Ark aboutToDisappear 重建时若卸掉会 tick 空转黑屏
        DestroySession(it->second);
        if (it->second.onReadyRef) {
            napi_delete_reference(env, it->second.onReadyRef);
        }
        if (it->second.onErrorRef) {
            napi_delete_reference(env, it->second.onErrorRef);
        }
        if (it->second.onPerfRef) {
            napi_delete_reference(env, it->second.onPerfRef);
        }
        if (it->second.onPickRef) {
            napi_delete_reference(env, it->second.onPickRef);
        }
        Scene3dXcHosts().erase(it);
    }
    napi_value undefined = nullptr;
    napi_get_undefined(env, &undefined);
    return undefined;
}

void ExportFn(napi_env env, napi_value exports, const char *name, napi_callback cb)
{
    napi_value fn = nullptr;
    napi_create_function(env, name, NAPI_AUTO_LENGTH, cb, nullptr, &fn);
    napi_set_named_property(env, exports, name, fn);
}

napi_value Init(napi_env env, napi_value exports)
{
    napi_value exportInstance = nullptr;
    if (NapiOk(napi_get_named_property(env, exports, OH_NATIVE_XCOMPONENT_OBJ, &exportInstance)) &&
        exportInstance != nullptr) {
        OH_NativeXComponent *nativeXComponent = nullptr;
        if (NapiOk(napi_unwrap(env, exportInstance, reinterpret_cast<void **>(&nativeXComponent))) &&
            nativeXComponent != nullptr) {
            OH_NativeXComponent_RegisterCallback(nativeXComponent, &gXcCallback);
        }
    }

    ExportFn(env, exports, "ensureHost", NapiEnsureHost);
    ExportFn(env, exports, "setContentId", NapiSetContentId);
    ExportFn(env, exports, "setPlaying", NapiSetPlaying);
    ExportFn(env, exports, "setGesturesEnabled", NapiSetGesturesEnabled);
    ExportFn(env, exports, "setCallbacks", NapiSetCallbacks);
    ExportFn(env, exports, "destroyHost", NapiDestroyHost);
    return exports;
}

static napi_module gScene3dXcModule = {
    .nm_version = 1,
    .nm_flags = 0,
    .nm_filename = nullptr,
    .nm_register_func = Init,
    .nm_modname = "scene3d_xc",
    .nm_priv = nullptr,
    .reserved = {0},
};

} // namespace

extern "C" __attribute__((constructor)) void RegisterScene3dXcModule(void)
{
    napi_module_register(&gScene3dXcModule);
}
