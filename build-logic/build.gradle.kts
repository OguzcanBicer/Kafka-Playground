plugins {
    `kotlin-dsl`
}

// Plugin marker artifacts must be on the build script classpath so the
// convention scripts below can apply them by id without specifying a version.
dependencies {
    implementation(libs.spring.boot.gradle.plugin)
    implementation(libs.spring.dep.mgmt.gradle.plugin)
    implementation(libs.spotless.gradle.plugin)
    implementation(libs.avro.gradle.plugin)
}
