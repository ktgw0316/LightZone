buildscript {
  repositories {
    gradlePluginPortal()
  }
  dependencies {
    classpath("org.beryx.runtime:org.beryx.runtime.gradle.plugin:2.0.1")
    classpath("org.gradle.kotlin.kotlin-dsl:org.gradle.kotlin.kotlin-dsl.gradle.plugin:6.7.13")
    classpath("org.jetbrains.kotlin.jvm:org.jetbrains.kotlin.jvm.gradle.plugin:2.4.21")
    classpath("org.jetbrains.kotlin:kotlin-reflect:2.4.21")
  }
}
apply(plugin = "org.jetbrains.kotlin.jvm")

plugins {
    id("lightzone.java-conventions")
    id("io.github.jwharm.flatpak-gradle-generator") version "1.8.0"
    id("com.gorylenko.gradle-git-properties") version "4.0.1"
}

tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile>().configureEach {
    compilerOptions.jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_25)
}

dependencies {
    implementation("com.formdev:flatlaf:3.7.1")
    implementation("com.formdev:flatlaf-intellij-themes:3.7.1")
    implementation("com.github.jiconfont:jiconfont-swing:1.0.1")
    implementation("com.github.jiconfont:jiconfont-font_awesome:4.7.0.0")
    implementation("com.github.jiconfont:jiconfont-google_material_design_icons:2.2.0.2")
    implementation("com.github.openjson:openjson:1.0.13")
    implementation("org.eclipse.imagen:affine:0.9.2")
    implementation("org.eclipse.imagen:bandcombine:0.9.2")
    implementation("org.eclipse.imagen:bandmerge:0.9.2")
    implementation("org.eclipse.imagen:bandselect:0.9.2")
    implementation("org.eclipse.imagen:convolve:0.9.2")
    implementation("org.eclipse.imagen:crop:0.9.2")
    implementation("org.eclipse.imagen:format:0.9.2")
    implementation("org.eclipse.imagen:imagen-core:0.9.2")
    implementation("org.eclipse.imagen:rescale:0.9.2")
    implementation("org.ejml:ejml-simple:0.45.0")
}
application {
    mainClass.set("com.lightcrafts.app.Application")
}
sourceSets {
    main {
        resources {
            srcDir("src/main/locale")
            exclude("**/.git")
        }
    }
}
val os = System.getProperty("os.name").lowercase()
val MAKE = with(os) {
    when {
        startsWith("sun") -> "gmake"
        endsWith("bsd") -> "gmake"
        else -> "make"
    }
}
val nativeLibPath = layout.buildDirectory.dir("resources/main/native").get().asFile.absolutePath
val rustupBinDir = File(System.getProperty("user.home"), ".cargo/bin")
val cargoExecutableName = if (os.startsWith("windows")) "cargo.exe" else "cargo"
val cargoExecutable = providers.environmentVariable("CARGO").orElse(
    providers.provider {
        val pathCargo = System.getenv("PATH")
            .orEmpty()
            .split(File.pathSeparator)
            .asSequence()
            .map { File(it, cargoExecutableName) }
            .firstOrNull { it.isFile && it.canExecute() }
        pathCargo?.absolutePath
            ?: File(rustupBinDir, cargoExecutableName)
                .takeIf { it.isFile && it.canExecute() }
                ?.absolutePath
            ?: cargoExecutableName
    }
)
tasks {
    // Disable run task since this is a library project, not a standalone application
    named("run") {
        enabled = false
    }
    register<Exec> ("coprocesses") {
        commandLine(MAKE, "-C", "coprocesses", "-j", "-s")
        doLast {
            copy {
                from("products/")
                include("dcraw_lz*")
                into(nativeLibPath)
            }
        }
    }
    register<Exec> ("cleanCoprocesses") {
        commandLine(MAKE, "-C", "coprocesses", "-j", "-s", "clean")
        doLast {
            val dcraw = File(nativeLibPath, "dcraw_lz*")
            if (dcraw.exists()) {
                dcraw.delete()
            }
        }
    }
    register<Exec>("buildRawlerNative") {
        workingDir = file("coprocesses/rawler-ffi")
        executable = cargoExecutable.get()
        args("build", "--release")
        if (rustupBinDir.isDirectory) {
            environment(
                "PATH",
                listOf(System.getenv("PATH").orEmpty(), rustupBinDir.absolutePath)
                    .filter(String::isNotEmpty)
                    .joinToString(File.pathSeparator)
            )
        }
    }
    jni {
        dependsOn("buildRawlerNative")
        doLast {
            copy {
                from("products/")
                include("*.dll")
                include("*.dylib")
                include("*.jnilib")
                include("*.so")
                into(nativeLibPath)
            }
            copy {
                from("coprocesses/rawler-ffi/target/release")
                include("lzrawler.dll")
                include("liblzrawler.dylib")
                include("liblzrawler.so")
                into(nativeLibPath)
            }
        }
    }
    cleanJni {
        doLast {
            val nativeFiles = File(nativeLibPath).listFiles { _, name ->
                name.endsWith(".dll") || name.endsWith(".dylib") || name.endsWith(".jnilib") || name.endsWith(".so")
                        || name == "share"
            }
            nativeFiles?.forEach { it.deleteRecursively() }
        }
    }
    build {
        dependsOn("coprocesses", "jni")
    }
    test {
        dependsOn("jni")
        doFirst {
            copy {
                from("../windows/share")
                include("lensfun/**")
                into(layout.buildDirectory.dir("classes/java"))
            }
        }
        jvmArgs("-Djava.library.path=$nativeLibPath")
    }
    clean {
        dependsOn("cleanCoprocesses", "cleanJni")
    }
    flatpakGradleGenerator {
       outputFile = file("../flatpak-sources.json")
       downloadDirectory.set("./offline-repository")
    }
}
