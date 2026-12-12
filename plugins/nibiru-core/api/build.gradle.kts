// NibiruCore API: what modules compile against. Only interfaces, records, enums and Bukkit events.
// Consumed by other Gradle builds in the repo through includeBuild (see docs/CORE-API.md), or from mavenLocal.
plugins {
    `java-library`
    `maven-publish`
}

java {
    withSourcesJar()
}

base {
    archivesName.set("nibiru-core-api")
}

publishing {
    publications {
        create<MavenPublication>("api") {
            artifactId = "nibiru-core-api"
            from(components["java"])
        }
    }
}
