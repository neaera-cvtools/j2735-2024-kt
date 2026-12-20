# j2735-2024-kt

The types and codecs of SAE J2735 2024, in Kotlin Multiplatform.  asn1jvm, [Neaera Consulting](https://neaeraconsulting.com)'s
in-house ASN.1 compiler, generated them from the standard's ASN.1.
[`j2735-2024-converter`](https://github.com/neaera-cvtools/j2735-2024-converter) compiles them to JavaScript for its asn1jvm codec.

## What's in it

`src/commonMain/kotlin/j2735/r2024` has a package for each ASN.1 module, including `MessageFrame`, `BasicSafetyMessage`, `MapData`
and `SPAT`.  Each package has a file for each type, and these:

| File | What it is |
|---|---|
| `UperCodec.kt` | UPER, which J2735 uses |
| `JerCodec.kt` | JER, the JSON encoding |
| `XerCodec.kt` | XER, the XML encoding |

Each type checks its own constraints.  `Bridge.kt` reaches any type by name, with values as JER text and hex.
`src/jsMain/kotlin/codec/Main.kt` runs it from the command line.

The codecs need [`asn1kmp-runtime`](https://github.com/neaera-asn1-compiler/asn1kmp-runtime).  Gradle builds it as an included
build from a folder named `asn1kmp-runtime`, next to this one, as in `j2735-2024-converter`.  To use a copy somewhere else, pass
`-Pasn1kmpRuntimeDir=PATH`.

## Build

This needs a JDK 21 or later.  On Windows, use `gradlew.bat`.

```
./gradlew jsNodeTest
./gradlew jsProductionExecutableCompileSync
```

The build has one target: JavaScript, as ES modules with TypeScript declarations, for both browsers and Node.
`jsProductionExecutableCompileSync` puts it in `build/compileSync/js/main/productionExecutable/kotlin`.  The tests use Node, so
run them with `jsNodeTest`: `jsBrowserTest`, and `check`, which runs it, fail.  The JVM target is commented out in
`build.gradle.kts`, so `src/jvmMain` is not built.

## Use

With Node.js 22.3 or later, this reads a made-up Basic Safety Message:

```
$ node build/compileSync/js/main/productionExecutable/kotlin/j2735-2024-kt.mjs decode MessageFrame.MessageFrame uper 00142503c04080c100fa2768fa971cb31b5f8832050a00000032005a7e7d07d07f7fffa32a640fa0
```

`types` lists the type names.  `encode TYPE uper JSON` does the opposite of `decode`.  With `xer` in place of `uper`, the value
is XML text instead of hex.

In Kotlin, the companion object of each type is its codec:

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

From JavaScript, the bridge's functions take and return text:

```js
import { decode } from './j2735-2024-kt.mjs';

const result = JSON.parse(decode('MessageFrame.MessageFrame', 'uper', hex, false));
// {ok: true, value: JER text, violations: [...]}, or {ok: false, error: ...}
```

In a browser, importing the module has no other effect.  Under Node, it also runs the command line, which prints its usage
and sets the exit code to 2 when there are no arguments.

## License

Copyright 2026 Neaera Consulting LLC.  Licensed under the [Apache License 2.0](LICENSE).  The runtime, `asn1kmp-runtime`, has its
own license, the Apache License 2.0 with the LLVM Exceptions.
