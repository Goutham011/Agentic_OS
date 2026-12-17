pluginManagement {
    repositories {
        gradlePluginPortal()
        google()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.PREFER_SETTINGS)
    repositories {
        google()
        mavenCentral()
        // sherpa-onnx packages are hosted on JitPack
        maven { url = uri("https://jitpack.io") }
    }
}

rootProject.name = "AgenticOS"
include(":app", ":core")