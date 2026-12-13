plugins {
    java
    // The canvas sends its own packets, so it needs the server's own classes and not just the API.
    id("io.papermc.paperweight.userdev") version "2.0.0-beta.24"
}

group = "ro.nibiru"
version = "0.3.2"

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
}

val paper = "26.4.build.64-alpha"

dependencies {
    paperweight.paperDevBundle(paper)
    compileOnly("ro.nibiru:nibiru-core-api:0.4.4")
    testImplementation("ro.nibiru:nibiru-core-api:0.4.4")
    testImplementation("io.papermc.paper:paper-api:$paper")
    testImplementation("org.junit.jupiter:junit-jupiter:5.13.4")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

java { toolchain.languageVersion.set(JavaLanguageVersion.of(25)) }

tasks.withType<JavaCompile> { options.encoding = "UTF-8" }
tasks.processResources { filesMatching("paper-plugin.yml") { expand("version" to project.version) } }
tasks.jar { archiveFileName.set("NibiruUI-${project.version}.jar") }
tasks.test {
    useJUnitPlatform()
    // ScreensTest writes every screen here as JSON; tools/render_ui.py turns it into PNG previews.
    systemProperty("ui.dump", layout.buildDirectory.file("ui-dump.json").get().asFile.path)
}
