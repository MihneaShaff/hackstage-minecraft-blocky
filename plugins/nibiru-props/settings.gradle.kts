rootProject.name = "NibiruProps"

// Core API straight from the repo (docs/CORE-API.md). The tests also run the world generator of the core plugin.
includeBuild("../nibiru-core") {
    dependencySubstitution {
        substitute(module("ro.nibiru:nibiru-core-api")).using(project(":api"))
        substitute(module("ro.nibiru:nibiru-core-plugin")).using(project(":plugin"))
    }
}
