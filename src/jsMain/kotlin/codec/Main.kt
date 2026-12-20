package codec

private val USAGE = """
    |Usage:
    |  types                                 the names of the types, Module.Type
    |  decode TYPE uper|xer HEX|XML|@FILE    UPER in hex, or XER, to JER
    |  encode TYPE uper|xer JSON|@FILE       JER to UPER in hex, or to XER
    """.trimMargin()

// Node's process object, or undefined in a browser
private val process: dynamic = js("typeof process !== 'undefined' && process.versions && process.versions.node ? process : undefined")

// An argument, or the text of the file it names after an @. The module is ESM, so fs comes from
// process.getBuiltinModule (Node 20.16+/22.3+) rather than require.
private fun text(argument: String): String =
    if (argument.startsWith("@")) {
        process.getBuiltinModule("fs").readFileSync(argument.substring(1), "utf8") as String
    } else argument

/**
 * The codec from the Node command line, the same as the JVM one: each command prints a JSON object,
 * {"ok":true,"value":...} or {"ok":false,"error":...}. In a browser it does nothing.
 */
fun main() {
    if (process == undefined) return
    val args = (process.argv as Array<String>).drop(2)
    val result = when {
        args.size == 1 && args[0] == "types" -> j2735.r2024.types()
        args.size == 4 && args[0] == "decode" -> j2735.r2024.decode(args[1], args[2], text(args[3]), false)
        args.size == 4 && args[0] == "encode" -> j2735.r2024.encode(args[1], args[2], text(args[3]), false)
        else -> {
            console.error(USAGE)
            process.exitCode = 2
            return
        }
    }
    println(result)
    if (result.startsWith("{\"ok\":false")) process.exitCode = 1
}
