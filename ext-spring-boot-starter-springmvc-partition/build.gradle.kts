dependencies {
    api(project(":springmvc-partition"))
    api("org.springframework.boot:spring-boot-autoconfigure")

    compileOnly("org.springframework:spring-webmvc")
    compileOnly("tools.jackson.core:jackson-databind")
}