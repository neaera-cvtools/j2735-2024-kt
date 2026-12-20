rootProject.name = "j2735-2024-kt"

// Builds the codec with the runtime library that its code calls, asn1kmp-runtime.  The runtime is the folder
// given by the Gradle property asn1kmpRuntimeDir, or else the first folder named asn1kmp-runtime found beside
// this project or beside one of the folders above it.
includeBuild(
    providers.gradleProperty("asn1kmpRuntimeDir").orNull
        ?: generateSequence(settingsDir.parentFile) { it.parentFile }
            .map { it.resolve("asn1kmp-runtime") }
            .firstOrNull { it.isDirectory }
        ?: throw GradleException("No asn1kmp-runtime beside $settingsDir: clone it there, or set asn1kmpRuntimeDir")
)
