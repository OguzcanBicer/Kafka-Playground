pluginManagement {
    // Composite include — convention plugins live in ./build-logic and are applied by id.
    includeBuild("build-logic")
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "0.8.0"
}

dependencyResolutionManagement {
    // Central repo declaration; prevents accidental drift via per-project repositories blocks.
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        mavenCentral()
        maven {
            name = "confluent"
            url = uri("https://packages.confluent.io/maven/")
        }
    }
}

rootProject.name = "kafka-playground"

include(
    "shared:schemas",
    "shared:common-lib",
    "order-service",
    "inventory-service",
    "payment-service",
    "shipping-service",
    "notification-service",
    "analytics-service",
)
