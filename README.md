# j2735-2024-kt

A Kotlin Multiplatform library that encodes and decodes SAE J2735 2024 messages and checks their constraints.  It handles every
message type that a J2735 MessageFrame can carry, not only common ones such as Basic Safety Messages and MapData.  It runs on the
JVM, and in browsers and Node as JavaScript or WebAssembly.  The code was generated from the ASN.1 of the standard by asn1jvm,
[Neaera Consulting's in-house ASN.1 Compiler](https://github.com/neaera-asn1-compiler).  The web tool
[J2735 Converter](https://cvtools.neaeraconsulting.com/j2735-codec) uses the JavaScript build.

It handles three encodings:

- **UPER** (Unaligned Packed Encoding Rules), the compact binary encoding that J2735 messages are sent in.
- **JER** (JSON Encoding Rules)
- **XER** (XML Encoding Rules)

## What's in it

`src/commonMain/kotlin/j2735/r2024` has one package for each ASN.1 module of the standard.  Every module is there, including
`MessageFrame`, `BasicSafetyMessage`, `MapData` and `SPAT`.  A package has one Kotlin file for each type in that module, and three
files that hold the codecs of all its types:

| File | Encodes and decodes |
|---|---|
| `UperCodec.kt` | UPER |
| `JerCodec.kt` | JER |
| `XerCodec.kt` | XER |

Every type can check its own constraints, such as the range of a number or the size of a list.

An ENUMERATED type with an extension marker has one more constant, `_UNKNOWN`.  An item that a later version of the standard
added is read as this constant, so the rest of the message can still be read.  It can't be encoded.  A `when` that lists every item
of such a type needs a branch for it.

`Bridge.kt` is a text interface for code that doesn't know the types in advance.  Its functions take the name of a type
(`Module.Type`, for example `MessageFrame.MessageFrame`) and a value as text: JER, XER, or UPER in hex.  They return a JSON
object.  The command line tool in `src/jvmMain` and `src/jsMain` calls these functions.

The library needs the runtime [`asn1kmp-runtime`](https://github.com/neaera-asn1-compiler/asn1kmp-runtime).  Gradle builds the
runtime along with this project.  It looks for a folder named `asn1kmp-runtime` beside this project, or beside one of the folders
above it, so clone the two side by side:

```
git clone https://github.com/neaera-asn1-compiler/asn1kmp-runtime
git clone https://github.com/neaera-cvtools/j2735-2024-kt
```

To use a copy of the runtime somewhere else, pass `-Pasn1kmpRuntimeDir=PATH` to Gradle.

## Build and test

You need JDK 21 or later.  On Windows, use `gradlew.bat` in place of `./gradlew`.

| Command | What it does |
|---|---|
| `./gradlew check` | Runs all the tests: on the JVM, and as JavaScript and WebAssembly under Node, which Gradle downloads |
| `./gradlew jvmTest`, `jsNodeTest`, `wasmJsNodeTest` | Runs the tests on one platform |
| `./gradlew jvmJar` | Builds the JVM library into `build/libs` |
| `./gradlew jsProductionExecutableCompileSync` | Builds ES modules with TypeScript declarations, for browsers and Node, into `build/compileSync/js/main/productionExecutable/kotlin` |
| `./gradlew wasmJsProductionExecutableCompileSync` | Builds the same as WebAssembly, into `build/compileSync/wasmJs/main/productionExecutable/kotlin` |

The tests need nothing outside this project except the runtime:

- `VectorTest` decodes and encodes 125 messages in UPER, JER and XER, and checks their constraints.
- `BridgeTest` converts the same messages through the functions of `Bridge.kt`.
- `XerValuesTest`, on the JVM only, decodes and encodes the XER of 4,746 values of 893 types.
- `NodeTest` runs the command line tool under Node.

The messages and values in the tests are made up, and most of their content is random.

## Use

### Kotlin

In a Gradle project, include this build in `settings.gradle.kts` with `includeBuild("../j2735-2024-kt")`, and add the
dependency `implementation("asn1kmp:j2735-2024-kt")`.  To encode or decode a type, pass its companion object, such as
`MessageFrame`, which is the codec of that type:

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

The JavaScript and WebAssembly builds export the same functions, the ones in `Bridge.kt`.  They take and return text:

```js
import { decode } from './j2735-2024-kt.mjs';

const result = JSON.parse(decode('MessageFrame.MessageFrame', 'uper', hex, false));
// {ok: true, value: JER text, violations: [...]}, or {ok: false, error: ...}
```

- `decode(type, encoding, text, strict)` decodes UPER in hex, or XER, and returns the value as JER.
- `encode(type, encoding, json, strict)` does the opposite: it encodes JER as UPER in hex, or as XER.
- `locate(type, encoding, hex)` decodes like `decode`, and also returns where each part of the message is, in bits.
- `types()` returns the names of all the types, as a JSON array.

When `strict` is true, a value outside the root of an extensible constraint counts as a violation.

Importing the JavaScript module also starts the command line tool.  In a browser, the tool does nothing.  Under Node, it reads
the arguments of the process, so a program started without arguments prints the usage of the tool and gets the exit code 2.

### The command line

This command decodes a made-up Basic Safety Message, with Node.js 22.3 or later:

```
$ node build/compileSync/js/main/productionExecutable/kotlin/j2735-2024-kt.mjs decode MessageFrame.MessageFrame uper 00142503c04080c100fa2768fa971cb31b5f8832050a00000032005a7e7d07d07f7fffa32a640fa0
```

It prints one JSON object, `{"ok":true,"value":...}` with the message in JER, or `{"ok":false,"error":...}`.  The other commands:

- `types` lists the type names.
- `encode TYPE uper JSON` encodes a JER value as UPER in hex.
- With `xer` in place of `uper`, `decode` reads XML text in place of hex, and `encode` writes it.
- An argument that starts with `@`, such as `@message.json`, is read from that file.

The same tool runs on the JVM with `./gradlew run --args="types"`.

## License

Copyright 2026 Neaera Consulting LLC.  Licensed under the [Apache License 2.0](LICENSE).  The runtime, `asn1kmp-runtime`, has its
own license, the Apache License 2.0 with the LLVM Exceptions.
