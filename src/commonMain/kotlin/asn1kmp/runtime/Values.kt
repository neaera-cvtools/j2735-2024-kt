/*
 * SPDX-License-Identifier: Apache-2.0 WITH LLVM-exception
 *
 * Copyright 2026 Neaera Consulting LLC
 *
 * Licensed under the Apache License, Version 2.0 (the "License") with the LLVM Exceptions; you may
 * not use this file except in compliance with them.  You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * and the exceptions are in the LICENSE file of this runtime and at
 * https://spdx.org/licenses/LLVM-exception.html.
 *
 * Unless required by applicable law or agreed to in writing, software distributed under the License is
 * distributed on an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or
 * implied.  See the License for the specific language governing permissions and limitations under the
 * License.
 */

package asn1kmp.runtime

private const val HEX = "0123456789ABCDEF"

fun ByteArray.toHex(): String {
    val chars = CharArray(size * 2)
    for (i in indices) {
        val octet = this[i].toInt() and 0xFF
        chars[i * 2] = HEX[octet ushr 4]
        chars[i * 2 + 1] = HEX[octet and 0xF]
    }
    return chars.concatToString()
}

fun String.hexToBytes(): ByteArray {
    require(length % 2 == 0) { "Hex text has an odd number of digits: $this" }
    return ByteArray(length / 2) {
        val high = this[it * 2].digitToIntOrNull(16)
        val low = this[it * 2 + 1].digitToIntOrNull(16)
        require(high != null && low != null) { "Not hex text: $this" }
        ((high shl 4) or low).toByte()
    }
}

/** An ENUMERATED item. */
interface Asn1Enumerated {
    /** The name in the ASN.1 */
    val asn1Name: String

    /** The value in the ASN.1 */
    val number: Long

    /** Whether the item comes after the extension marker */
    val isExtension: Boolean
}

/** The value of a NULL that is written in place, with no type of its own. */
data object Asn1Null

/** The value of an OCTET STRING.  It compares by content, which a ByteArray doesn't. */
class OctetString(octets: ByteArray) {

    private val octets = octets.copyOf()

    val size: Int get() = octets.size

    operator fun get(index: Int): Byte = octets[index]

    fun toByteArray(): ByteArray = octets.copyOf()

    fun toHex(): String = octets.toHex()

    override fun equals(other: Any?): Boolean = other is OctetString && octets.contentEquals(other.octets)

    override fun hashCode(): Int = octets.contentHashCode()

    override fun toString(): String = toHex()

    companion object {
        fun fromHex(hex: String) = OctetString(hex.hexToBytes())
    }
}

/**
 * The value of a BIT STRING: a number of bits, the first of which is the most significant bit of
 * the first octet.
 */
class BitString(octets: ByteArray, val size: Int) {

    private val octets: ByteArray

    init {
        require(size >= 0 && size <= octets.size * 8) { "$size bits don't fit in ${octets.size} octets" }
        val count = (size + 7) ushr 3
        this.octets = octets.copyOf(count)
        // The bits after the last one are zero, so that equal values have equal octets
        val partial = size and 7
        if (partial != 0) {
            this.octets[count - 1] = (this.octets[count - 1].toInt() and (0xFF shl (8 - partial))).toByte()
        }
    }

    /** Whether the bit is set.  A bit past the end isn't. */
    operator fun get(index: Int): Boolean {
        if (index < 0) {
            throw IndexOutOfBoundsException("bitIndex < 0: $index")
        }
        return index < size && (octets[index ushr 3].toInt() and (0x80 ushr (index and 7))) != 0
    }

    /** The bits in whole octets, the rest of the last octet zero. */
    fun toByteArray(): ByteArray = octets.copyOf()

    fun toHex(): String = octets.toHex()

    fun toBinaryString(): String = CharArray(size) { if (get(it)) '1' else '0' }.concatToString()

    /** The same value with the bit set or cleared. */
    fun with(index: Int, set: Boolean): BitString {
        if (index < 0 || index >= size) {
            throw IndexOutOfBoundsException("There is no bit $index in $size bits")
        }
        val changed = octets.copyOf()
        val mask = 0x80 ushr (index and 7)
        val octet = changed[index ushr 3].toInt()
        changed[index ushr 3] = (if (set) octet or mask else octet and mask.inv()).toByte()
        return BitString(changed, size)
    }

