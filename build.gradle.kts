plugins {
    kotlin("jvm") version "1.9.25"
    kotlin("plugin.spring") version "1.9.25"
    id("org.springframework.boot") version "3.3.4"
    id("io.spring.dependency-management") version "1.1.6"
}

group = "systems.ajax.air-save-continuous-tests"
version = "0.0.1-SNAPSHOT"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(17)
    }
}

repositories {
    mavenCentral()
}

dependencies {
    implementation("org.springframework.boot:spring-boot-starter-web")
    implementation("com.fasterxml.jackson.module:jackson-module-kotlin")
    implementation("com.microsoft.playwright:playwright:1.47.0")
    implementation("org.awaitility:awaitility-kotlin:4.2.2")
    implementation("com.datadoghq:java-dogstatsd-client:4.4.2")
    implementation(platform("software.amazon.awssdk:bom:2.24.13"))
    implementation("software.amazon.awssdk:sqs")
}

tasks.named<org.springframework.boot.gradle.tasks.bundling.BootJar>("bootJar") {
    archiveFileName.set("air-save-continuous-tests.jar")
}
