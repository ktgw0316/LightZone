plugins {
    `java-library`
}

group = "org.lightzone"
version = rootProject.file("lightcrafts/version.txt").readText().trim().substringBefore('~')

repositories {
    mavenCentral()
}

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
}

dependencies {
    implementation("com.github.openjson:openjson:1.0.13")
    testImplementation(platform("org.junit:junit-bom:5.14.2"))
    testImplementation("org.junit.jupiter:junit-jupiter-api")
    testRuntimeOnly("org.junit.jupiter:junit-jupiter-engine")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

val nativePlatform = when {
    System.getProperty("os.name").lowercase().startsWith("mac") -> "macos"
    System.getProperty("os.name").lowercase().startsWith("windows") -> "windows"
    else -> "linux"
}
val nativeLibrary = when (nativePlatform) {
    "macos" -> "liblzrawler.dylib"
    "windows" -> "lzrawler.dll"
    else -> "liblzrawler.so"
}

tasks.processResources {
    dependsOn(":lightcrafts:buildRawlerNative")
    from("../lightcrafts/coprocesses/rawler-ffi/target/release") {
        include(nativeLibrary)
        into("META-INF/native/$nativePlatform")
    }
}

tasks.test {
    useJUnitPlatform()
    jvmArgs("--enable-native-access=ALL-UNNAMED")
    systemProperty(
        "rawler.test.raw",
        System.getProperty("rawler.test.raw", "/tmp/Canon_EOS_R6_Mark_III.CR3")
    )
}
