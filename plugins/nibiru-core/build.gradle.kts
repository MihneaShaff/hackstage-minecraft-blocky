plugins {
    java
}

group = "ro.nibiru"
version = "0.1.0"

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
}

dependencies {
    // Built against the server's version (26.3). 26.4 clients connect through ViaVersion.
    compileOnly("io.papermc.paper:paper-api:26.3.build.273-stable")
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
