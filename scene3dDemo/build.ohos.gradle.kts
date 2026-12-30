plugins {
    kotlin("multiplatform")
    id("com.android.library")
    id("com.google.devtools.ksp")
    id("org.jetbrains.compose")
    kotlin("plugin.compose")
}

val KEY_PAGE_NAME = "pageName"

kotlin {
    androidTarget {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_1_8)
        }
    }

    ohosArm64 {
        binaries.sharedLib("shared") {
            freeCompilerArgs += "-Xadd-light-debug=enable"
            linkerOpts += "--build-id=sha1"
            val runtimeLibDir = rootProject.projectDir.resolve("ohosApp/entry/libs/arm64-v8a").absolutePath
            linkerOpts += "-L$runtimeLibDir"
            linkerOpts += "-lkmp_wgpu_native"
            linkerOpts += "-lkmp_draco_native"
            linkerOpts += "-rpath"
            linkerOpts += "\$ORIGIN"
            linkerOpts += "-u"
            linkerOpts += "scene3d_ohos_bridge_create"
            linkerOpts += "-u"
            linkerOpts += "scene3d_ohos_bridge_destroy"
            linkerOpts += "-u"
            linkerOpts += "scene3d_ohos_bridge_tick"
            linkerOpts += "-u"
            linkerOpts += "scene3d_ohos_bridge_resize"
            linkerOpts += "-u"
            linkerOpts += "scene3d_ohos_bridge_last_create_error"
            linkerOpts += "-u"
            linkerOpts += "scene3d_ohos_bridge_backend_id"
            linkerOpts += "-u"
            linkerOpts += "scene3d_ohos_bridge_unregister_content"
            linkerOpts += "-u"
            linkerOpts += "scene3d_demo_set_resfile_dir"
        }
    }

    sourceSets {
        val commonMain by getting {
            dependencies {
                api(project(":KuiklyScene3dCore"))
                implementation("io.github.sofarnobug:kmp-scene-3d-gltf:0.4.0")
                implementation("com.tencent.kuikly-open:core:${Version.getKuiklyOhosVersion()}")
                implementation("com.tencent.kuikly-open:core-annotations:${Version.getKuiklyOhosVersion()}")
                implementation("com.tencent.kuikly-open:compose:${Version.getKuiklyOhosVersion()}")
            }
        }
        val androidMain by getting {
            dependencies {
                api("com.tencent.kuikly-open:core-render-android:${Version.getKuiklyOhosVersion()}")
            }
        }
        val ohosArm64Main by getting
    }
}

ksp {
    arg(KEY_PAGE_NAME, (project.properties[KEY_PAGE_NAME] as? String) ?: "")
}

dependencies {
    compileOnly("com.tencent.kuikly-open:core-ksp:${Version.getKuiklyOhosVersion()}") {
        add("kspAndroid", this)
        add("kspOhosArm64", this)
    }
}

android {
    namespace = "com.jlj.kuiklyscene3dui.shared"
    compileSdk = 34
    buildToolsVersion = "34.0.0"
    defaultConfig {
        minSdk = 21
        targetSdk = 30
    }
    sourceSets {
        named("main") {
            assets.srcDirs("src/commonMain/assets")
        }
    }
}
