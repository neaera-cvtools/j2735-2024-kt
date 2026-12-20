package j2735.r2024

import asn1kmp.runtime.Jer
import asn1kmp.runtime.Uper
import asn1kmp.runtime.Xer
import asn1kmp.runtime.constraints.Asn1Checked
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Tests the generated types and codecs directly, without Bridge.kt, on every message in Vectors.kt.  For each
 * message, checks that its UPER, JER and XER all decode to the same value, that the value encodes back to the
 * same text in all three, and that the constraint check reports the expected violations.
 */
class VectorTest {

    // Decodes the message from UPER and checks it in all three encodings.  Returns a description of the first
    // problem, or null if there is none.
    private fun <T> check(vector: Vector<T>): String? = try {
        val fromUper = Uper.decodeHex(vector.uperType, vector.uper)
        val uper = Uper.encodeHex(vector.uperType, fromUper)
        when {
            uper != vector.uper -> "UPER $uper, not ${vector.uper}"
            Uper.decodeHex(vector.uperType, uper) != fromUper -> "UPER $uper isn't read as $fromUper"
            else -> checkJer(vector, fromUper) ?: checkXer(vector, fromUper)
        }
    } catch (e: Exception) {
        e.toString()
    }

    // Checks that the value decoded from UPER encodes as the expected JER, and that this JER decodes to the
    // same value.  Returns a description of the problem, or null if there is none.
    private fun <T> checkJer(vector: Vector<T>, fromUper: T): String? {
        val jer = Jer.encode(vector.jerType, fromUper)
        if (jer != vector.jer) return "JER $jer, not ${vector.jer}"
        val fromJer = Jer.decode(vector.jerType, vector.jer)
        return when {
            fromUper != fromJer -> "read as $fromUper from UPER and as $fromJer from JER"
            Uper.encodeHex(vector.uperType, fromJer) != vector.uper -> "UPER of the value read from JER"
            else -> null
        }
    }

    // The same as checkJer, for XER
    private fun <T> checkXer(vector: Vector<T>, fromUper: T): String? {
        val xer = Xer.encode(vector.xerType, fromUper)
        if (xer != vector.xer) return "XER $xer, not ${vector.xer}"
        val fromXer = Xer.decode(vector.xerType, vector.xer)
        return when {
            fromUper != fromXer -> "read as $fromUper from UPER and as $fromXer from XER"
            Uper.encodeHex(vector.uperType, fromXer) != vector.uper -> "UPER of the value read from XER"
            else -> null
        }
    }

    @Test
    fun everyMessageRoundTrips() {
        assertTrue(VECTORS.size > 100, "${VECTORS.size} vectors")
        val failures = VECTORS.mapNotNull { vector -> check(vector)?.let { "${vector.type} ${vector.uper}: $it" } }
        assertEquals(emptyList(), failures, "${failures.size} of ${VECTORS.size}\n" + failures.joinToString("\n"))
    }

    @Test
    fun constraintViolationsAreReported() {
        val failures = VECTORS.mapNotNull { vector ->
            val found = violations(vector)
            if (found == vector.violations) null
            else "${vector.type} ${vector.uper}\n  found    $found\n  expected ${vector.violations}"
        }
        assertEquals(emptyList(), failures, "${failures.size} of ${VECTORS.size}\n" + failures.joinToString("\n"))
    }

    // Returns the constraint violations of the decoded message.  Also checks that asn1Valid(), the quick yes or
    // no test that checkConstraints() runs first, agrees with the full check in both lenient and strict mode.
    private fun <T> violations(vector: Vector<T>): List<String> {
        val value = Uper.decodeHex(vector.uperType, vector.uper) as Asn1Checked
        for (strict in listOf(false, true)) {
            val walked = ArrayList<String>().also { value.checkConstraints(value.asn1TypeName, strict, it) }
            assertEquals(walked.isEmpty(), value.asn1Valid(strict), "asn1Valid($strict) of ${vector.type} ${vector.uper}")
        }
        return value.checkConstraints()
    }
}
