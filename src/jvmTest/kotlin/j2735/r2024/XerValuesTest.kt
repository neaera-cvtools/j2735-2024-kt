package j2735.r2024

import asn1kmp.runtime.Xer
import asn1kmp.runtime.XerType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Tests XER on made-up values of every type, from xer-values.tsv.  Each line of that file is a type name
 * (Module.Type), a tab and the XER of one value.  The test decodes each value and encodes it again, and the
 * result must be the same XER text.
 */
class XerValuesTest {

    // Finds the XER codec of a type from its name.  The codec is the type's companion object, or the type itself
    // when the type is a Kotlin object (a type with no components is one).
    @Suppress("UNCHECKED_CAST")
    private fun xerType(type: String): XerType<Any> = Class.forName("j2735.r2024.$type").declaredFields
        .single { it.name == "Companion" || it.name == "INSTANCE" }.get(null) as XerType<Any>

    // Decodes and encodes one XER value.  Returns a description of the difference or error, or null if the
    // XER comes back unchanged.
    private fun check(type: XerType<Any>, xer: String): String? = try {
        val value = Xer.decode(type, xer)
        val written = Xer.encode(type, value)
        if (written == xer) null else "written as\n  $written, not\n  $xer"
    } catch (e: Exception) {
        "$e\n  $xer"
    }

    @Test
    fun everyValueRoundTrips() {
        val lines = assertNotNull(javaClass.getResource("/xer-values.tsv")).readText().split('\n').filter { it.isNotEmpty() }
        val types = lines.map { it.substringBefore('\t') }.distinct().associateWith { xerType(it) }
        assertTrue(types.size > 850, "${types.size} types")
        assertTrue(lines.size > 4000, "${lines.size} values")

        val failures = lines.mapNotNull { line ->
            val type = line.substringBefore('\t')
            check(types.getValue(type), line.substringAfter('\t'))?.let { "$type: $it" }
        }
        assertEquals(emptyList(), failures.take(40), "${failures.size} of ${lines.size}\n" + failures.take(40).joinToString("\n"))
    }
}
