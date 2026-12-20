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
    // Any JDK from 21 compiles it, with no toolchain to download
    jvm {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_21)
        }
    }
    // An ES module for both the browser and Node.  main() runs on load in both, so it does nothing outside Node
    // (see src/jsMain).
    js {
        browser {
            // Needs Chrome: the tests run under Node
            testTask { enabled = false }
        }
        nodejs {
            testTask {
                useMocha {
                    // Mocha allows two seconds for a test by default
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

// The command line tool: ./gradlew run --args="types"
tasks.register<JavaExec>("run") {
    group = "application"
    val main = kotlin.jvm().compilations.getByName("main")
    classpath(main.output.allOutputs, main.runtimeDependencyFiles)
    mainClass.set("codec.MainKt")
}
