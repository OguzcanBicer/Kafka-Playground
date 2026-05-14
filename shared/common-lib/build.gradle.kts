plugins {
    id("kafka-playground.java-conventions")
}

dependencies {
    // Provided transitively by every consuming Spring Boot service — compile-only here
    // so common-lib does not impose a specific Spring/Servlet version on consumers.
    compileOnly("jakarta.servlet:jakarta.servlet-api:6.0.0")
    // spring-web exposes OncePerRequestFilter; spring-context supplies EnvironmentAware
    // (a transitive supertype reference resolved at compile time). Without it javac fails
    // with "cannot access EnvironmentAware". spring-beans is required for the same reason.
    compileOnly("org.springframework:spring-web:6.2.0")
    compileOnly("org.springframework:spring-context:6.2.0")
    compileOnly("org.springframework:spring-beans:6.2.0")
    compileOnly("org.springframework:spring-core:6.2.0")
    compileOnly(libs.kafka.clients)

    // SLF4J is used heavily across the library surface; expose to consumers.
    api("org.slf4j:slf4j-api:2.0.16")
}
