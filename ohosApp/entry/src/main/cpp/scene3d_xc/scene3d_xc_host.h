/**
 * @file scene3d_xc_host.h
 * @brief XComponent Present 宿主状态（按 XComponent id 索引）；仅 wgpu Present。
 */
#ifndef SCENE3D_XC_HOST_H
#define SCENE3D_XC_HOST_H

#include <napi/native_api.h>
#include <cstdint>
#include <mutex>
#include <string>
#include <unordered_map>

struct OH_NativeXComponent;

struct Scene3dXcHost {
    std::string id;
    std::string contentId;
    bool playing = true;

    int64_t sessionHandle = 0;
    void *nativeWindow = nullptr;
    OH_NativeXComponent *component = nullptr;
    bool frameRegistered = false;
    bool readyFired = false;
    bool blockedNotified = false;

    uint64_t lastFrameTsNs = 0;
    uint64_t frameCount = 0;

    napi_env env = nullptr;
    napi_ref onReadyRef = nullptr;
    napi_ref onErrorRef = nullptr;
    napi_ref onPerfRef = nullptr;

    bool deferJs = false;
    bool pendingReady = false;
    std::string pendingReadyBackend;
    bool pendingError = false;
    std::string pendingErrCode;
    std::string pendingErrMsg;
};

inline std::mutex &Scene3dXcMutex()
{
    static std::mutex mu;
    return mu;
}

inline std::unordered_map<std::string, Scene3dXcHost> &Scene3dXcHosts()
{
    static std::unordered_map<std::string, Scene3dXcHost> map;
    return map;
}

inline Scene3dXcHost &Scene3dXcEnsure(const std::string &id)
{
    auto &map = Scene3dXcHosts();
    auto it = map.find(id);
    if (it == map.end()) {
        Scene3dXcHost host;
        host.id = id;
        it = map.emplace(id, std::move(host)).first;
    }
    return it->second;
}

#endif
