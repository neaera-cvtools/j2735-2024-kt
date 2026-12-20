import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    kotlin("multiplatform") version "2.3.21"
}

group = "asn1kmp"
version = "1.0"

repositories {
    mavenCentral()
}

kotlin {
    // Compiles for JVM 21.  Any installed JDK 21 or later builds the project, so Gradle doesn't download a toolchain.
    jvm {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_21)
        }
    }
    // JavaScript: one ES module for both browsers and Node.  The command line main() in src/jsMain runs when the
    // module is loaded, and does nothing outside Node.
    js {
        browser {
            // Off, since browser tests need Chrome.  The same tests run under Node.
            testTask { enabled = false }
        }
        nodejs {
            testTask {
                useMocha {
                    // Up from Mocha's default of two seconds per test, since the tests check thousands of values
                    timeout = "120s"
                }
            }
        }
        binaries.executable()
        generateTypeScriptDefinitions()
        useEsModules()
    }
    @OptIn(org.jetbrains.kotlin.gradle.ExperimentalWasmDsl::class)
    wasmJs {
        browser {
            testTask { enabled = false }
        }
        nodejs()
        binaries.executable()
        generateTypeScriptDefinitions()
    }

    sourceSets {
        commonMain.dependencies {
            api("asn1kmp:asn1kmp-runtime")
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}

// Runs the command line tool on the JVM, for example: ./gradlew run --args="types"
tasks.register<JavaExec>("run") {
    group = "application"
    val main = kotlin.jvm().compilations.getByName("main")
    classpath(main.output.allOutputs, main.runtimeDependencyFiles)
    mainClass.set("codec.MainKt")
}
