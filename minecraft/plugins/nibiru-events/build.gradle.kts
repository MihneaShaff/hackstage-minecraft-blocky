import java.security.MessageDigest

plugins {
    base
}

allprojects {
    group = property("group") as String
    version = property("version") as String

    repositories {
        mavenCentral()
        maven("https://repo.papermc.io/repository/maven-public/")
    }
}

subprojects {
    apply(plugin = "java")

    extensions.configure<JavaPluginExtension> {
        toolchain.languageVersion.set(JavaLanguageVersion.of(25))
    }

    tasks.withType<JavaCompile>().configureEach {
        options.encoding = "UTF-8"
        options.release.set(25)
        options.compilerArgs.add("-Xlint:deprecation")
    }

    dependencies {
        "testImplementation"(platform("org.junit:junit-bom:5.13.4"))
        "testImplementation"("org.junit.jupiter:junit-jupiter")
        "testRuntimeOnly"("org.junit.platform:junit-platform-launcher")
    }

    tasks.withType<Test>().configureEach {
        useJUnitPlatform()
    }
}

// ---------------------------------------------------------------------------
// Resource pack (folderul resourcepack/ din radacina repo-ului):
// ./gradlew packZip -> build/resourcepack/nibiru-pack.zip (+ .sha1)
// ---------------------------------------------------------------------------
tasks.register<Zip>("packZip") {
    group = "nibiru"
    description = "Impacheteaza resourcepack/ (radacina repo-ului) intr-un zip gata de servit jucatorilor."
    from(layout.projectDirectory.dir("../../resourcepack"))
    archiveFileName.set("nibiru-pack.zip")
    destinationDirectory.set(layout.buildDirectory.dir("resourcepack"))
    isPreserveFileTimestamps = false
    isReproducibleFileOrder = true

    doLast {
        val zip = archiveFile.get().asFile
        val sha1 = MessageDigest.getInstance("SHA-1").digest(zip.readBytes())
            .joinToString("") { "%02x".format(it) }
        File(zip.parentFile, "nibiru-pack.zip.sha1").writeText(sha1)
        println("Resource pack: ${zip.absolutePath}")
        println("SHA-1: $sha1")
    }
}

// ---------------------------------------------------------------------------
// ItemsAdder: un server poate trimite un singur resource pack. Cu ItemsAdder, el il construieste,
// deci ii dam asset-urile noastre in formatul lui de "contents":
// ./gradlew itemsAdderContents -> build/itemsadder/contents/nibiru/resourcepack/assets/nibiru/...
// Copiaza folderul build/itemsadder/contents/nibiru in plugins/ItemsAdder/contents/ si ruleaza /iazip.
// ---------------------------------------------------------------------------
tasks.register<Sync>("itemsAdderContents") {
    group = "nibiru"
    description = "Pregateste asset-urile din resourcepack/ pentru plugins/ItemsAdder/contents/nibiru/."
    from(layout.projectDirectory.dir("../../resourcepack/assets")) {
        into("nibiru/resourcepack/assets")
    }
    into(layout.buildDirectory.dir("itemsadder/contents"))
    doLast {
        println("ItemsAdder contents: ${destinationDir.absolutePath}${File.separator}nibiru")
    }
}
