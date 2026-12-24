import java.util.Properties
import net.fabricmc.loom.api.LoomGradleExtensionAPI
import org.gradle.api.tasks.JavaExec
import org.gradle.api.tasks.bundling.AbstractArchiveTask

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
val modmenuTable = Properties().apply {
    val table = rootProject.file("versions/dependencies/modmenu.properties")
    if (table.exists()) table.inputStream().use { load(it) }
}
val modmenuVersion: String? = if (isFabric) modmenuTable.getProperty(nodeVersion)?.trim()?.takeIf { it.isNotEmpty() } else null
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
version = "${if (isNeoForge) "neo" else "fabric"}-mc$mcVersion-${rootProject.property("mod_version")}"
base { archivesName.set("e33chat") }

repositories {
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
    // 负载类：1.20.6 起统一使用自定义负载，标识类型由公共 PayloadId 适配
    add(if (atLeast(nodeVersion, "1.20.5")) "platforms/payload/modern" else "platforms/payload/legacy")
    if (isFabric) {
        add(
            when {
                !atLeast(nodeVersion, "1.20.5") -> "platforms/fabric/legacy"
                !atLeast(nodeVersion, "26.0") -> "platforms/fabric/modern"
                else -> "platforms/fabric/26"
            }
        )
        add("platforms/fabric/common")
    }
    if (isNeoForge) {
        add(
            when {
                !atLeast(nodeVersion, "1.21.11") -> "platforms/neoforge/legacy"
                !atLeast(nodeVersion, "26.0") -> "platforms/neoforge/modern"
                !atLeast(nodeVersion, "26.4") -> "platforms/neoforge/26"
                else -> "platforms/neoforge/264"
            }
        )
        // 26.x NeoForge 网络层各版本共用
        if (atLeast(nodeVersion, "26.0")) add("platforms/neoforge/26shared")
    }
    add("platforms/client/shared")
    add("platforms/mixins/client/common")
    add(
        "platforms/mixins/server/" + when {
            !atLeast(nodeVersion, "1.20.2") -> "1201"
            !atLeast(nodeVersion, "26.4") -> "modern"
            else -> "264"
        }
    )
    add(
        "platforms/client/" + when {
            !atLeast(nodeVersion, "1.20.2") -> "1201"
            !atLeast(nodeVersion, "1.21.9") -> "1204"
            !atLeast(nodeVersion, "26.0") -> "1219"
            !atLeast(nodeVersion, "26.4") -> "26"
            else -> "264"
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
            !atLeast(nodeVersion, "26.4") -> "262"
            else -> "264"
        }
    )
    // 消息捕获公共段：ChatInputSuggestor 与空可选配置 <26 共用，皮肤钩子 26.x 共用
    add(if (atLeast(nodeVersion, "26.0")) "platforms/mixins/client/26shared" else "platforms/mixins/client/pre26")
    // 跨版本完全一致的注入实现下沉到共享段
    if (!atLeast(nodeVersion, "1.21.9")) add("platforms/mixins/client/120shared")
    if (atLeast(nodeVersion, "1.21.0") && !atLeast(nodeVersion, "26.0")) add("platforms/mixins/client/1210shared")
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
        // 行为测试（B/C 层）：仅 -Pe33devtest 时并入主源集，常规构建与产物绝不包含
        if (rootProject.hasProperty("e33devtest")) {
            java.srcDir(rootProject.file("common/src/devtest/java"))
        }
    }
    // 纯逻辑单元测试：所有节点共享 common/src/test，不依赖 Minecraft 运行时
    named("test") {
        java.srcDir(rootProject.file("common/src/test/java"))
        resources.srcDir(rootProject.file("common/src/test/resources"))
    }
}

// 转发行为测试开关到运行 JVM
fun runTestProps(): Array<Pair<String, String>> = arrayOf(
    "e33.runTests" to (System.getProperty("e33.runTests") ?: "false"),
    "e33.testResult" to (System.getProperty("e33.testResult") ?: ""),
    // 版本号由构建期注入，避免各版本 SharedConstants API 差异
    "e33.mcVersion" to mcVersion
)
loomExt.runs {
    named("client") {
        val sp = getSystemProperties()
        runTestProps().forEach { (k, v) -> sp.put(k, v) }
    }
    named("server") {
        val sp = getSystemProperties()
        runTestProps().forEach { (k, v) -> sp.put(k, v) }
    }
}

// 元数据占位符取值
val metadataTokens = mapOf(
    "mod_id" to rootProject.property("mod_id").toString(),
    "mod_name" to rootProject.property("mod_name").toString(),
    "mod_description" to rootProject.property("mod_description").toString(),
    "mod_version" to rootProject.property("mod_version").toString(),
    "minecraft_version" to mcVersion,
    // Fabric 依赖范围：26.4 允许 26.4.x 热修补丁
    "minecraft_dep" to if (nodeVersion == "26.4") ">=26.4 <26.5" else mcVersion,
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

    // 纯逻辑单元测试（JUnit 5），仅在 test 源集可用
    add("testImplementation", "org.junit.jupiter:junit-jupiter:5.10.2")
    add("testRuntimeOnly", "org.junit.platform:junit-platform-launcher:1.10.2")
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
}

// 归档产物可复现：固定时间戳与文件顺序
tasks.withType<AbstractArchiveTask>().configureEach {
    isPreserveFileTimestamps = false
    isReproducibleFileOrder = true
}

// 打包完成后将产物统一收集到根目录 dist/（已在 .gitignore 中忽略）
val collectJar = tasks.register<Copy>("collectJar") {
    from(layout.buildDirectory.dir("libs")) {
        include("${base.archivesName.get()}-${project.version}.jar")
    }
    into(rootProject.layout.projectDirectory.dir("dist"))
    duplicatesStrategy = DuplicatesStrategy.INCLUDE
}
tasks.matching { it.name == "build" }.configureEach {
    finalizedBy(collectJar)
}

// 单元测试使用 JUnit 5 平台，输出失败详情
tasks.test {
    useJUnitPlatform()
    testLogging {
        events("passed", "skipped", "failed")
        setExceptionFormat("full")
    }
}
