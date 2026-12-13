// NibiruCore plugin: the implementation. Output: plugin/build/libs/NibiruCore-<version>.jar (api classes included).
dependencies {
    implementation(project(":api"))
    compileOnly("io.github.toxicity188:bettermodel-bukkit-api:3.8.0")
    // Optional: structure generators use WorldEdit (or FAWE, API-compatible) when present.
    compileOnly("com.sk89q.worldedit:worldedit-bukkit:7.4.6") { isTransitive = false }
    compileOnly("com.sk89q.worldedit:worldedit-core:7.4.6") { isTransitive = false }
}

tasks.processResources {
    val version = project.version.toString()
    from(rootProject.file("../../layouts")) { include("skate.json", "skate-profiles.tsv") }
    inputs.property("version", version)
    filesMatching("plugin.yml") { expand("version" to version) }
}

tasks.jar {
    archiveFileName.set("NibiruCore-${project.version}.jar")
    // Bundle the api classes so the server needs a single jar. runtimeClasspath = the api jar only
    // (paper-api and WorldEdit are compileOnly, provided by the server).
    dependsOn(configurations.runtimeClasspath)
    from({ configurations.runtimeClasspath.get().filter { it.name.endsWith(".jar") }.map { zipTree(it) } }) {
        exclude("META-INF/MANIFEST.MF")
    }
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
}

// Default base pack.mcmeta shipped in the jar, copied from the repo's resourcepack/ (single source of truth).
tasks.processResources {
    from(rootProject.file("../../resourcepack/pack.mcmeta")) { into("resourcepack-default") }
}
