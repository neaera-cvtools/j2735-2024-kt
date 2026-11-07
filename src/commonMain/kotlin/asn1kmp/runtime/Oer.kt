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

/** What reads and writes the values of a type in OER: the generated codec of the type. */
interface OerType<T> {
    fun decodeOer(bits: BitBuffer): T
    fun encodeOer(bits: BitBuffer, value: T)
}

/** OER (X.696) with the generated codec of a type.  It writes CANONICAL-OER and reads BASIC-OER. */
object Oer {

    fun <T> decode(type: OerType<T>, bytes: ByteArray): T = type.decodeOer(BitBuffer.wrap(bytes))

    /** Decodes with a trace: the value, and where its parts are in the octets */
    fun <T> trace(type: OerType<T>, bytes: ByteArray): Pair<T, List<Trace.Span>> = Trace.of(bytes) { type.decodeOer(it) }

    fun <T> encode(type: OerType<T>, value: T): ByteArray {
        val bits = BitBuffer()
        type.encodeOer(bits, value)
        return bits.toByteArray()
    }

    fun <T> decodeHex(type: OerType<T>, hex: String): T = decode(type, hex.hexToBytes())

    fun <T> encodeHex(type: OerType<T>, value: T): String = encode(type, value).toHex()
}

/**
 * What generated OER codecs call: the steps that are the same for every type.  A size that every
 * value has is given as a number, and as -1 if the size varies.
 */
object OerRuntime {

    const val UNIVERSAL = 0
    const val APPLICATION = 1
    const val CONTEXT = 2
    const val PRIVATE = 3

    // Length determinant, X.696 8.6: one octet up to 127, otherwise the number of octets of the
    // length with the top bit set, then the length
    fun appendLength(bits: BitBuffer, length: Long) {
        require(length >= 0) { "Length $length is negative" }
        if (length < 128) {
            bits.append(length, 8)
            return
        }
        val octets = Octets.unsigned(length)
        bits.append(0x80L or octets.size.toLong(), 8)
        bits.append(octets)
    }

    fun consumeLength(bits: BitBuffer): Long {
        val first = bits.consumeLong(8)
        if (first < 128) {
            return first
        }
        return Octets.unsignedValue(consumeOctets(bits, first and 0x7F))
    }

    // Quantity, X.696 17.2: the number of items of a SEQUENCE OF, after the number of its octets
    fun appendQuantity(bits: BitBuffer, count: Long) {
        val octets = Octets.unsigned(count)
        appendLength(bits, octets.size.toLong())
        bits.append(octets)
    }

    fun consumeQuantity(bits: BitBuffer): Long = Octets.unsignedValue(consumeOctets(bits, consumeLength(bits)))

    fun consumeOctets(bits: BitBuffer, count: Long): ByteArray = bits.consumeBytes(toIntExact(count))

    // Tag, X.696 8.7: the class in the top two bits, then the number if under 63, otherwise in
    // the octets that follow, seven bits to an octet
    fun appendTag(bits: BitBuffer, tagClass: Int, number: Long) {
        if (number < 63) {
            bits.append((tagClass.toLong() shl 6) or number, 8)
            return
        }
        bits.append((tagClass.toLong() shl 6) or 0x3F, 8)
        var groups = 1
        while ((number ushr (7 * groups)) != 0L) {
            groups++
        }
        for (i in groups - 1 downTo 0) {
            val group = (number ushr (7 * i)) and 0x7F
            bits.append(if (i == 0) group else group or 0x80, 8)
        }
    }

    data class Tag(val tagClass: Int, val number: Long)

    fun consumeTag(bits: BitBuffer): Tag {
        val first = bits.consumeLong(8)
        val tagClass = (first shr 6).toInt()
        var number = first and 0x3F
        if (number < 63) {
            return Tag(tagClass, number)
        }
        number = 0
        do {
            val octet = bits.consumeLong(8)
            number = (number shl 7) or (octet and 0x7F)
        } while ((octet and 0x80) != 0L)
        return Tag(tagClass, number)
    }

    /**
     * An open type or extension addition, X.696 clause 30: the encoding of the value after its
     * length.
     *
     * @param content The encoding of the value
     */
    fun appendOpenType(bits: BitBuffer, content: BitBuffer) {
        val octets = content.toByteArray()
        appendLength(bits, octets.size.toLong())
        bits.append(octets)
    }

    /**
     * The outermost tag of an encoding, which a CHOICE writes before an alternative that is an untagged
     * CHOICE, whose encoding begins with it too (X.696 20.1 NOTE 3).
     *
     * @param content The encoding of the alternative
     */
    fun appendTagOf(bits: BitBuffer, content: BitBuffer) {
        val octets = content.toByteArray()
        var length = 1
        if ((octets[0].toInt() and 0x3F) == 0x3F) {
            while ((octets[length].toInt() and 0x80) != 0) length++
            length++
        }
        bits.append(octets.copyOf(length))
    }

