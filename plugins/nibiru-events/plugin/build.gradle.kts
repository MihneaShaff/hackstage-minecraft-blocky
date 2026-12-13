dependencies {
    compileOnly("io.papermc.paper:paper-api:${property("paperApiVersion")}")
    // BetterModel (optional): fixture rigs animated from Blockbench models. Only loaded when the plugin is on the server.
    compileOnly("io.github.toxicity188:bettermodel-bukkit-api:${property("betterModelVersion")}")
    // NibiruCore API (compileOnly: NibiruCore provides it at runtime; never shade it). Only ro.nibiru.events.core uses it.
    compileOnly("ro.nibiru:nibiru-core-api:${property("nibiruCoreApiVersion")}")
    implementation(project(":api"))
    testImplementation("io.papermc.paper:paper-api:${property("paperApiVersion")}")
    testImplementation("ro.nibiru:nibiru-core-api:${property("nibiruCoreApiVersion")}")
}

tasks.processResources {
    val props = mapOf("version" to project.version)
    inputs.properties(props)
    filesMatching("plugin.yml") { expand(props) }
    from(rootProject.file("../../layouts")) { into("layouts"); include("brands.json", "zipline.json", "lunapark.json") }
    // The prize wheel website (repo web/, made with Codex) is served from the jar by ro.nibiru.events.web.WheelSite.
    from(rootProject.file("../../web")) { into("web"); exclude("README.md") }
    // The generated blocks that the ride models replace (exported by models/rides/sample.sh).
    from(rootProject.file("../../models/rides/swaps")) { into("rides/swaps") }
}

// Pluginul final include si clasele din :api, ca sa fie un singur jar: NibiruEvents-<versiune>.jar
tasks.jar {
    archiveFileName.set("NibiruEvents-${project.version}.jar")
    dependsOn(":api:classes")
    from(project(":api").extensions.getByType<SourceSetContainer>()["main"].output)
}