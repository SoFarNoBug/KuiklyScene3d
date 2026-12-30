pluginManagement {
    repositories {
        google()
        gradlePluginPortal()
        mavenCentral()
        mavenLocal()
        maven { url = uri("https://mirrors.tencent.com/nexus/repository/maven-tencent/") }
    }
}

dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        mavenLocal()
        maven { url = uri("https://mirrors.tencent.com/nexus/repository/maven-tencent/") }
    }
}

rootProject.name = "KuiklyScene3dUI"

val buildFileName = "build.ohos.gradle.kts"
rootProject.buildFileName = buildFileName

val localPropsFile = file("local.properties")
val localProps = java.util.Properties()
if (localPropsFile.exists()) {
    localPropsFile.inputStream().use { localProps.load(it) }
}
val useLocalKmpWgpu =
    providers.gradleProperty("kmp.wgpu.local").orNull.equals("true", ignoreCase = true) ||
        localProps.getProperty("kmp.wgpu.local")?.equals("true", ignoreCase = true) == true ||
        true // dogfood default while tip unpublished

if (useLocalKmpWgpu) {
    val kmpWgpuOhosDir = file("../kmp-wgpu/ohosInclude")
    if (!kmpWgpuOhosDir.isDirectory) {
        throw GradleException("missing ${kmpWgpuOhosDir.absolutePath}")
    }
    includeBuild(kmpWgpuOhosDir) {
        name = "kmp-wgpu-ohos"
        dependencySubstitution {
            substitute(module("io.github.sofarnobug:kmp-wgpu")).using(project(":kmp-wgpu"))
            substitute(module("io.github.sofarnobug:kmp-wgpu-surface")).using(project(":kmp-wgpu-surface"))
        }
    }
    val kmpSceneOhosDir = file("../kmp-scene-3d/ohosInclude")
    if (!kmpSceneOhosDir.isDirectory) {
        throw GradleException("missing ${kmpSceneOhosDir.absolutePath}")
    }
    includeBuild(kmpSceneOhosDir) {
        name = "kmp-scene-3d-ohos"
        dependencySubstitution {
            substitute(module("io.github.sofarnobug:kmp-scene-3d")).using(project(":kmp-scene-3d"))
            substitute(module("io.github.sofarnobug:kmp-gltf")).using(project(":kmp-gltf"))
            substitute(module("io.github.sofarnobug:kmp-scene-3d-gltf")).using(project(":kmp-scene-3d-gltf"))
        }
    }
    val kmpDracoOhosDir = file("../kmp-draco/ohosInclude")
    if (!kmpDracoOhosDir.isDirectory) {
        throw GradleException("missing ${kmpDracoOhosDir.absolutePath}")
    }
    includeBuild(kmpDracoOhosDir) {
        name = "kmp-draco-ohos"
        dependencySubstitution {
            substitute(module("io.github.sofarnobug:kmp-draco")).using(project(":kmp-draco"))
        }
    }
}

include(":KuiklyScene3dCore")
project(":KuiklyScene3dCore").buildFileName = buildFileName
include(":scene3dDemo")
project(":scene3dDemo").buildFileName = buildFileName
