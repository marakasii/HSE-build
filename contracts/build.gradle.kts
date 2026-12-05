plugins { `java-library` }

dependencies {
    api(platform("org.springframework.boot:spring-boot-dependencies:4.1.1"))
    api("org.springframework:spring-webmvc")
    implementation("org.springframework:spring-tx")
    implementation("org.slf4j:slf4j-api")
}
