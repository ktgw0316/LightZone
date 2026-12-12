import org.gradle.api.tasks.Exec
import org.gradle.api.tasks.compile.JavaCompile
import org.gradle.kotlin.dsl.*

plugins {
    application
    java
}

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
}

group = "com.lightcrafts"
version = rootProject.file("lightcrafts/version.txt").readText().trim().substringBefore('~')

repositories {
    google()
    mavenCentral()
    maven { url = uri("https://repo.osgeo.org/repository/release/") }
    maven { url = uri("../offline-repository") }
}

val jetbrainsAnnotation = "org.jetbrains:annotations:26.0.2-1"
val lombok = "org.projectlombok:lombok:1.18.42"
dependencies {
    annotationProcessor(jetbrainsAnnotation)
    annotationProcessor(lombok)
    compileOnly(jetbrainsAnnotation)
    compileOnly(lombok)
    implementation("org.slf4j:slf4j-api:2.0.17")
    runtimeOnly("ch.qos.logback:logback-classic:1.5.25")
    testCompileOnly(jetbrainsAnnotation)
    testImplementation(kotlin("test"))
    testImplementation("io.kotest:kotest-runner-junit5-jvm:5.9.1")
    testImplementation("org.assertj:assertj-core:3.27.7")
    testImplementation(platform("org.junit:junit-bom:5.14.2"))
    testImplementation("org.junit.jupiter:junit-jupiter-api")
    testImplementation("org.junit.jupiter:junit-jupiter-engine")
    testImplementation("org.junit.jupiter:junit-jupiter-params")
}
configurations.runtimeClasspath {
    // Omit metadata-only Compose aliases that collide with the androidx desktop jar filenames.
    exclude(group = "org.jetbrains.compose.runtime", module = "runtime-desktop")
    exclude(group = "org.jetbrains.compose.runtime", module = "runtime-saveable-desktop")
}
application {
    applicationName = "LightZone"
    applicationDefaultJvmArgs += listOf(
        "--add-exports=java.desktop/sun.awt.image=ALL-UNNAMED",
        "--enable-native-access=ALL-UNNAMED",
        "-Xmx512m",
    )
}

val os = System.getProperty("os.name").lowercase()
val MAKE = with(os) {
    when {
        startsWith("sun") -> "gmake"
        endsWith("bsd") -> "gmake"
        else -> "make"
    }
}
tasks {
    withType<JavaCompile> {
        options.encoding = "UTF-8"
        options.compilerArgs = listOf("-h", file("javah").absolutePath, "-proc:full")
        sourceCompatibility = "25"
        targetCompatibility = "25"
    }
    test {
        useJUnitPlatform()
        jvmArgs("--enable-native-access=ALL-UNNAMED")
        testLogging {
            events("passed", "skipped", "failed")
        }
        workingDir = file("products")
    }
    run.get().workingDir = file("products")
    register<Exec> ("products") {
        commandLine(MAKE, "-C", "products", "-j")
    }
    register<Exec> ("cleanProducts") {
        commandLine(MAKE, "-C", "products", "-j", "-s", "clean")
    }
    build {
        dependsOn("products")
    }
    clean {
        dependsOn("cleanProducts")
    }
    if (file("jnisrc").exists()) {
        register<Exec> ("jni") {
            dependsOn("classes")
            commandLine(MAKE, "-C", "jnisrc")
        }
        register<Exec> ("cleanJni") {
            commandLine(MAKE, "-C", "jnisrc", "-j", "-s", "distclean")
        }
        build {
            dependsOn("jni")
        }
        clean {
            dependsOn("cleanJni")
        }
    }
    if (os.contains("windows") && System.getenv("MSSDK_HOME") == null) {
        withType<Exec>().configureEach {
            val msSdkHome = "/c/Program Files (x86)/Windows Kits/10/Lib/10.0.22621.0"
            environment("MSSDK_HOME", msSdkHome)
        }
    }
}
