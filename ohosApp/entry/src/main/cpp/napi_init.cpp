#include "napi/native_api.h"
#include "libshared_api.h"

#include <string>
#include <vector>

extern "C" void scene3d_demo_set_resfile_dir(void *dir);

static bool NapiOk(napi_status status)
{
    return status == napi_ok;
}

static bool IsNapiString(napi_env env, napi_value value)
{
    napi_valuetype type = napi_undefined;
    if (!NapiOk(napi_typeof(env, value, &type))) {
        return false;
    }
    return type == napi_string;
}

static bool ReadUtf8Arg(napi_env env, napi_value value, std::vector<char> &out)
{
    if (!IsNapiString(env, value)) {
        return false;
    }
    size_t len = 0;
    if (!NapiOk(napi_get_value_string_utf8(env, value, nullptr, 0, &len))) {
        return false;
    }
    out.assign(len + 1, '\0');
    if (!NapiOk(napi_get_value_string_utf8(env, value, out.data(), out.size(), &len))) {
        return false;
    }
    out[len] = '\0';
    return true;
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

static napi_value SetDemoResfileDir(napi_env env, napi_callback_info info)
{
    size_t argc = 1;
    napi_value args[1] = {nullptr};
    if (!NapiOk(napi_get_cb_info(env, info, &argc, args, nullptr, nullptr)) || argc < 1) {
        return nullptr;
    }
    std::vector<char> buffer;
    if (!ReadUtf8Arg(env, args[0], buffer)) {
        return nullptr;
    }
    scene3d_demo_set_resfile_dir(static_cast<void *>(buffer.data()));
    return nullptr;
}

EXTERN_C_START
static napi_value Init(napi_env env, napi_value exports)
{
    napi_property_descriptor desc[] = {
        {"initKuikly", nullptr, InitKuikly, nullptr, nullptr, nullptr, napi_default, nullptr},
        {"setDemoResfileDir", nullptr, SetDemoResfileDir, nullptr, nullptr, nullptr, napi_default, nullptr},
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
