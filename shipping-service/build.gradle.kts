plugins {
    id("kafka-playground.spring-boot-conventions")
}

dependencies {
    implementation(project(":shared:common-lib"))
    implementation(project(":shared:schemas"))
}
