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
    compileOnly("ro.nibiru:nibiru-core-api:0.4.6")
    compileOnly("ro.nibiru.events:api:0.8.1")
    testImplementation(paper)
    testImplementation("ro.nibiru:nibiru-core-api:0.4.6")
    testImplementation("ro.nibiru.events:api:0.8.1")
    testImplementation("org.junit.jupiter:junit-jupiter:5.13.4")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

java { toolchain.languageVersion.set(JavaLanguageVersion.of(25)) }

tasks.withType<JavaCompile> { options.encoding = "UTF-8" }
tasks.processResources {
    filesMatching("paper-plugin.yml") { expand("version" to project.version) }
    // The courts, the brands and their logos come from the one place everybody uses.
    from("../../layouts") { include("brands.json", "brands.yml") }
    from("../nibiru-events/plugin/src/main/resources/screens/plaza") { include("*-32.png"); into("logos") }
}
tasks.jar { archiveFileName.set("NibiruPlaza-${project.version}.jar") }
tasks.test { useJUnitPlatform() }
