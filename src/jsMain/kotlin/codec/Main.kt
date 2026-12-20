package codec

private val USAGE = """
    |Usage:
    |  types                                 the names of the types, Module.Type
    |  decode TYPE uper|xer HEX|XML|@FILE    UPER in hex, or XER, to JER
    |  encode TYPE uper|xer JSON|@FILE       JER to UPER in hex, or to XER
    """.trimMargin()

// Node's global process object, or undefined in a browser
private val process: dynamic = js("typeof process !== 'undefined' && process.versions && process.versions.node ? process : undefined")

// Returns the argument itself, or, if it starts with @, the contents of the file it names (@message.xml).
// This is an ES module, where require() isn't available, so the fs module comes from
// process.getBuiltinModule (Node 20.16+ or 22.3+).
private fun text(argument: String): String =
    if (argument.startsWith("@")) {
        process.getBuiltinModule("fs").readFileSync(argument.substring(1), "utf8") as String
    } else argument

/**
 * Command line tool for Node, the same as the one for the JVM: lists the type names, or converts one value
 * between JER and either UPER (in hex) or XER.  Run it with no arguments to see the usage.  It prints one JSON
 * object, {"ok":true,"value":...} or {"ok":false,"error":...}, and sets the exit code to 1 on an error or 2 on
 * bad arguments.  main() runs whenever the module is loaded, so in a browser it returns without doing anything.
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
