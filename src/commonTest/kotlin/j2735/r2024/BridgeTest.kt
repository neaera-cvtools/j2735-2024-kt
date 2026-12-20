package j2735.r2024

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Tests the text interface in Bridge.kt on every message in Vectors.kt.  Its functions (decode, encode, locate
 * and types) take a type name and encoded text, and return a JSON object: {"ok":true,"value":...} or
 * {"ok":false,"error":...}.
 */
class BridgeTest {

    // Parses a result of Bridge.kt into a JSON object
    private fun result(text: String): JsonObject = Json.parseToJsonElement(text).jsonObject

    // Parses a result of Bridge.kt, and fails the test unless it has "ok": true
    private fun ok(text: String): JsonObject =
        result(text).also { assertTrue(it.getValue("ok").jsonPrimitive.boolean, text) }

    private fun JsonObject.value(): String = getValue("value").jsonPrimitive.content

    @Test
    fun decodesEveryMessage() {
        for (vector in VECTORS) {
            val jer = Json.parseToJsonElement(vector.jer)
            for ((encoding, text) in listOf("uper" to vector.uper, "xer" to vector.xer)) {
                val decoded = ok(decode(vector.type, encoding, text, false))
                assertEquals(jer, Json.parseToJsonElement(decoded.value()), "${vector.type} $encoding")
                val violations = decoded["violations"]?.jsonArray.orEmpty().map { it.jsonPrimitive.content }
                assertEquals(vector.violations, violations, "${vector.type} $encoding")
            }
        }
    }

    @Test
    fun encodesEveryMessage() {
        for (vector in VECTORS) {
            assertEquals(vector.uper, ok(encode(vector.type, "uper", vector.jer, false)).value(), vector.type)
            assertEquals(vector.xer, ok(encode(vector.type, "xer", vector.jer, false)).value(), vector.type)
        }
    }

    // locate() returns a span [path, first bit, bit after the last] for each part of a message.  The whole
    // message has the empty path "" and starts at bit 0, and every other span must lie inside it.
    @Test
    fun locatesThePartsOfEveryMessage() {
        var parts = 0
        for (vector in VECTORS) {
            val located = ok(locate(vector.type, "uper", vector.uper))
            assertEquals(Json.parseToJsonElement(vector.jer), Json.parseToJsonElement(located.value()), vector.type)
            val spans = located.getValue("spans").jsonArray.map { it.jsonArray }
            val whole = spans.single { it[0].jsonPrimitive.content == "" }
            assertEquals(0, whole[1].jsonPrimitive.int, vector.type)
            val bits = whole[2].jsonPrimitive.int
            assertTrue(bits > 0 && bits <= vector.uper.length * 4, "${vector.type} $bits bits")
            parts += spans.size - 1
            for (span in spans) {
                assertTrue(
                    span[1].jsonPrimitive.int <= span[2].jsonPrimitive.int && span[2].jsonPrimitive.int <= bits,
                    "${vector.type} $span"
                )
            }
        }
        assertTrue(parts > VECTORS.size * 10, "$parts parts")
    }

    @Test
    fun listsTheTypes() {
        val types = Json.parseToJsonElement(types()).jsonArray.map { it.jsonPrimitive.content }.toSet()
        assertTrue("MessageFrame.MessageFrame" in types)
        assertEquals(emptySet(), VECTORS.map { it.type }.toSet() - types)
    }

    @Test
    fun reportsWhatItCannotRead() {
        for (failed in listOf(
            decode("Nope.Nope", "uper", "00", false),
            decode("MessageFrame.MessageFrame", "uper", "00", false),
            decode("MessageFrame.MessageFrame", "xer", "<MessageFrame>", false),
            encode("MessageFrame.MessageFrame", "uper", "{", false),
            locate("MessageFrame.MessageFrame", "uper", "00"),
        )) {
            val found = result(failed)
            assertFalse(found.getValue("ok").jsonPrimitive.boolean, failed)
            assertTrue(found.getValue("error").jsonPrimitive.content.isNotEmpty(), failed)
        }
    }
}
