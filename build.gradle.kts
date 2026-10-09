plugins {
    java
}

group = "com.skyborn"
version = providers.gradleProperty("version").get()

repositories {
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

tasks.processResources {
    val properties = mapOf("version" to project.version)
    inputs.properties(properties)
    filesMatching("plugin.yml") { expand(properties) }
    exclude("resource-pack/**", "datapack/**")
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

tasks.register<Zip>("dataPack") {
    group = "distribution"
    archiveFileName.set("forager-datapack-${project.version}.zip")
    destinationDirectory.set(layout.buildDirectory.dir("distributions"))
    from("src/main/resources/datapack")
}

tasks.named("assemble") { dependsOn("resourcePack", "dataPack") }

tasks.register<Exec>("validateForagerContent") {
    group = "verification"
    description = "Validates Paper content, recipes, item mappings, and campaign definitions."
    val windows = System.getProperty("os.name").lowercase().contains("windows")
    commandLine(if (windows) listOf("py", "-3", "tools/validate_paper_port.py") else listOf("python3", "tools/validate_paper_port.py"))
}

tasks.named("check") {
    dependsOn("validateForagerContent")
}
