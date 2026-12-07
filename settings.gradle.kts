dependencyResolutionManagement {
    repositoriesMode = RepositoriesMode.FAIL_ON_PROJECT_REPOS
    repositories {
        mavenCentral()
        maven("https://repo.papermc.io/repository/maven-public/") {
            name = "papermc"
        }
        // ExcellentCrates and nightcore are published on Modrinth's Maven endpoint (the release jars).
        maven("https://api.modrinth.com/maven") {
            name = "modrinth"
            content {
                includeGroup("maven.modrinth")
            }
        }
    }
}

rootProject.name = "CrateAgeGate"
