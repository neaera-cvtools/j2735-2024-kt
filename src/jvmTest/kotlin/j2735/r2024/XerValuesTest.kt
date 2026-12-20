package j2735.r2024

import asn1kmp.runtime.Xer
import asn1kmp.runtime.XerType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * The XER of made-up values of the types of every module: each line of xer-values.tsv is a type, a tab and the
 * XER of a value, which has to be read and written as the same XER.
 */
class XerValuesTest {

    // The companion of the type, or the type itself if it is an object, as one with no components is
    @Suppress("UNCHECKED_CAST")
    private fun xerType(type: String): XerType<Any> = Class.forName("j2735.r2024.$type").declaredFields
        .single { it.name == "Companion" || it.name == "INSTANCE" }.get(null) as XerType<Any>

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