    /** The same bits with zeros added or bits dropped at the end. */
    fun resized(size: Int): BitString = BitString(octets.copyOf((size + 7) ushr 3), size)

    override fun equals(other: Any?): Boolean =
        other is BitString && size == other.size && octets.contentEquals(other.octets)

    override fun hashCode(): Int = 31 * size + octets.contentHashCode()

    override fun toString(): String = toBinaryString()

    companion object {
        fun fromBinaryString(bits: String): BitString {
            val octets = ByteArray((bits.length + 7) ushr 3)
            for (i in bits.indices) {
                when (bits[i]) {
                    '1' -> octets[i ushr 3] = (octets[i ushr 3].toInt() or (0x80 ushr (i and 7))).toByte()
                    '0' -> {}
                    else -> throw IllegalArgumentException("Not a binary string: $bits")
                }
            }
            return BitString(octets, bits.length)
        }

        /** All the bits of the octets. */
        fun fromHex(hex: String): BitString = hex.hexToBytes().let { BitString(it, it.size * 8) }

        /** A value of the size with the listed bits set, eg the named bits of the type. */
        fun of(size: Int, vararg set: Int): BitString {
            val octets = ByteArray((size + 7) ushr 3)
            for (bit in set) {
                require(bit in 0 until size) { "There is no bit $bit in $size bits" }
                octets[bit ushr 3] = (octets[bit ushr 3].toInt() or (0x80 ushr (bit and 7))).toByte()
            }
            return BitString(octets, size)
        }
    }
}

/**
 * A range of values or sizes as an encoding uses it.
 *
 * @param min The lower bound, or null if there is none
 * @param max The upper bound, or null if there is none
 * @param extensible Whether values outside the bounds are allowed
 */
data class Bounds(val min: Long?, val max: Long?, val extensible: Boolean = false) {

    fun contains(value: Long): Boolean = (min == null || value >= min) && (max == null || value <= max)
}

/** Numbers as octets, the most significant first. */
object Octets {

    /** A number in two's complement in the fewest octets. */
    fun signed(number: Long): ByteArray {
        var count = 8
        while (count > 1) {
            val top = (number shr ((count - 1) * 8)).toInt() and 0xFF
            val next = (number shr ((count - 2) * 8)).toInt() and 0x80
            if ((top == 0 && next == 0) || (top == 0xFF && next != 0)) count-- else break
        }
        return ByteArray(count) { (number shr ((count - 1 - it) * 8)).toByte() }
    }

    fun signedValue(octets: ByteArray): Long {
        var value = if (octets.isNotEmpty() && octets[0] < 0) -1L else 0L
        for (octet in octets) {
            // The number so far has to keep its sign after the shift
            if (value != (value shl 8) shr 8) {
                throw ArithmeticException("A number of ${octets.size} octets is too large")
            }
            value = (value shl 8) or (octet.toLong() and 0xFF)
        }
        return value
    }

    /** A number that isn't negative in the fewest octets, at least one. */
    fun unsigned(number: Long): ByteArray {
        require(number >= 0) { "$number is negative" }
        var count = 1
        while (count < 8 && (number ushr (count * 8)) != 0L) {
            count++
        }
        return ByteArray(count) { (number ushr ((count - 1 - it) * 8)).toByte() }
    }

    fun unsignedValue(octets: ByteArray): Long {
        var value = 0L
        for (octet in octets) {
            // The number so far has to leave the sign bit clear after the shift
            if (value ushr 55 != 0L) {
                throw ArithmeticException("A number of ${octets.size} octets is too large")
            }
            value = (value shl 8) or (octet.toLong() and 0xFF)
        }
        return value
    }
}

/** The value of a mandatory component in a builder, which has to be set. */
fun <T : Any> mandatory(value: T?, component: String, type: String): T =
    value ?: throw IllegalStateException("Mandatory component $component of $type is not set")

internal fun toIntExact(value: Long): Int {
    if (value < Int.MIN_VALUE || value > Int.MAX_VALUE) {
        throw ArithmeticException("$value doesn't fit in an Int")
    }
    return value.toInt()
}

