pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}
rootProject.name = "TotallyFreeGames"

include(":app")   // the game picker (the installable app)
include(":core")  // shared contract + helpers every game may use

// Every folder in games/ with a build.gradle.kts is a game module (games/foo -> :games:foo).
file("games").listFiles()
    ?.filter { it.isDirectory && it.resolve("build.gradle.kts").exists() }
    ?.sortedBy { it.name }
    ?.forEach { include(":games:${it.name}") }