    /** An encoding, appended as it is. */
    fun appendEncoding(bits: BitBuffer, content: BitBuffer) = bits.append(content.toByteArray())

    /** The octets of an open type, as a buffer to read its value from. */
    fun consumeOpenType(bits: BitBuffer): BitBuffer = bits.consume(toIntExact(consumeLength(bits) * 8))

    /**
     * X.696 clause 10.
     *
     * @param octets The number of octets every value has, or 0 if the number follows a length
     */
    fun consumeInteger(bits: BitBuffer, signed: Boolean, octets: Int): Long {
        val count = if (octets == 0) consumeLength(bits) else octets.toLong()
        val content = consumeOctets(bits, count)
        return if (signed) Octets.signedValue(content) else Octets.unsignedValue(content)
    }

    fun appendInteger(bits: BitBuffer, number: Long, signed: Boolean, octets: Int, type: String) {
        require(signed || number >= 0) { "$type value $number is negative" }
        if (octets == 0) {
            val content = if (signed) Octets.signed(number) else Octets.unsigned(number)
            appendLength(bits, content.size.toLong())
            bits.append(content)
            return
        }
        val width = octets * 8
        val fits = width == 64 || (if (signed) number >= -(1L shl (width - 1)) && number < (1L shl (width - 1))
                else number < (1L shl width))
        require(fits) { "$type value $number doesn't fit in $octets octets" }
        bits.append(number, width)
    }

    /** A number of up to 2^64 - 1 in eight octets. */
    /** An INTEGER of any size after its length, X.696 10.3 and 10.4. */
    fun consumeBigInteger(bits: BitBuffer, signed: Boolean): BigInt {
        val content = consumeOctets(bits, consumeLength(bits))
        return if (signed) BigInt.fromTwosComplement(content) else BigInt.fromUnsigned(content)
    }

    fun appendBigInteger(bits: BitBuffer, number: BigInt, signed: Boolean, type: String) {
        require(signed || !number.isNegative) { "$type value $number is negative" }
        val content = if (signed) number.toByteArray() else number.toUnsignedByteArray()
        appendLength(bits, content.size.toLong())
        bits.append(content)
    }

    fun consumeUnsigned(bits: BitBuffer): ULong = bits.consumeLong(64).toULong()

    fun appendUnsigned(bits: BitBuffer, number: ULong) = bits.append(number.toLong(), 64)

    fun consumeBoolean(bits: BitBuffer): Boolean = bits.consumeLong(8) != 0L

    fun appendBoolean(bits: BitBuffer, value: Boolean) = bits.append(if (value) 0xFFL else 0L, 8)

    // X.696 clause 11: the item with the value that is read
    fun <T : Asn1Enumerated> consumeEnumerated(bits: BitBuffer, items: List<T>, type: String): T {
        val first = bits.consumeLong(8)
        val number = if (first < 128) first else Octets.signedValue(consumeOctets(bits, first and 0x7F))
        return items.firstOrNull { it.number == number }
            ?: throw IllegalArgumentException("$type has no item with the value $number")
    }

    fun appendEnumerated(bits: BitBuffer, value: Asn1Enumerated) {
        val number = value.number
        if (number in 0 until 128) {
            bits.append(number, 8)
            return
        }
        val octets = Octets.signed(number)
        bits.append(0x80L or octets.size.toLong(), 8)
        bits.append(octets)
    }

    // X.696 clause 14
    fun consumeOctetString(bits: BitBuffer, fixed: Long): OctetString =
        OctetString(consumeOctets(bits, if (fixed < 0) consumeLength(bits) else fixed))

    fun appendOctets(bits: BitBuffer, value: OctetString, fixed: Long, type: String) {
        if (fixed < 0) {
            appendLength(bits, value.size.toLong())
        } else {
            require(value.size.toLong() == fixed) { "$type has ${value.size} octets, not $fixed" }
        }
        bits.append(value.toByteArray())
    }

    /**
     * X.696 clause 13.
     *
     * @param namedSize The size a value with named bits is filled up to with the trailing zero
     *     bits that weren't sent, or 0
     */
    fun consumeBitString(bits: BitBuffer, fixed: Long, namedSize: Int, type: String): BitString {
        if (fixed >= 0) {
            val length = toIntExact(fixed)
            return BitString(bits.consumeBytes((length + 7) / 8), length)
        }
        val octets = consumeLength(bits) - 1
        val unused = bits.consumeLong(8)
        require(octets >= 0 && unused <= 7 && unused <= octets * 8) {
            "$type has $unused unused bits in $octets octets"
        }
        val length = toIntExact(octets * 8 - unused)
        val value = BitString(consumeOctets(bits, octets), length)
        return if (length < namedSize) value.resized(namedSize) else value
    }

