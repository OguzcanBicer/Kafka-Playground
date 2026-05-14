import org.gradle.api.artifacts.VersionCatalogsExtension

plugins {
    id("kafka-playground.java-conventions")
    id("org.springframework.boot")
    id("io.spring.dependency-management")
}

val libs = the<VersionCatalogsExtension>().named("libs")

dependencies {
    "implementation"(libs.findLibrary("spring-boot-starter-web").get())
    "implementation"(libs.findLibrary("spring-boot-starter-actuator").get())
    "implementation"(libs.findLibrary("spring-boot-starter-validation").get())

    // Observability defaults — every service exposes Prometheus + emits OTel traces.
    "implementation"(libs.findLibrary("micrometer-registry-prometheus").get())
    "implementation"(libs.findLibrary("micrometer-tracing-bridge-otel").get())
    "implementation"(libs.findLibrary("otel-exporter-otlp").get())
    "implementation"(libs.findLibrary("logstash-logback-encoder").get())

    "testImplementation"(libs.findLibrary("spring-boot-starter-test").get())
}

// Runnable apps only ship as bootJar; the plain jar would be missing the loader manifest.
tasks.named<Jar>("jar") {
    enabled = false
}
