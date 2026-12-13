rootProject.name = "NibiruCourier"

// Core API straight from the repo (docs/CORE-API.md).
includeBuild("../nibiru-core") {
    dependencySubstitution {
        substitute(module("ro.nibiru:nibiru-core-api")).using(project(":api"))
    }
}
