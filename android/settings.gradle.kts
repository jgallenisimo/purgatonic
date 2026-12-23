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
        // Només per a les captures (-Pcaptures): rèplica de Maven Central de Google, per si Central limita.
        if (providers.gradleProperty("captures").isPresent) maven("https://maven-central.storage-download.googleapis.com/maven2")
        google()
        mavenCentral()
    }
}
rootProject.name = "CelloDroneProves"
include(":app")
