rootProject.name = "NibiruEvents"

include("api")
include("plugin")

// NibiruCore API straight from the repo (docs/CORE-API.md): no publish step, always in sync with ey's core sources.
// NibiruEvents is the "events" module of the core; without NibiruCore on the server it still runs on its own.
includeBuild("../nibiru-core") {
    dependencySubstitution {
        substitute(module("ro.nibiru:nibiru-core-api")).using(project(":api"))
    }
}