import org.jetbrains.kotlin.gradle.targets.js.nodejs.NodeJsRootExtension
import org.jetbrains.kotlin.gradle.targets.js.nodejs.NodeJsRootPlugin
import org.jetbrains.kotlin.gradle.targets.js.yarn.YarnPlugin
import org.jetbrains.kotlin.gradle.targets.js.yarn.YarnRootExtension

plugins {
    id("com.android.application").version("8.13.2").apply(false)
    id("com.android.library").version("8.13.2").apply(false)
    kotlin("android").version("2.1.21").apply(false)
    kotlin("multiplatform").version("2.1.21").apply(false)
    id("com.google.devtools.ksp").version("2.1.21-2.0.1").apply(false)
    id("org.jetbrains.compose").version("1.7.3").apply(false)
    kotlin("plugin.compose").version("2.1.21").apply(false)
    id("com.vanniktech.maven.publish").version("0.30.0").apply(false)
    id("org.jetbrains.dokka").version("1.9.20").apply(false)
}

rootProject.plugins.withType(NodeJsRootPlugin::class.java) {
    extensions.configure(NodeJsRootExtension::class.java) {
        @Suppress("DEPRECATION")
        download = false
    }
}
rootProject.plugins.withType(YarnPlugin::class.java) {
    extensions.configure(YarnRootExtension::class.java) {
        val ivyBase = file("${System.getProperty("user.home")}/.gradle/caches/manual-yarn/ivy")
        @Suppress("DEPRECATION")
        downloadBaseUrl = ivyBase.toURI().toString().trimEnd('/')
    }
}

buildscript {
    repositories {
        maven { url = uri("https://mirrors.tencent.com/nexus/repository/maven-tencent/") }
        google()
        mavenCentral()
        mavenLocal()
        maven { url = uri("https://storage.googleapis.com/r8-releases/raw") }
    }
    dependencies {
        classpath(BuildPlugin.kuikly)
        classpath("com.android.tools:r8:8.6.17")
    }
}
