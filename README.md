# The Kotlin codec of an ASN.1 specification

The types and codecs that asn-gym wrote for the specification, as a Gradle project of its own: Kotlin
Multiplatform, for the JVM.  The code is common code, and `build.gradle.kts` has the JavaScript and wasm
targets commented out.  It needs a JDK from 21 and the network for the dependencies:
`kotlinx-serialization-json`, which the runtime reads and writes JSON with.

The runtime that the generated code calls is not in this project.  It comes from the public
[asn1kmp-runtime](https://github.com/neaera-asn1-compiler/asn1kmp-runtime) repository, as a Gradle included
build.  `settings.gradle.kts` looks for it in `../asn1kmp-runtime`, the submodule next to this one in
j2735-2024-converter.  To build against a copy somewhere else, pass `-Pasn1kmpRuntimeDir=<path>`, or set
`asn1kmpRuntimeDir` in `gradle.properties`.

```sh
./gradlew jvmJar                    # the library: build/libs/asn1-codec-jvm-1.0.jar
./gradlew jvmTest                   # converts the value of src/jvmTest/resources/example.json
./gradlew run --args="types"
./gradlew run --args="decode Module.Type uper 0A1B"
./gradlew run --args="encode Module.Type uper @value.json"
```

On Windows it is `gradlew.bat`, and on Linux and macOS `sh gradlew` if the zip lost the mode of `gradlew`.

- `src/commonMain/kotlin/j2735/r2024`: the generated types, a package for each module, with an object for the
  codec of each encoding that was selected, and `Bridge.kt`, the functions that take the name of a type as
  text.
- `src/jvmMain/kotlin/codec/Main.kt`: the command line tool, over the bridge.
- `reports`: the types that weren't written, with the reason, if there are any.

In code, a value is read and written with the companion of its type, eg `Uper.decode(Type, bytes)` and
`Uper.encode(Type, value)`, and `value.checkConstraints()` lists what in it breaks its constraints.

## Licences

The runtime, in the asn1kmp-runtime repository, is Copyright Neaera Consulting LLC, under the Apache
License 2.0 with the LLVM Exceptions, in the `LICENSE` of that repository, as the header of each of its
files says.  The first of the exceptions lets you distribute the parts of the runtime that are compiled
into your program without the copy of the License and the notices that the License asks for otherwise.

What the tool wrote from your specification, in `generated/` and the generated sources of this project,
is yours, subject to the rights of whoever owns the specification.  It carries no licence and needs no
notice: Neaera Consulting LLC claims no copyright in it.

So that nothing stands in your way, to the extent that it, or the other files of this project (its build
files and the code around the codec), contains material in which Neaera Consulting LLC holds any right:
- Neaera Consulting LLC licenses that material to you under the MIT No Attribution License (SPDX
  `MIT-0`), below, which asks nothing of you: you need not keep it, or any notice, with what you make or
  distribute.
- Neaera Consulting LLC grants you a perpetual, worldwide, royalty-free, irrevocable licence, with no
  conditions, under any patent claim that it can license and that the material practises, to make, have
  made, use, sell, offer to sell, import and otherwise transfer it.

> Permission is hereby granted, free of charge, to any person obtaining a copy of this software and
> associated documentation files (the "Software"), to deal in the Software without restriction, including
> without limitation the rights to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
> copies of the Software, and to permit persons to whom the Software is furnished to do so.
>
> THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR IMPLIED, INCLUDING BUT NOT
> LIMITED TO THE WARRANTIES OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN
> NO EVENT SHALL THE AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
> WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR IN CONNECTION WITH THE
> SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.

You alone decide whether what the tool wrote is fit for your use, and test it for that, in particular in
any system whose safety depends on it.  The specification you generated from may have terms of its own,
which nothing here changes.
