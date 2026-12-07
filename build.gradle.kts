plugins {
    application
}

group = "com.github.chain-of-trust-lab"
description = "Bootstraps the issuer and the role credentials of the chain of trust"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
        vendor = JvmVendorSpec.ADOPTIUM
    }
}

dependencyLocking {
    lockAllConfigurations()
}

repositories {
    mavenCentral()
}

dependencies {
    implementation("com.fasterxml.jackson.core:jackson-databind:2.18.12")
    testImplementation(platform("org.junit:junit-bom:6.1.3"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testImplementation("org.assertj:assertj-core:3.27.7")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

application {
    mainClass = "com.github.chainoftrustlab.bootstrap.Main"
}

tasks.withType<Test> {
    useJUnitPlatform()
    // the fake admin APIs answer for <agent>.test on 127.0.0.1
    systemProperty("jdk.net.hosts.file", layout.projectDirectory.file("src/test/resources/hosts").asFile.path)
}

// one jar with the dependencies inside, built without the Shadow plugin: one plugin less to trust
tasks.register<Jar>("fatJar") {
    group = "build"
    description = "Builds build/libs/bootstrap.jar with its dependencies inside"
    archiveFileName = "bootstrap.jar"
    manifest {
        attributes(
            "Main-Class" to application.mainClass,
            "Multi-Release" to "true", // jackson ships classes for newer Java versions under META-INF/versions
        )
    }
    from(sourceSets.main.map { it.output })
    dependsOn(configurations.runtimeClasspath)
    from(configurations.runtimeClasspath.map { classpath -> classpath.map { zipTree(it) } }) {
        exclude(
            "META-INF/MANIFEST.MF",
            "META-INF/*.SF",
            "META-INF/*.DSA",
            "META-INF/*.RSA",
            "module-info.class",
            "META-INF/versions/*/module-info.class"
        )
    }
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
}

// the same commit always gives the same jar, so anyone can rebuild a release and compare its sha256
tasks.withType<AbstractArchiveTask>().configureEach {
    isPreserveFileTimestamps = false
    isReproducibleFileOrder = true
}
