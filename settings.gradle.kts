rootProject.name = "j2735-2024-kt"

// The runtime that the generated code calls, from the asn1kmp-runtime repository.  It is a submodule next to this
// one in j2735-2024-converter.  Set asn1kmpRuntimeDir to build against a copy somewhere else.
includeBuild(providers.gradleProperty("asn1kmpRuntimeDir").getOrElse("../asn1kmp-runtime"))
