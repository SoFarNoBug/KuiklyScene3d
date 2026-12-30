/* Host: load kmp_draco_native.js then this file; await __kmp_draco_bindgen(url) before use.
 * Uses __kmp_draco_bindgen (not wasm_bindgen) to coexist with kmp-wgpu-native. */
(function (global) {
  function api() {
    return global.__kmp_draco_bindgen;
  }
  function ready() {
    var w = api();
    return !!w && typeof w.kmpDracoDecodeMesh === "function";
  }
  function decodeMesh(u8, skipAttrMask) {
    if (!ready()) throw new Error("kmp-draco wasm not loaded");
    if (skipAttrMask == null || skipAttrMask === 0) {
      return api().kmpDracoDecodeMesh(u8);
    }
    return api().kmpDracoDecodeMeshWithOptions(u8, skipAttrMask >>> 0);
  }
  global.__kmpDraco = {
    abiVersion: function () {
      if (!ready()) throw new Error("kmp-draco wasm not loaded");
      return api().kmpDracoAbiVersion();
    },
    decodeMesh: decodeMesh,
    /** @deprecated use decodeMesh */
    decode: decodeMesh,
    decodePointCloud: function (u8, skipAttrMask) {
      if (!ready()) throw new Error("kmp-draco wasm not loaded");
      if (skipAttrMask == null || skipAttrMask === 0) {
        return api().kmpDracoDecodePointCloud(u8);
      }
      return api().kmpDracoDecodePointCloudWithOptions(u8, skipAttrMask >>> 0);
    },
    decodeAnimation: function (u8) {
      if (!ready()) throw new Error("kmp-draco wasm not loaded");
      return api().kmpDracoDecodeAnimation(u8);
    },
    encodeMesh: function (mesh, opts) {
      if (!ready()) throw new Error("kmp-draco wasm not loaded");
      return api().kmpDracoEncodeMesh(mesh, opts || new Int32Array(0));
    },
    encodePointCloud: function (cloud, opts) {
      if (!ready()) throw new Error("kmp-draco wasm not loaded");
      return api().kmpDracoEncodePointCloud(cloud, opts || new Int32Array(0));
    },
    encodeAnimation: function (anim, opts) {
      if (!ready()) throw new Error("kmp-draco wasm not loaded");
      return api().kmpDracoEncodeAnimation(anim, opts || new Int32Array(0));
    },
  };
})(typeof self !== "undefined" ? self : this);
