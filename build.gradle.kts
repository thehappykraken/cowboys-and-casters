plugins {
    java
}

group = "com.skyborn"
// CI passes -PbuildId (commit hash or release tag) so every artifact name is unique; local builds use `version`.
val buildId = providers.gradleProperty("buildId")
version = buildId.orElse(providers.gradleProperty("version")).get()

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/") {
        name = "papermc"
    }
}

dependencies {
    if (providers.gradleProperty("offlinePaperApi").orNull == "true") {
        compileOnly(fileTree("../manual-deps") { include("*.jar") })
    } else {
        compileOnly("io.papermc.paper:paper-api:${providers.gradleProperty("paperVersion").get()}")
    }
    if (providers.gradleProperty("offlinePaperApi").orNull == "true") {
        testImplementation(fileTree("../manual-deps") { include("*.jar") })
    } else {
        testImplementation("io.papermc.paper:paper-api:${providers.gradleProperty("paperVersion").get()}")
    }
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    testImplementation(platform("org.junit:junit-bom:5.12.2"))
    testImplementation("org.junit.jupiter:junit-jupiter")
}

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(25))
    withSourcesJar()
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release.set(25)
}

// Keeps the `version=` line of gradle.properties equal to the version of the artifacts being built. It only
// runs when -PbuildId is given and only rewrites the file when the line differs, so it is a no-op otherwise.
// A local -PbuildId build therefore leaves gradle.properties modified; set the line back before committing.
val syncVersionProperty = tasks.register("syncVersionProperty") {
    val propertiesFile = layout.projectDirectory.file("gradle.properties").asFile
    onlyIf { buildId.isPresent }
    doLast {
        val current = propertiesFile.readText()
        val updated = current.replace(Regex("(?m)^version=.*$"), Regex.escapeReplacement("version=${buildId.get()}"))
        if (updated != current) propertiesFile.writeText(updated)
    }
}

tasks.processResources {
    dependsOn(syncVersionProperty)
    val properties = mapOf("version" to project.version)
    inputs.properties(properties)
    filesMatching("paper-plugin.yml") { expand(properties) }
    // The datapack ships inside the JAR; the resource pack is a separate hosted ZIP.
    exclude("resource-pack/**")
}

tasks.test {
    useJUnitPlatform()
}

tasks.jar {
    archiveBaseName.set("forager-paper")
    manifest.attributes["Implementation-Version"] = project.version
}

tasks.register<Zip>("resourcePack") {
    group = "distribution"
    archiveFileName.set("forager-resource-pack-${project.version}.zip")
    destinationDirectory.set(layout.buildDirectory.dir("distributions"))
    from("src/main/resources/resource-pack")
}

tasks.named("assemble") { dependsOn("resourcePack") }

tasks.register<Exec>("validateForagerContent") {
    group = "verification"
    description = "Validates Paper content, recipes, item mappings, and campaign definitions."
    val windows = System.getProperty("os.name").lowercase().contains("windows")
    commandLine(if (windows) listOf("py", "-3", "tools/validate_paper_port.py") else listOf("python3", "tools/validate_paper_port.py"))
}

tasks.named("check") {
    dependsOn("validateForagerContent")
}

// Validate the bytes that deployment actually installs, including the embedded datapack.
tasks.register<Exec>("validateDistribution") {
    group = "verification"
    dependsOn("jar", "resourcePack")
    val windows = System.getProperty("os.name").lowercase().contains("windows")
    commandLine(if (windows) listOf("py", "-3", "tools/validate_distribution.py") else listOf("python3", "tools/validate_distribution.py"))
}
tasks.named("check") { dependsOn("validateDistribution") }

tasks.register<Exec>("validateDeepvault") {
    group = "verification"
    val windows = System.getProperty("os.name").lowercase().contains("windows")
    commandLine(if (windows) listOf("py", "-3", "tools/validate_release.py") else listOf("python3", "tools/validate_release.py"))
}
tasks.named("check") { dependsOn("validateDeepvault") }
