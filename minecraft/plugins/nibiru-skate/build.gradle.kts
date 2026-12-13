plugins { java }

group = "ro.nibiru"
version = "0.1.2"

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
}

val paper = "io.papermc.paper:paper-api:26.4.build.64-alpha"

dependencies {
    compileOnly(paper)
    compileOnly("ro.nibiru:nibiru-core-api:0.4.4")
    testImplementation(paper)
    testImplementation("ro.nibiru:nibiru-core-api:0.4.4")
    testImplementation("org.junit.jupiter:junit-jupiter:5.13.4")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

java { toolchain.languageVersion.set(JavaLanguageVersion.of(25)) }

tasks.withType<JavaCompile> { options.encoding = "UTF-8" }
tasks.processResources {
    val version = project.version.toString()
    inputs.property("version", version)
    filesMatching("plugin.yml") { expand("version" to version) }
    // The park is measured by models/skate/surface.py. A new geometry only needs a rebuild of this plugin.
    from("../../layouts") { include("skate.json", "skate-surface.bin") }
    from("../../resourcepack/assets/nibiru/textures/entity/npc") { include("teen_*.png", "artist_*.png", "staff_1.png"); into("skins") }
}
tasks.jar { archiveFileName.set("NibiruSkate-${project.version}.jar") }
tasks.test {
    useJUnitPlatform()
    systemProperty("java.awt.headless", "true")
    testLogging {
        showStandardStreams = true
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
        events("failed")
    }
}
