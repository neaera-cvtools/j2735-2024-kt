package codec

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private val process: dynamic = js("process")

/**
 * The codec and the command line tool under Node. The example is the JVM test's example.json, whose path the
 * build passes in EXAMPLE_JSON.
 */
class NodeTest {

    private fun ok(result: String): JsonObject {
        val node = Json.parseToJsonElement(result).jsonObject
        assertTrue(node.getValue("ok").jsonPrimitive.boolean, result)
        return node
    }

    // Runs main() with these arguments: what it printed, and the exit code it set. Kotlin's println writes to
    // process.stdout, the usage goes to console.error.
    private fun cli(vararg args: String): Pair<String, Int> {
        val console: dynamic = js("console")
        val argv = process.argv
        val write = process.stdout.write
        val error = console.error
        val printed = StringBuilder()
        process.argv = arrayOf("node", "cli", *args)
        process.stdout.write = { chunk: dynamic -> printed.append(chunk.toString()); true }
        console.error = { message: dynamic -> printed.append(message.toString()).append('\n') }
        process.exitCode = 0
        try {
            main()
            return printed.toString().trim() to (process.exitCode as Int)
        } finally {
            process.argv = argv
            process.stdout.write = write
            console.error = error
            process.exitCode = 0
        }
    }

    @Test
    fun theExampleRoundTrips() {
        val path = process.env.EXAMPLE_JSON as String?
        if (path == null) {
            println("No EXAMPLE_JSON: the test was run outside the build")
            return
        }
        val fs = process.getBuiltinModule("fs")
        if (!(fs.existsSync(path) as Boolean)) {
            println("No example.json: the build had no value of a type with JER")
            return
        }
        val example = Json.parseToJsonElement(fs.readFileSync(path, "utf8") as String).jsonObject
        val type = example.getValue("type").jsonPrimitive.content
        val encoding = example.getValue("encoding").jsonPrimitive.content

        val hex = ok(j2735.r2024.encode(type, encoding, example.getValue("value").toString(), false))
            .getValue("value").jsonPrimitive.content
        example["hex"]?.let { assertEquals(it.jsonPrimitive.content.uppercase(), hex, "The hex of asn-gym") }
        val decoded = ok(j2735.r2024.decode(type, encoding, hex, false)).getValue("value").jsonPrimitive.content
        val again = ok(j2735.r2024.encode(type, encoding, decoded, false)).getValue("value").jsonPrimitive.content
        assertEquals(hex, again, "The hex of the value read back")
    }

    @Test
    fun theCliListsTheTypes() {
        val (printed, code) = cli("types")
        assertEquals(0, code, printed)
        assertTrue(Json.parseToJsonElement(printed).jsonArray.isNotEmpty(), printed)
    }

    @Test
    fun theCliEncodesAndDecodes() {
        val (hex, encoded) = cli("encode", "EfcDataDictionary.Int1Unsigned", "uper", "255")
        assertEquals(0, encoded, hex)
        assertEquals("FF", ok(hex).getValue("value").jsonPrimitive.content)

        val (value, decoded) = cli("decode", "EfcDataDictionary.Int1Unsigned", "uper", "FF")
        assertEquals(0, decoded, value)
        assertEquals("255", ok(value).getValue("value").jsonPrimitive.content)
    }

    @Test
    fun theCliFailsOnAnUnknownType() {
        val (printed, code) = cli("decode", "Nope.Nope", "uper", "00")
        assertEquals(1, code, printed)
        assertTrue(printed.startsWith("{\"ok\":false"), printed)
    }

    @Test
    fun theCliPrintsTheUsage() {
        val (printed, code) = cli()
        assertEquals(2, code)
        assertTrue(printed.startsWith("Usage:"), printed)
    }
}
