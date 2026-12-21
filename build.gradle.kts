buildscript {
    dependencies {
        classpath("dk.nuuday.smrbo.platform:openapi-client-spring-boot-starter:0.39")
    }
}

plugins {
    id("dk.nuuday.smrbo.spring.boot") version "1.157"
}

openApiClient {
    definitions.set(
        mapOf(
            "https://iris-service-dev.smrbo.np-nuuazure.dk/v3/api-docs/default" to "iris",
            "https://store-service-dev.smrbo.np-nuuazure.dk/v3/api-docs/default" to "store",
            "https://stock-service-dev.smrbo.np-nuuazure.dk/v3/api-docs/default" to "stock",
            "https://postnord-service-dev.smrbo.np-nuuazure.dk/v3/api-docs/default" to "postnord"
        )
    )
}

dependencies {
    implementation("org.springframework.kafka:spring-kafka")
    implementation("dk.nuuday.smrbo.platform:authentication-spring-boot-starter:0.68")

    implementation("org.liquibase:liquibase-core")

    runtimeOnly("org.postgresql:postgresql")

    testImplementation("org.testcontainers:testcontainers:1.21.4")
    testImplementation("org.testcontainers:junit-jupiter:1.21.4")
    testImplementation("org.testcontainers:postgresql:1.21.4")
    testImplementation("org.testcontainers:kafka:1.21.4")
    testImplementation("org.testcontainers:jdbc:1.21.4")
    testImplementation("org.testcontainers:database-commons:1.21.4")

    implementation("org.apache.pdfbox:pdfbox:2.0.29")

}
