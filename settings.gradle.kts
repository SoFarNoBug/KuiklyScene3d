pluginManagement {
    repositories {
        maven { url = uri("https://mirrors.tencent.com/nexus/repository/maven-tencent/") }
        google()
        gradlePluginPortal()
        mavenCentral()
        mavenLocal()
    }
}

dependencyResolutionManagement {
    repositories {
        maven { url = uri("https://mirrors.tencent.com/nexus/repository/maven-tencent/") }
        google()
        mavenCentral()
        gradlePluginPortal()
        mavenLocal()
    }
}

rootProject.name = "KuiklyScene3dUI"

includeBuild("../kmp-wgpu") {
    dependencySubstitution {
        substitute(module("io.github.sofarnobug:kmp-wgpu")).using(project(":kmp-wgpu"))
        substitute(module("io.github.sofarnobug:kmp-wgpu-surface")).using(project(":kmp-wgpu-surface"))
    }
}
includeBuild("../kmp-scene-3d") {
    dependencySubstitution {
        substitute(module("io.github.sofarnobug:kmp-scene-3d")).using(project(":kmp-scene-3d"))
        substitute(module("io.github.sofarnobug:kmp-gltf")).using(project(":kmp-gltf"))
        substitute(module("io.github.sofarnobug:kmp-scene-3d-gltf")).using(project(":kmp-scene-3d-gltf"))
    }
}
includeBuild("../kmp-draco") {
    dependencySubstitution {
        substitute(module("io.github.sofarnobug:kmp-draco")).using(project(":kmp-draco"))
    }
}

include(":KuiklyScene3dCore")
include(":scene3dDemo")
include(":androidApp")
include(":h5App")
