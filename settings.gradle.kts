dependencyResolutionManagement {
    repositoriesMode = RepositoriesMode.FAIL_ON_PROJECT_REPOS
    repositories {
        mavenCentral()
        maven("https://repo.papermc.io/repository/maven-public/") {
            name = "papermc"
        }
        // ExcellentCrates 6.6.1 is published on Modrinth's Maven endpoint (byte-identical to the release jar).
        maven("https://api.modrinth.com/maven") {
            name = "modrinth"
            content {
                includeGroup("maven.modrinth")
            }
        }
        // nightcore, the library ExcellentCrates is built on, from its author's public repository.
        maven("https://repo.nightexpressdev.com/releases") {
            name = "nightexpress"
            content {
                includeGroup("su.nightexpress.nightcore")
            }
        }
    }
}

rootProject.name = "CrateAgeGate"
