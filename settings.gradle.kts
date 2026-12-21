pluginManagement {
    repositories {
        mavenLocal()
        maven {
            setUrl("https://maven.pkg.github.com/nuuday/smrbo-spring-boot-gradle-plugin")
            credentials {
                username = System.getenv("GITHUB_ACTOR")
                password = System.getenv("GITHUB_TOKEN")
            }
        }
        gradlePluginPortal()
    }
}
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version ("0.4.0")
}
rootProject.name = "smrbo-shipping-service"
