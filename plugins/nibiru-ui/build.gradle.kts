plugins { java }

group = "ro.nibiru"
version = "0.1.0"

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
}

val paper = "io.papermc.paper:paper-api:26.4.build.64-alpha"

dependencies {
    compileOnly(paper)
    compileOnly("ro.nibiru:nibiru-core-api:0.4.0")
    testImplementation(paper)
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
