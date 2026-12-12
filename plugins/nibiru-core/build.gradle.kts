plugins {
    java
}

group = "ro.nibiru"
version = "0.2.1"

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
    maven("https://maven.enginehub.org/repo/")
}

dependencies {
    // Built against the server version (26.4). 26.3 clients connect through ViaBackwards.
    compileOnly("io.papermc.paper:paper-api:26.4.build.64-alpha")
    // Optional: structure generators use WorldEdit (or FAWE, API-compatible) when present.
    compileOnly("com.sk89q.worldedit:worldedit-bukkit:7.4.6") { isTransitive = false }
    compileOnly("com.sk89q.worldedit:worldedit-core:7.4.6") { isTransitive = false }
}

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(25))
}

tasks.processResources {
    filesMatching("plugin.yml") { expand("version" to project.version) }
}

tasks.jar {
    archiveFileName.set("NibiruCore-${project.version}.jar")
}
