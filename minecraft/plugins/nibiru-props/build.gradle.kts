plugins { java }

group = "ro.nibiru"
version = "0.1.0"

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
}

val paper = "io.papermc.paper:paper-api:26.4.build.64-alpha"

val betterModel = providers.gradleProperty("betterModelJar").orElse(
    "${System.getProperty("user.home")}/.t3/userdata/attachments/nibiru-ui/BetterModel-3.9.0-paper.jar"
)

dependencies {
    compileOnly(files(betterModel))
    compileOnly(paper)
    compileOnly("ro.nibiru:nibiru-core-api:0.4.0")
    testImplementation(paper)
    testImplementation("ro.nibiru:nibiru-core-plugin:0.4.0")
    testImplementation("org.junit.jupiter:junit-jupiter:5.13.4")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

java { toolchain.languageVersion.set(JavaLanguageVersion.of(25)) }

tasks.withType<JavaCompile> { options.encoding = "UTF-8" }
tasks.processResources { filesMatching("paper-plugin.yml") { expand("version" to project.version) } }
tasks.jar { archiveFileName.set("NibiruProps-${project.version}.jar") }
tasks.test {
    useJUnitPlatform()
    testLogging { exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL }
    inputs.dir("../../models")
    inputs.file("../../references/maps/nibiru-site-2026.png")
    // -PwriteSwaps regenerates src/main/resources/swap/*.txt from the world generator instead of comparing with it.
    systemProperty("props.write", providers.gradleProperty("writeSwaps").isPresent)
}
