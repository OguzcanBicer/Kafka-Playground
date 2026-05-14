import com.github.davidmc24.gradle.plugin.avro.AvroExtension
import org.gradle.api.artifacts.VersionCatalogsExtension

plugins {
    id("kafka-playground.java-conventions")
    id("com.github.davidmc24.gradle.plugin.avro")
}

val libs = the<VersionCatalogsExtension>().named("libs")

// Reach the extension by explicit type rather than the generated `avro` accessor:
// Kotlin DSL accessor generation for third-party plugins inside precompiled
// convention scripts is fragile across IDE versions; configure<T> is bulletproof.
configure<AvroExtension> {
    // java.lang.String (default is CharSequence — unfriendly for application code).
    stringType.set("String")
    // Immutable-style POJOs: private fields, no setters.
    fieldVisibility.set("PRIVATE")
    isCreateSetters.set(false)
    // decimal logicalType is enabled by default in davidmc24 plugin 1.9+, no toggle needed.
    outputCharacterEncoding.set("UTF-8")
}

dependencies {
    // Expose the Avro runtime to consumers of the generated POJOs.
    "api"(libs.findLibrary("avro").get())
}
