plugins {
    java
}

group = "com.skyborn"
// CI passes -PbuildId (commit hash or release tag) so every artifact name is unique; local builds use gradle.properties version.
val buildId = providers.gradleProperty("buildId")
version = buildId.orElse(providers.gradleProperty("version")).get()

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/") {
        name = "papermc"
    }
    maven("https://jitpack.io") {
        name = "jitpack"
        content { includeGroup("com.github.GriefPrevention") }
    }
}

val paperApi: Any = if (providers.gradleProperty("offlinePaperApi").orNull == "true")
    fileTree("../manual-deps") { include("*.jar") }
else "io.papermc.paper:paper-api:${providers.gradleProperty("paperVersion").get()}"

dependencies {
    compileOnly(paperApi)
    // Offline builds supply the GriefPrevention jar through ../manual-deps instead.
    if (providers.gradleProperty("offlinePaperApi").orNull != "true")
        compileOnly("com.github.GriefPrevention:GriefPrevention:16.18.8") { isTransitive = false }
    testImplementation(paperApi)
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    testImplementation(platform("org.junit:junit-bom:5.12.2"))
    testImplementation("org.junit.jupiter:junit-jupiter")
}

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(25))
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release.set(25)
}

tasks.processResources {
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

val windows = System.getProperty("os.name").lowercase().contains("windows")
fun python(vararg args: String) = (if (windows) listOf("py", "-3") else listOf("python3")) + args

tasks.register<Exec>("validateForagerContent") {
    group = "verification"
    description = "Validates Paper content, recipes, item mappings, and campaign definitions."
    commandLine(python("tools/validate_paper_port.py"))
}

// Validate the bytes that deployment actually installs, including the embedded datapack.
tasks.register<Exec>("validateDistribution") {
    group = "verification"
    dependsOn("jar", "resourcePack")
    commandLine(python("tools/validate_distribution.py", project.version.toString()))
}

tasks.register<Exec>("validateStructures") {
    group = "verification"
    commandLine(python("tools/validate_structures.py"))
}

tasks.register<Zip>("bedrockClothingPack") {
    group = "distribution"
    archiveFileName.set("forager-bedrock-clothing-${project.version}.mcpack")
    destinationDirectory.set(layout.buildDirectory.dir("distributions"))
    from("bedrock-clothing")
}
tasks.named("assemble") { dependsOn("bedrockClothingPack") }

tasks.register<Exec>("validateOpenProgression") {
    group = "verification"
    commandLine(python("tools/validate_open_progression.py"))
}

// Guard the model origins and original artwork that server-only tests cannot render.
tasks.register<Exec>("validateEntityPatch") {
    group = "verification"
    commandLine(python("tools/validate_entity_patch.py"))
}

tasks.named("check") { dependsOn("validateForagerContent", "validateDistribution", "validateStructures", "validateOpenProgression", "validateEntityPatch") }