    /**
     * @param min The fewest bits a value with named bits is written with, when its size varies
     * @param named Whether the type has named bits, so that trailing zero bits aren't sent
     */
    fun appendBitString(bits: BitBuffer, value: BitString, fixed: Long, min: Long, named: Boolean) {
        if (fixed >= 0) {
            bits.append(value.resized(toIntExact(fixed)).toByteArray())
            return
        }
        var length = value.size
        if (named) {
            while (length > min && !value[length - 1]) {
                length--
            }
        }
        val octets = value.resized(length).toByteArray()
        appendLength(bits, octets.size + 1L)
        bits.append(octets.size * 8L - length, 8)
        bits.append(octets)
    }

    // X.696 clause 27: a string that always has a length, as UTF-8
    fun consumeUtf8(bits: BitBuffer): String =
        consumeOctets(bits, consumeLength(bits)).decodeToString(throwOnInvalidSequence = true)

    fun appendUtf8(bits: BitBuffer, text: String) {
        val octets = text.encodeToByteArray()
        appendLength(bits, octets.size.toLong())
        bits.append(octets)
    }

    /**
     * BMPString and UniversalString (X.696 27.2 to 27.4): the octets of BER, two or four to a
     * character, after their length unless the size is fixed.
     *
     * @param fixed The number of characters that every value has, or -1
     * @param octets The octets of a character
     */
    fun consumeWideString(bits: BitBuffer, fixed: Long, octets: Int): String {
        val length = if (fixed < 0) consumeLength(bits) else fixed * octets
        require(length % octets == 0L) { "$length octets aren't characters of $octets octets" }
        val content = BitBuffer.wrap(consumeOctets(bits, length))
        return UperRuntime.consumeCharacters(content, length / octets, octets * 8, null)
    }

    fun appendWideString(bits: BitBuffer, text: String, fixed: Long, octets: Int, type: String) {
        val length = UperRuntime.characters(text, octets * 8).size.toLong()
        if (fixed < 0) {
            appendLength(bits, length * octets)
        } else {
            require(length == fixed) { "$type has $length characters, not $fixed" }
        }
        UperRuntime.appendCharacters(bits, text, octets * 8, null, false, type)
    }

    // A string with an octet to a character
    fun consumeIa5(bits: BitBuffer, fixed: Long): String {
        val octets = consumeOctets(bits, if (fixed < 0) consumeLength(bits) else fixed)
        return CharArray(octets.size) { (octets[it].toInt() and 0x7F).toChar() }.concatToString()
    }

    fun appendIa5(bits: BitBuffer, text: String, fixed: Long, type: String) {
        for (ch in text) {
            require(ch.code <= 127) { "$type can't hold the character '$ch'" }
        }
        if (fixed < 0) {
            appendLength(bits, text.length.toLong())
        } else {
            require(text.length.toLong() == fixed) { "$type has ${text.length} characters, not $fixed" }
        }
        bits.append(ByteArray(text.length) { text[it].code.toByte() })
    }

    /**
     * The bitmap of the extension additions of a SEQUENCE (X.696 16.4), which is read past.
     *
     * @return A buffer with a bit for each addition, which may be more than this version knows
     */
    fun additions(bits: BitBuffer, type: String): BitBuffer {
        val octets = consumeLength(bits) - 1
        val unused = bits.consumeLong(8)
        require(octets >= 0 && unused <= 7 && unused <= octets * 8) {
            "The extension bitmap of $type has $unused unused bits in $octets octets"
        }
        val bitmap = bits.consume(toIntExact(octets * 8))
        return bitmap.consume(toIntExact(octets * 8 - unused))
    }

    /** Writes the bitmap of the extension additions, a bit for each one this version knows. */
    fun appendAdditions(bits: BitBuffer, vararg present: Boolean) {
        val octets = (present.size + 7) / 8
        appendLength(bits, octets + 1L)
        bits.append(octets * 8L - present.size, 8)
        for (each in present) {
            bits.append(each)
        }
        bits.append(0L, octets * 8 - present.size)
    }

    /** What generated code does for a type that no codec could be written for. */
    fun unsupported(reason: String): Nothing = throw UnsupportedOperationException(reason)

    /** Reads past the extension additions from the one with the index. */
    fun skipAdditions(bits: BitBuffer, bitmap: BitBuffer, from: Int) {
        for (i in from until bitmap.length) {
            if (bitmap[i]) {
                consumeOpenType(bits)
            }
        }
    }

    /**
     * OBJECT IDENTIFIER and RELATIVE-OID (X.696 clause 21 and 22): a length, then the contents
     * octets of BER.
     *
     * @return The arcs as numbers with dots, eg 2.999.12
     */
    fun consumeObjectIdentifier(bits: BitBuffer, relative: Boolean): String =
        ObjectIdentifiers.text(consumeOctets(bits, consumeLength(bits)), relative)

    fun appendObjectIdentifier(bits: BitBuffer, arcs: String, relative: Boolean) {
        val octets = ObjectIdentifiers.octets(arcs, relative)
        appendLength(bits, octets.size.toLong())
        bits.append(octets)
    }
}
