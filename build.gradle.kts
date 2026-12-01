import java.util.Properties
import net.fabricmc.loom.api.LoomGradleExtensionAPI
import org.gradle.api.tasks.JavaExec

plugins {
    id("dev.architectury.loom") apply false
}

val loader = (findProperty("loom.platform") as String?) ?: project.name.substringAfterLast('-')
project.ext["loom.platform"] = loader

// 26.x 的 Minecraft 无混淆，NeoForge 需要使用 no-remap 插件
val noRemap = project.name.startsWith("26.") && loader == "neoforge"
apply(plugin = if (noRemap) "dev.architectury.loom-no-remap" else "dev.architectury.loom")
val loomExt = extensions.getByType<LoomGradleExtensionAPI>()

val nodeVersion = stonecutter.current.version
val depsFile = rootProject.file("versions/dependencies/$nodeVersion.properties")
val deps = Properties().apply {
    if (depsFile.exists()) depsFile.inputStream().use { load(it) }
}

fun dep(key: String): String? = deps.getProperty(key)?.trim()?.takeIf { it.isNotEmpty() }

val mcVersion = dep("minecraft_version") ?: nodeVersion
val is26 = nodeVersion.startsWith("26.")
val isFabric = loader == "fabric"
val isNeoForge = loader == "neoforge"
val modmenuVersion: String? = when (nodeVersion) {
    "1.20.1" -> "7.2.2"
    "1.20.4" -> "9.2.0"
    "1.20.6" -> "10.0.0"
    "1.21.1" -> "11.0.4"
    "1.21.2", "1.21.3" -> "12.0.1"
    "1.21.4" -> "13.0.4"
    "1.21.5" -> "14.0.2"
    "1.21.6", "1.21.7", "1.21.8" -> "15.0.2"
    "1.21.9", "1.21.10" -> "16.0.1"
    "1.21.11" -> "17.0.0"
    "26.1" -> "18.0.0"
    "26.2", "26.3" -> "20.0.1"
    else -> null
}
val javaVersion = when {
    is26 -> 25
    dep("java_version") == "17" -> 17
    else -> 21
}

// 26.x 无混淆：Loom 仍将依赖模组重映射到 named，运行时命名空间需保持一致
if (isFabric && is26) {
    tasks.withType<JavaExec>().configureEach {
        jvmArgs("-Dfabric.runtimeMappingNamespace=named")
    }
}

group = rootProject.property("maven_group").toString()
version = "${rootProject.property("mod_version")}+mc$mcVersion-$loader"
base { archivesName.set("e33chat-$loader-$mcVersion") }

repositories {
    maven("https://maven.aliyun.com/repository/public")
    maven("https://mirrors.huaweicloud.com/repository/maven/")
    mavenCentral()
    maven("https://maven.fabricmc.net/")
    maven("https://maven.architectury.dev/")
    maven("https://maven.terraformersmc.com/releases/")
    maven("https://maven.creeperhost.net/")
    maven("https://maven.minecraftforge.net/")
    maven("https://maven.nucleoid.xyz/")
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(javaVersion))
    }
}

// 将版本号转为可比较的序号
fun mcOrdinal(version: String): Int {
    val parts = version.split('.').map { it.toIntOrNull() ?: 0 }
    return parts.getOrElse(0) { 0 } * 10000 +
        parts.getOrElse(1) { 0 } * 100 +
        parts.getOrElse(2) { 0 }
}

// 判断版本是否不低于基线
fun atLeast(version: String, baseline: String): Boolean = mcOrdinal(version) >= mcOrdinal(baseline)

