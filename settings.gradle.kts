pluginManagement {
  repositories {
    google {
      content {
        includeGroupByRegex("com\\.android.*")
        includeGroupByRegex("com\\.google.*")
        includeGroupByRegex("androidx.*")
      }
    }
    mavenCentral()
    gradlePluginPortal()
  }
}

plugins { id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0" }

dependencyResolutionManagement {
  repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
  repositories {
    google()
    mavenCentral()
    // LiveKit 2.25.3's documented Android dependency is published on JitPack.
    maven {
      url = uri("https://jitpack.io")
      content { includeGroup("com.github.davidliu") }
    }
  }
}

rootProject.name = "WearWise"

include(":app")
