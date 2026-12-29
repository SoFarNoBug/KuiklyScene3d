/**
 * @file scene3d_ohos_bridge.h
 * @brief KN @CName Present 桥（dlsym）；壳禁止直调 kmp_wgpu_*。
 */
#ifndef SCENE3D_OHOS_BRIDGE_H
#define SCENE3D_OHOS_BRIDGE_H

#include <cstdint>

#ifdef __cplusplus
extern "C" {
#endif

typedef int64_t (*Scene3dOhosBridgeCreateFn)(void *window, int32_t width, int32_t height);
typedef void (*Scene3dOhosBridgeDestroyFn)(int64_t handle);
typedef int (*Scene3dOhosBridgeTickFn)(int64_t handle, const char *contentId, float dtSecs);
typedef void (*Scene3dOhosBridgeResizeFn)(int64_t handle, int32_t width, int32_t height);
typedef uint32_t (*Scene3dOhosBridgeLastCreateErrorFn)(char *buf, int32_t cap);
typedef uint32_t (*Scene3dOhosBridgeLastTickErrorFn)(char *buf, int32_t cap);
typedef uint32_t (*Scene3dOhosBridgeBackendIdFn)(int64_t handle, char *buf, int32_t cap);
typedef void (*Scene3dOhosBridgeUnregisterContentFn)(const char *contentId);
typedef void (*Scene3dOhosBridgeSetPerfEnabledFn)(int64_t handle, int32_t enabled);
typedef int (*Scene3dOhosBridgeTakePerfFn)(
    int64_t handle, float *outFps, float *outFrameMs, int32_t *outDrawCalls, int32_t *outTris);

struct Scene3dOhosBridgeApi {
    Scene3dOhosBridgeCreateFn create;
    Scene3dOhosBridgeDestroyFn destroy;
    Scene3dOhosBridgeTickFn tick;
    Scene3dOhosBridgeResizeFn resize;
    Scene3dOhosBridgeLastCreateErrorFn lastCreateError;
    Scene3dOhosBridgeLastTickErrorFn lastTickError;
    Scene3dOhosBridgeBackendIdFn backendId;
    Scene3dOhosBridgeUnregisterContentFn unregisterContent;
    Scene3dOhosBridgeSetPerfEnabledFn setPerfEnabled;
    Scene3dOhosBridgeTakePerfFn takePerf;
};

bool Scene3dOhosBridgeResolve(Scene3dOhosBridgeApi *outApi);

#ifdef __cplusplus
}
#endif

#endif
