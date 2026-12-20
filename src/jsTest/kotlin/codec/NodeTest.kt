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

/** Tests the command line tool of src/jsMain under Node, by calling its main() and capturing what it prints. */
class NodeTest {

    // Parses what the tool printed, and fails the test unless it has "ok": true
    private fun ok(result: String): JsonObject {
        val node = Json.parseToJsonElement(result).jsonObject
        assertTrue(node.getValue("ok").jsonPrimitive.boolean, result)
        return node
    }

    // Calls main() with these arguments, and returns what it printed and the exit code it set.  To capture the
    // output, it replaces process.stdout.write (which Kotlin's println uses) and console.error (where the usage
    // goes) during the call.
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

        val (xer, written) = cli("encode", "EfcDataDictionary.Int1Unsigned", "xer", "255")
        assertEquals(0, written, xer)
        assertEquals("<Int1Unsigned>255</Int1Unsigned>", ok(xer).getValue("value").jsonPrimitive.content)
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
