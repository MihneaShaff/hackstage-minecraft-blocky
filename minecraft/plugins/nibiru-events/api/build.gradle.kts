plugins {
    `java-library`
}

// Own group, so this "api" project never shares coordinates (ro.nibiru:api) with NibiruCore's "api" project
// in the composite build (settings.gradle.kts includes ../nibiru-core).
group = "ro.nibiru.events"

dependencies {
    compileOnly("io.papermc.paper:paper-api:${property("paperApiVersion")}")
}