// 按加载器与版本段选择平台实现目录
val platformSourceDirs = buildList {
    if (isFabric) {
        add(
            when {
                !atLeast(nodeVersion, "1.20.5") -> "platforms/payload/legacy"
                !atLeast(nodeVersion, "1.21.11") -> "platforms/payload/modern"
                else -> "platforms/payload/identifier"
            }
        )
        add(
            when {
                !atLeast(nodeVersion, "1.20.5") -> "platforms/fabric/legacy"
                !atLeast(nodeVersion, "1.21.11") -> "platforms/fabric/modern"
                !atLeast(nodeVersion, "26.0") -> "platforms/fabric/identifier"
                else -> "platforms/fabric/26"
            }
        )
    }
    if (isNeoForge) {
        add(
            when {
                !atLeast(nodeVersion, "1.21.11") -> "platforms/payload/modern"
                else -> "platforms/payload/identifier"
            }
        )
        add(
            when {
                !atLeast(nodeVersion, "1.21.11") -> "platforms/neoforge/legacy"
                !atLeast(nodeVersion, "26.0") -> "platforms/neoforge/modern"
                else -> "platforms/neoforge/26"
            }
        )
    }
    add("platforms/mixins/client/common")
    add(
        "platforms/mixins/server/" + when {
            !atLeast(nodeVersion, "1.20.2") -> "1201"
            else -> "modern"
        }
    )
    add(
        "platforms/client/" + when {
            !atLeast(nodeVersion, "1.20.2") -> "1201"
            !atLeast(nodeVersion, "1.21.0") -> "1204"
            !atLeast(nodeVersion, "1.21.9") -> "1210"
            !atLeast(nodeVersion, "26.0") -> "1219"
            else -> "26"
        }
    )
    add(
        "platforms/mixins/client/" + when {
            !atLeast(nodeVersion, "1.21.0") -> "120"
            !atLeast(nodeVersion, "1.21.2") -> "1210"
            !atLeast(nodeVersion, "1.21.6") -> "1212"
            !atLeast(nodeVersion, "1.21.9") -> "1216"
            !atLeast(nodeVersion, "1.21.11") -> "1219"
            !atLeast(nodeVersion, "26.0") -> "12111"
            !atLeast(nodeVersion, "26.2") -> "26"
            else -> "262"
        }
    )
}

sourceSets {
    named("main") {
        java.srcDir(rootProject.file("common/src/main/java"))
        resources.srcDir(rootProject.file("common/src/main/resources"))
        if (isFabric) resources.srcDir(rootProject.file("platforms/fabric/meta"))
        if (isNeoForge) resources.srcDir(rootProject.file("platforms/neoforge/meta"))
        platformSourceDirs.forEach {
            java.srcDir(rootProject.file(it))
            resources.srcDir(rootProject.file("$it/src/main/resources"))
        }
    }
}

// 元数据占位符取值
val metadataTokens = mapOf(
    "mod_id" to rootProject.property("mod_id").toString(),
    "mod_name" to rootProject.property("mod_name").toString(),
    "mod_description" to rootProject.property("mod_description").toString(),
    "mod_version" to rootProject.property("mod_version").toString(),
    "minecraft_version" to mcVersion,
    "loader_version" to (dep("loader_version") ?: ""),
    "java_version" to javaVersion.toString(),
    "neoforge_version" to (dep("neoforge_version") ?: ""),
    "modmenu_version" to (modmenuVersion ?: ""),
    // 26.x NeoForge 弃用 logoFile，改用方形 iconFile
    "mod_logo" to if (isNeoForge && is26) "iconFile=\"logo.png\"" else "logoFile=\"logo.png\""
)

tasks.processResources {
    inputs.properties(metadataTokens)
    filesMatching(listOf("fabric.mod.json", "META-INF/neoforge.mods.toml")) {
        expand(metadataTokens)
    }
}

dependencies {
    add("minecraft", "com.mojang:minecraft:$mcVersion")
    if (noRemap) {
        // 26.x NeoForge 直接使用无混淆的 Minecraft
    } else if (is26) {
        add("mappings", loomExt.layered { mappings(rootProject.file("mappings/empty-mappings.tiny")) })
    } else {
        add("mappings", loomExt.officialMojangMappings())
    }

    if (isFabric) {
        dep("loader_version")?.let { add("modImplementation", "net.fabricmc:fabric-loader:$it") }
        dep("fabric_api_version")?.let { add("modImplementation", "net.fabricmc.fabric-api:fabric-api:$it") }
        if (modmenuVersion != null) add("modCompileOnly", "com.terraformersmc:modmenu:$modmenuVersion")
    }
    if (isNeoForge) {
        dep("neoforge_version")?.let { add("neoForge", "net.neoforged:neoforge:$it") }
    }
    // 所有版本内置纯 Java WebP 读取器以支持 WebP 图片
    val webp = "com.twelvemonkeys.imageio:imageio-webp:3.12.0"
    val webpLibs = listOf(
        webp,
        "com.twelvemonkeys.imageio:imageio-core:3.12.0",
        "com.twelvemonkeys.imageio:imageio-metadata:3.12.0",
        "com.twelvemonkeys.common:common-image:3.12.0",
        "com.twelvemonkeys.common:common-io:3.12.0",
        "com.twelvemonkeys.common:common-lang:3.12.0"
    )
    add("implementation", webp)
    webpLibs.forEach { add("include", it) }
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
}
