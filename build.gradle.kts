plugins {
    `java`
}

group = "com.example"
version = "1.0.0"

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(21))
    }
}

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:1.21.4-R0.1-SNAPSHOT")
}

tasks {
    processResources {
        filesMatching("plugin.yml") {
            expand("version" to project.version)
        }
    }
}

// For producing a shaded jar if needed later
// tasks.register<Jar>("shadowJar") {
//     archiveClassifier.set("all")
//     from(sourceSets.main.get().output)
//     duplicatesStrategy = DuplicatesStrategy.EXCLUDE
// }
