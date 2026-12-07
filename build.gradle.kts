plugins {
    java
}

group = "io.github.crateagegate"
version = "0.4.0"

dependencies {
    // Provided by the server at runtime; never bundled into the jar.
    compileOnly("io.papermc.paper:paper-api:1.21.11-R0.1-SNAPSHOT")
    // ExcellentCrates 7 (the plugin jar carries its public API) and nightcore, the library it is built on.
    compileOnly("maven.modrinth:excellentcrates:${property("excellentcratesVersion")}") { isTransitive = false }
    compileOnly("su.nightexpress.nightcore:main:${property("nightcoreVersion")}") { isTransitive = false }

    // Tests run without a server; they read the bundled YAML files with the Paper API.
    testImplementation("io.papermc.paper:paper-api:1.21.11-R0.1-SNAPSHOT")
    testImplementation(platform("org.junit:junit-bom:5.13.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    // Paper ships the SQLite driver on the server; the storage test needs its own copy.
    testRuntimeOnly("org.xerial:sqlite-jdbc:3.49.1.0")
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release = 25
    options.compilerArgs.add("-Xlint:deprecation")
}

tasks.processResources {
    val props = mapOf("version" to project.version.toString())
    inputs.properties(props)
    filteringCharset = "UTF-8"
    filesMatching("plugin.yml") {
        expand(props)
    }
}

tasks.test {
    useJUnitPlatform()
}

tasks.jar {
    from("LICENSE")
}
