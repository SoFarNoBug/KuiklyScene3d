#include "napi/native_api.h"
#include "libshared_api.h"

static bool NapiOk(napi_status status)
{
    return status == napi_ok;
}

static napi_value InitKuikly(napi_env env, napi_callback_info info)
{
    (void)info;
    auto api = libshared_symbols();
    int handler = api->kotlin.root.initKuikly();
    napi_value result = nullptr;
    if (!NapiOk(napi_create_int32(env, handler, &result))) {
        return nullptr;
    }
    return result;
}

EXTERN_C_START
static napi_value Init(napi_env env, napi_value exports)
{
    napi_property_descriptor desc[] = {
        {"initKuikly", nullptr, InitKuikly, nullptr, nullptr, nullptr, napi_default, nullptr},
    };
    napi_define_properties(env, exports, sizeof(desc) / sizeof(desc[0]), desc);
    return exports;
}
EXTERN_C_END

static napi_module demoModule = {
    .nm_version = 1,
    .nm_flags = 0,
    .nm_filename = nullptr,
    .nm_register_func = Init,
    .nm_modname = "entry",
    .nm_priv = ((void*)0),
    .reserved = { 0 },
};

extern "C" __attribute__((constructor)) void RegisterEntryModule(void)
{
    napi_module_register(&demoModule);
}
