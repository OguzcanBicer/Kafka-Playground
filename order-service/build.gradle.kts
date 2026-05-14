plugins {
    id("kafka-playground.spring-boot-conventions")
}

dependencies {
    implementation(project(":shared:common-lib"))
    implementation(project(":shared:schemas"))

    implementation(libs.spring.kafka)
    implementation(libs.kafka.avro.serializer)
    implementation(libs.spring.boot.starter.data.jpa)

    runtimeOnly(libs.postgresql)
    runtimeOnly(libs.flyway.core)
    runtimeOnly(libs.flyway.database.postgresql)

    testImplementation(libs.spring.kafka.test)
    testImplementation(libs.testcontainers.junit)
    testImplementation(libs.testcontainers.postgresql)
    testImplementation(libs.testcontainers.kafka)
}
