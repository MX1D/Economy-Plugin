plugins {
    id("java-library")
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:1.20.6-R0.1-SNAPSHOT")

    implementation("com.zaxxer:HikariCP:6.0.0")
    implementation("com.mysql:mysql-connector-j:9.1.0")
    implementation("commons-codec:commons-codec:1.9")

    implementation("redis.clients:jedis:5.2.0") {
        exclude(group = "com.google.code.gson", module = "gson")
    }
}