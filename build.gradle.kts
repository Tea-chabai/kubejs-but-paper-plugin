plugins {
    `java-library`
    // Fat jar: bundles the plugin's runtime dependencies into one deployable jar.
    id("com.gradleup.shadow") version "9.6.1"
}

group = "net.kubecraft"
version = "0.1.0"

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
    // CraftEngine API (stable: only the api package is guaranteed).
    maven("https://repo.momirealms.net/releases/")
}

dependencies {
    // The Paper server provides this API at runtime, so it must not be bundled.
    compileOnly("io.papermc.paper:paper-api:26.3.build.+")
    // CraftEngine is a soft dependency: compiled against, never bundled.
    compileOnly("net.momirealms:craft-engine-core:26.11")
    compileOnly("net.momirealms:craft-engine-bukkit:26.11")
    // Rhino: the same JavaScript engine family KubeJS uses.
    implementation("org.mozilla:rhino:1.7.15")
}

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
}

val haloContentZip by tasks.registering(Zip::class) {
    archiveBaseName.set("kubejs-halo-content")
    from("examples/halo-content")
    isPreserveFileTimestamps = false
    isReproducibleFileOrder = true
}

tasks {
    shadowJar {
        archiveBaseName.set("kubejs")
        archiveClassifier.set("")
        // Keep Rhino private to the plugin so it cannot clash with another plugin's copy.
        relocate("org.mozilla.javascript", "net.kubecraft.libs.rhino")
    }
    assemble {
        dependsOn(shadowJar, haloContentZip)
    }
    processResources {
        // Keep plugin.yml in sync with the build version.
        filesMatching("plugin.yml") {
            expand("version" to version)
        }
    }
}

tasks.test {
    failOnNoDiscoveredTests = false
}

val generatedPackTest by tasks.registering(JavaExec::class) {
    dependsOn(tasks.testClasses)
    classpath = sourceSets["test"].runtimeClasspath
    mainClass.set("net.kubecraft.craftengine.GeneratedPackTest")
}

tasks.check {
    dependsOn(generatedPackTest)
}
