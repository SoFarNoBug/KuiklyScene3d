#include "scene3d_ohos_bridge.h"

#include <dlfcn.h>
#include <hilog/log.h>

#undef LOG_DOMAIN
#undef LOG_TAG
#define LOG_DOMAIN 0x3300
#define LOG_TAG "Scene3dXc"

namespace {

void *g_sharedHandle = nullptr;

void *SharedHandle()
{
    if (g_sharedHandle != nullptr) {
        return g_sharedHandle;
    }
    g_sharedHandle = dlopen("libshared.so", RTLD_NOW | RTLD_NOLOAD);
    if (g_sharedHandle == nullptr) {
        g_sharedHandle = dlopen("libshared.so", RTLD_NOW | RTLD_GLOBAL);
    }
    if (g_sharedHandle == nullptr) {
        OH_LOG_ERROR(LOG_APP, "dlopen libshared.so failed: %{public}s", dlerror());
    }
    return g_sharedHandle;
}

template <typename T>
bool Bind(T &slot, const char *name)
{
    void *handle = SharedHandle();
    void *sym = nullptr;
    if (handle != nullptr) {
        sym = dlsym(handle, name);
    }
    if (sym == nullptr) {
        sym = dlsym(RTLD_DEFAULT, name);
    }
    if (sym == nullptr) {
        OH_LOG_ERROR(LOG_APP, "dlsym %{public}s failed: %{public}s", name, dlerror());
        return false;
    }
    slot = reinterpret_cast<T>(sym);
    return true;
}

} // namespace

bool Scene3dOhosBridgeResolve(Scene3dOhosBridgeApi *outApi)
{
    if (outApi == nullptr) {
        return false;
    }
    Scene3dOhosBridgeApi api {};
    if (!Bind(api.create, "scene3d_ohos_bridge_create") ||
        !Bind(api.destroy, "scene3d_ohos_bridge_destroy") ||
        !Bind(api.tick, "scene3d_ohos_bridge_tick") ||
        !Bind(api.resize, "scene3d_ohos_bridge_resize") ||
        !Bind(api.lastCreateError, "scene3d_ohos_bridge_last_create_error") ||
        !Bind(api.lastTickError, "scene3d_ohos_bridge_last_tick_error") ||
        !Bind(api.backendId, "scene3d_ohos_bridge_backend_id") ||
        !Bind(api.unregisterContent, "scene3d_ohos_bridge_unregister_content") ||
        !Bind(api.setPerfEnabled, "scene3d_ohos_bridge_set_perf_enabled") ||
        !Bind(api.takePerf, "scene3d_ohos_bridge_take_perf") ||
        !Bind(api.invalidateOrbit, "scene3d_ohos_bridge_invalidate_orbit") ||
        !Bind(api.orbitByPixels, "scene3d_ohos_bridge_orbit_by_pixels") ||
        !Bind(api.zoomByFactor, "scene3d_ohos_bridge_zoom_by_factor") ||
        !Bind(api.panByPixels, "scene3d_ohos_bridge_pan_by_pixels") ||
        !Bind(api.pick, "scene3d_ohos_bridge_pick")) {
        return false;
    }
    *outApi = api;
    return true;
}
