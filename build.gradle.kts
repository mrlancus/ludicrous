plugins {
    id("net.fabricmc.fabric-loom") version "1.20.2"
    `java-library`
}

val modVersion = property("mod_version") as String
val minecraftVersion = property("minecraft_version") as String
val loaderVersion = property("loader_version") as String
val modmenuVersion = property("modmenu_version") as String
val archivesBaseName = property("archives_base_name") as String

version = "$modVersion+$minecraftVersion"
group = property("maven_group") as String

base {
    archivesName.set(archivesBaseName)
}

loom {
    accessWidenerPath.set(file("src/main/resources/ludicrous.accesswidener"))
}

repositories {
    maven("https://maven.fabricmc.net/") {
        name = "Fabric"
    }
    maven("https://maven.terraformersmc.com/releases/") {
        name = "TerraformersMC"
    }
    mavenCentral()
}

dependencies {
    minecraft("com.mojang:minecraft:$minecraftVersion")
    implementation("net.fabricmc:fabric-loader:$loaderVersion")

    // Optional Mod Menu integration — compileOnly so players NEVER need Mod Menu installed.
    compileOnly("com.terraformersmc:modmenu:$modmenuVersion") {
        isTransitive = false
    }

    // Unit testing (JUnit 5)
    testImplementation(platform("org.junit:junit-bom:5.11.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

java {
    withSourcesJar()
    sourceCompatibility = JavaVersion.VERSION_25
    targetCompatibility = JavaVersion.VERSION_25
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(25))
    }
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release.set(25)
    options.compilerArgs.addAll(listOf("-Xlint:deprecation", "-Xlint:unchecked"))
}

tasks.processResources {
    val expandProps = mapOf(
        "version" to project.version.toString(),
        "minecraft_version" to minecraftVersion,
        "loader_version" to loaderVersion
    )
    inputs.properties(expandProps)

    filesMatching("fabric.mod.json") {
        expand(expandProps)
    }
}

tasks.jar {
    from("LICENSE") {
        rename { "${it}_${archivesBaseName}" }
    }
}

tasks.test {
    useJUnitPlatform()
}
