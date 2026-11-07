package codec

import java.io.File
import kotlin.system.exitProcess

private val USAGE = """
    |Usage:
    |  types                             the names of the types, Module.Type
    |  decode TYPE ENCODING HEX          hex to JER; ENCODING is uper, oer, ber, der or aper
    |  encode TYPE ENCODING JSON|@FILE   JER to hex
    """.trimMargin()

// An argument, or the text of the file it names after an @
private fun text(argument: String): String =
    if (argument.startsWith("@")) File(argument.substring(1)).readText() else argument

/**
 * The codec from the command line, with the functions of the bridge: values are JER text and hex, and each
 * command prints a JSON object, {"ok":true,"value":...} or {"ok":false,"error":...}.
 */
fun main(args: Array<String>) {
    val result = when {
        args.size == 1 && args[0] == "types" -> j2735.r2024.types()
        args.size == 4 && args[0] == "decode" -> j2735.r2024.decode(args[1], args[2], text(args[3]), false)
        args.size == 4 && args[0] == "encode" -> j2735.r2024.encode(args[1], args[2], text(args[3]), false)
        else -> {
            System.err.println(USAGE)
            exitProcess(2)
        }
    }
    println(result)
    if (result.startsWith("{\"ok\":false")) exitProcess(1)
}
