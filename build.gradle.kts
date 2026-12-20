import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    kotlin("multiplatform") version "2.3.21"
}

group = "codec"
version = "1.0"

repositories {
    mavenCentral()
}

kotlin {
//    // Any JDK from 21 compiles it, with no toolchain to download
//    jvm {
//        compilerOptions {
//            jvmTarget.set(JvmTarget.JVM_21)
//        }
//    }
//    // The code is common code, so it compiles for JavaScript and wasm too
//    js {
//        nodejs()
//    }
    // One JS target for both environments: the browser bundle and the Node command line tool.
    // main() runs on load in both, so it does nothing outside Node (see jsMain/codec/Main.kt).
    js {
        browser()
        nodejs()
        binaries.executable()
        generateTypeScriptDefinitions()
        useEsModules()
    }
//    @OptIn(org.jetbrains.kotlin.gradle.ExperimentalWasmDsl::class)
//    wasmJs {
//        binaries.executable()
//        browser {
//            generateTypeScriptDefinitions()
//        }
//    }

    sourceSets {
        commonMain.dependencies {
            api("asn1kmp:asn1kmp-runtime")
            api("org.jetbrains.kotlinx:kotlinx-serialization-json:1.9.0")
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}

// The Node tests read the JVM test's example
tasks.named<org.jetbrains.kotlin.gradle.targets.js.testing.KotlinJsTest>("jsNodeTest") {
    environment("EXAMPLE_JSON", file("src/jvmTest/resources/example.json").absolutePath)
}

//tasks.withType<JavaCompile>().configureEach {
//    options.release.set(21)
//}
//
//// The command line tool: ./gradlew run --args="types"
//tasks.register<JavaExec>("run") {
//    group = "application"
//    val main = kotlin.jvm().compilations.getByName("main")
//    classpath(main.output.allOutputs, main.runtimeDependencyFiles)
//    mainClass.set("codec.MainKt")
//}
