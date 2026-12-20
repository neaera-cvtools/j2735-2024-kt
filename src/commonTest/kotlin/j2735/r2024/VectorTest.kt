package j2735.r2024

import asn1kmp.runtime.Jer
import asn1kmp.runtime.Uper
import asn1kmp.runtime.Xer
import asn1kmp.runtime.constraints.Asn1Checked
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The types and codecs on the messages of Vectors.kt.  Each is read from its UPER, its JER and its XER, which
 * have to give the same value, and that value is written as the same UPER, JER and XER.
 */
class VectorTest {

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

    // asn1Valid, which checkConstraints() asks first, has to agree with the messages
    private fun <T> violations(vector: Vector<T>): List<String> {
        val value = Uper.decodeHex(vector.uperType, vector.uper) as Asn1Checked
        for (strict in listOf(false, true)) {
            val walked = ArrayList<String>().also { value.checkConstraints(value.asn1TypeName, strict, it) }
            assertEquals(walked.isEmpty(), value.asn1Valid(strict), "asn1Valid($strict) of ${vector.type} ${vector.uper}")
        }
        return value.checkConstraints()
    }
}
