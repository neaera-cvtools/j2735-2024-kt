# j2735-2024-kt

The types and codecs of SAE J2735 2024, in Kotlin Multiplatform, for the JVM, JavaScript and WebAssembly.  asn1jvm,
[Neaera Consulting](https://neaeraconsulting.com)'s in-house ASN.1 compiler, generated them from the standard's ASN.1.
[`j2735-2024-converter`](https://github.com/neaera-cvtools/j2735-2024-converter) uses the JavaScript build in a web app.

## What's in it

`src/commonMain/kotlin/j2735/r2024` has a package for each ASN.1 module, including `MessageFrame`, `BasicSafetyMessage`, `MapData`
and `SPAT`.  Each package has a file for each type, and these:

| File | What it is |
|---|---|
| `UperCodec.kt` | UPER, which J2735 uses |
| `JerCodec.kt` | JER, the JSON encoding |
| `XerCodec.kt` | XER, the XML encoding |

Each type checks its own constraints.  `Bridge.kt` reaches any type by name, with values as text: JER, XER, and UPER in hex.
`src/jvmMain` and `src/jsMain` have a command line tool that calls it.

The codecs need [`asn1kmp-runtime`](https://github.com/neaera-asn1-compiler/asn1kmp-runtime).  Gradle builds it as an included
build, from the nearest folder named `asn1kmp-runtime` beside this one or beside a folder above it:

```
git clone https://github.com/neaera-asn1-compiler/asn1kmp-runtime
git clone https://github.com/neaera-cvtools/j2735-2024-kt
```

To use a copy somewhere else, pass `-Pasn1kmpRuntimeDir=PATH`.

## Build and test

This needs a JDK 21 or later.  On Windows, use `gradlew.bat`.

| Command | What it does |
|---|---|
| `./gradlew check` | Runs the tests on the JVM, and as JavaScript and WebAssembly under Node, which Gradle downloads |
| `./gradlew jvmTest`, `jsNodeTest`, `wasmJsNodeTest` | Runs the tests of one target |
| `./gradlew jvmJar` | The JVM library, in `build/libs` |
| `./gradlew jsProductionExecutableCompileSync` | ES modules with TypeScript declarations, for browsers and Node, in `build/compileSync/js/main/productionExecutable/kotlin` |
| `./gradlew wasmJsProductionExecutableCompileSync` | The same as WebAssembly, in `build/compileSync/wasmJs/main/productionExecutable/kotlin` |

The tests need nothing from outside the project but the runtime:

- `VectorTest` reads and writes 125 messages in UPER, JER and XER, and checks their constraints.
- `BridgeTest` converts the same messages with the functions of `Bridge.kt`.
- `XerValuesTest`, on the JVM, reads and writes the XER of 4,261 values of 889 types.
- `NodeTest` runs the command line tool under Node.

The messages and values are made up, and most of what is in them is random.

## Use

### Kotlin

In a Gradle project, include this build in `settings.gradle.kts`, with `includeBuild("../j2735-2024-kt")`, and depend on it with
`implementation("asn1kmp:j2735-2024-kt")`.  The companion object of each type is its codec:

```kotlin
import asn1kmp.runtime.Jer
import asn1kmp.runtime.Uper
import asn1kmp.runtime.Xer
import j2735.r2024.MessageFrame.MessageFrame

val frame = Uper.decodeHex(MessageFrame, "00142503c04080c100fa2768fa971cb31b5f8832050a00000032005a7e7d07d07f7fffa32a640fa0")
val bsm = (frame.value as MessageFrame.Value.BasicSafetyMessage).value
println(bsm.coreData.lat.value)            // 422382638
println(Jer.encode(MessageFrame, frame))   // {"messageId":20,"value":{"BasicSafetyMessage":{"coreData":...
println(Xer.encode(MessageFrame, frame))   // <MessageFrame><messageId>20</messageId>...
println(Uper.encodeHex(MessageFrame, frame))
println(frame.checkConstraints())          // [], or a description of each violation
```

### JavaScript and WebAssembly

The functions of `Bridge.kt` take and return text:

```js
import { decode } from './j2735-2024-kt.mjs';

const result = JSON.parse(decode('MessageFrame.MessageFrame', 'uper', hex, false));
// {ok: true, value: JER text, violations: [...]}, or {ok: false, error: ...}
```

`types` lists the names of the types, `encode` does the opposite of `decode`, and `locate` also gives the bits of each part of a
message.  The two builds have the same functions.

In a browser, importing the JavaScript module has no other effect.  Under Node, it also runs the command line, which prints its
usage and sets the exit code to 2 when there are no arguments.

### The command line

This reads a made-up Basic Safety Message, with Node.js 22.3 or later:

```
$ node build/compileSync/js/main/productionExecutable/kotlin/j2735-2024-kt.mjs decode MessageFrame.MessageFrame uper 00142503c04080c100fa2768fa971cb31b5f8832050a00000032005a7e7d07d07f7fffa32a640fa0
```

`types` lists the type names.  `encode TYPE uper JSON` does the opposite of `decode`.  With `xer` in place of `uper`, the value
is XML text instead of hex.  The same tool on the JVM is `./gradlew run --args="types"`.

## License

Copyright 2026 Neaera Consulting LLC.  Licensed under the [Apache License 2.0](LICENSE).  The runtime, `asn1kmp-runtime`, has its
own license, the Apache License 2.0 with the LLVM Exceptions.
