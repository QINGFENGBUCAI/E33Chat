pluginManagement {
    repositories {
        maven("https://maven.aliyun.com/repository/gradle-plugin")
        maven("https://maven.aliyun.com/repository/public")
        mavenCentral()
        gradlePluginPortal()
        maven("https://maven.fabricmc.net/")
        maven("https://maven.architectury.dev/")
        maven("https://maven.kikugie.dev/releases")
        maven("https://maven.kikugie.dev/snapshots")
        maven("https://maven.minecraftforge.net/")
        maven("https://maven.neoforged.net/releases/")
        maven("https://jitpack.io")
    }
}

plugins {
    id("dev.kikugie.stonecutter") version "0.7.11"
}

stonecutter {
    centralScript = "build.gradle.kts"
    kotlinController = true
    shared {
        fun mc(version: String, vararg loaders: String) {
            for (loader in loaders) version("$version-$loader", version)
        }

        // NeoForge 仅覆盖 1.21.1 / 1.21.11 / 26.x；共 17 个 Fabric + 5 个 NeoForge 节点
        val skipNeoForge = (providers.gradleProperty("e33.skipNeoForgeDeps").orNull ?: "false").toBoolean()
        val neoLoaders: Array<String> = if (skipNeoForge) emptyArray() else arrayOf("neoforge")

        mc("1.20.1", "fabric")
        mc("1.20.4", "fabric")
        mc("1.20.6", "fabric")
        mc("1.21.1", "fabric", *neoLoaders)
        mc("1.21.2", "fabric")
        mc("1.21.3", "fabric")
        mc("1.21.4", "fabric")
        mc("1.21.5", "fabric")
        mc("1.21.6", "fabric")
        mc("1.21.7", "fabric")
        mc("1.21.8", "fabric")
        mc("1.21.9", "fabric")
        mc("1.21.10", "fabric")
        mc("1.21.11", "fabric", *neoLoaders)
        mc("26.1", "fabric", *neoLoaders)
        mc("26.2", "fabric", *neoLoaders)
        mc("26.3", "fabric", *neoLoaders)

        vcsVersion = "1.21.1-fabric"
    }
    create(rootProject)
}

rootProject.name = "E33Chat"
