rootProject.name = "j2735-2024-kt"

// The runtime that the generated code calls: asn1kmpRuntimeDir if it is set, or else the nearest folder named
// asn1kmp-runtime beside this one or beside a folder above it
includeBuild(
    providers.gradleProperty("asn1kmpRuntimeDir").orNull
        ?: generateSequence(settingsDir.parentFile) { it.parentFile }
            .map { it.resolve("asn1kmp-runtime") }
            .firstOrNull { it.isDirectory }
        ?: throw GradleException("No asn1kmp-runtime beside $settingsDir: clone it there, or set asn1kmpRuntimeDir")
)
