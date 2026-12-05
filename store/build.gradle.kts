plugins {
    java
    id("org.springframework.boot")
}

dependencies {
    implementation(project(":contracts"))
    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation("org.springframework.boot:spring-boot-starter-actuator")
}

tasks.bootJar { archiveFileName.set("store.jar") }
