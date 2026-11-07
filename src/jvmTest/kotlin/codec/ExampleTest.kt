package codec

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Converts the value of example.json: {"type": "Module.Type", "encoding": "uper", "value": its JER, "hex": what
 * asn-gym encoded it as}.
 */
class ExampleTest {

    private fun ok(result: String): JsonObject {
        val node = Json.parseToJsonElement(result).jsonObject
        assertTrue(node.getValue("ok").jsonPrimitive.boolean, result)
        return node
    }

    @Test
    fun theExampleRoundTrips() {
        val text = ExampleTest::class.java.getResource("/example.json")?.readText()
        if (text == null) {
            println("No example.json: the build had no value of a type with JER")
            return
        }
        val example = Json.parseToJsonElement(text).jsonObject
        val type = example.getValue("type").jsonPrimitive.content
        val encoding = example.getValue("encoding").jsonPrimitive.content

        val hex = ok(j2735.r2024.encode(type, encoding, example.getValue("value").toString(), false))
            .getValue("value").jsonPrimitive.content
        example["hex"]?.let { assertEquals(it.jsonPrimitive.content.uppercase(), hex, "The hex of asn-gym") }
        val decoded = ok(j2735.r2024.decode(type, encoding, hex, false)).getValue("value").jsonPrimitive.content
        val again = ok(j2735.r2024.encode(type, encoding, decoded, false)).getValue("value").jsonPrimitive.content
        assertEquals(hex, again, "The hex of the value read back")
    }
}
