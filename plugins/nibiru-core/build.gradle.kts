plugins {
    java
}

group = "ro.nibiru"
version = "0.1.1"

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
}

dependencies {
    // Built against the server version (26.4). 26.3 clients connect through ViaBackwards.
    compileOnly("io.papermc.paper:paper-api:26.4.build.64-alpha")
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