/**
 * The contents octets of an OBJECT IDENTIFIER or RELATIVE-OID in BER (X.690 8.19 and 8.20), which
 * UPER and OER write after a length.  The value is the arcs as numbers with dots, eg 2.999.12.
 */
object ObjectIdentifiers {

    /**
     * @param relative Whether the value is a RELATIVE-OID, whose first two arcs aren't one number
     */
    fun octets(text: String, relative: Boolean): ByteArray {
        val arcs = text.trim().split('.').map {
            it.trim().toLongOrNull()
                ?: throw IllegalArgumentException("Object identifier value $text isn't numbers separated by dots")
        }
        val octets = ArrayList<Byte>()
        var next = 0
        if (!relative) {
            // The first two arcs are one number
            require(arcs.size >= 2) { "OBJECT IDENTIFIER value $text has fewer than two arcs" }
            appendSubidentifier(octets, arcs[0] * 40 + arcs[1])
            next = 2
        }
        for (i in next until arcs.size) {
            appendSubidentifier(octets, arcs[i])
        }
        return octets.toByteArray()
    }

    // Seven bits to an octet, the most significant first, with the top bit set on all but the last
    private fun appendSubidentifier(octets: MutableList<Byte>, number: Long) {
        var groups = 1
        while (groups < 9 && (number ushr (7 * groups)) != 0L) {
            groups++
        }
        for (i in groups - 1 downTo 0) {
            val group = ((number ushr (7 * i)) and 0x7F).toInt()
            octets.add((if (i == 0) group else group or 0x80).toByte())
        }
    }

    fun text(octets: ByteArray, relative: Boolean): String {
        val arcs = ArrayList<Long>()
        var number = 0L
        for (octet in octets) {
            number = (number shl 7) or (octet.toLong() and 0x7F)
            if ((octet.toInt() and 0x80) == 0) {
                if (!relative && arcs.isEmpty()) {
                    // X.690 8.19.4: the first arc is 0, 1 or 2, and only 2 has second arcs over 39
                    val first = minOf(number / 40, 2)
                    arcs.add(first)
                    arcs.add(number - first * 40)
                } else {
                    arcs.add(number)
                }
                number = 0
            }
        }
        return arcs.joinToString(".")
    }
}

/**
 * An object identifier, or a relative one, as its numbers with a dot between them.  The text may
 * have names (X.680 32.3): a number after its name in brackets, and a name alone for the arcs that
 * have one in X.660.  A part with no number is given to fail, which throws.
 */
internal inline fun objectIdentifierNumbers(text: String, relative: Boolean, fail: (String) -> Nothing): String {
    if (text.all { it.isDigit() || it == '.' }) return text
    val parts = text.split('.')
    val numbers = ArrayList<String>()
    for ((index, part) in parts.withIndex()) {
        val name = part.substringBefore('(')
        val number = when {
            part.isNotEmpty() && part.all { it.isDigit() } -> part
            part.endsWith(")") && '(' in part -> part.substring(name.length + 1, part.length - 1)
            relative -> part
            index == 0 -> ROOT_ARCS[part]
            index == 1 -> SECOND_ARCS[numbers[0]]?.get(part)
            index == 2 && numbers[0] == "0" && numbers[1] == "0" && part.length == 1 && part[0] in 'a'..'z' ->
                (part[0] - 'a' + 1).toString()
            else -> part
        }
        if (number == null || number.isEmpty() || !number.all { it.isDigit() }) {
            fail(part)
        }
        numbers.add(number)
    }
    return numbers.joinToString(".")
}

internal val ROOT_ARCS = mapOf("itu-t" to "0", "ccitt" to "0", "iso" to "1", "joint-iso-itu-t" to "2",
    "joint-iso-ccitt" to "2")

internal val SECOND_ARCS = mapOf(
    "0" to mapOf("recommendation" to "0", "question" to "1", "administration" to "2", "network-operator" to "3",
        "identified-organization" to "4"),
    "1" to mapOf("standard" to "0", "registration-authority" to "1", "member-body" to "2",
        "identified-organization" to "3"))
