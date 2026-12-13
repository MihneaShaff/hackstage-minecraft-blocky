rootProject.name = "NibiruPlaza"

// Core API straight from the repo (docs/CORE-API.md).
includeBuild("../nibiru-core") {
    dependencySubstitution {
        substitute(module("ro.nibiru:nibiru-core-api")).using(project(":api"))
    }
}

// Only for ro.nibiru.events.api.screen: the score on the LED screens (docs/SCREENS.md).
includeBuild("../nibiru-events") {
    dependencySubstitution {
        substitute(module("ro.nibiru.events:api")).using(project(":api"))
    }
}
