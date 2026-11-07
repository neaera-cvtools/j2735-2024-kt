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

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.JsonUnquotedLiteral
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.longOrNull

/** What reads and writes the values of a type in JER: the generated codec of the type. */
interface JerType<T> {
    fun decodeJer(json: JsonElement): T
    fun encodeJer(value: T): JsonElement
}

/** JER (X.697) with the generated codec of a type. */
object Jer {

    fun <T> decode(type: JerType<T>, text: String): T = type.decodeJer(Json.parseToJsonElement(text))

    fun <T> encode(type: JerType<T>, value: T): String = type.encodeJer(value).toString()
}

/**
 * What is wrong with a JER value, and the JSON value that it is about, which a host can look up
 * in the text it read: for a component that is missing it is the object that lacks it.
 */
class JerException(message: String, val element: JsonElement) : IllegalArgumentException(message)

/** What generated JER codecs call: the steps that are the same for every type. */
object JerRuntime {

    /**
     * The last JSON value that a step was given.  A failure that isn't a [JerException], such as
     * an alternative of a CHOICE that the type doesn't have, is about this one.  A host sets it to
     * null before it reads a value.
     */
    var touched: JsonElement? = null

    fun obj(json: JsonElement, type: String): JsonObject {
        touched = json
        return json as? JsonObject ?: throw JerException("$type is not a JSON object: $json", json)
    }

    fun array(json: JsonElement, type: String): JsonArray {
        touched = json
        return json as? JsonArray ?: throw JerException("$type is not a JSON array: $json", json)
    }

    /**
     * The member of a SEQUENCE, or null if it is absent.  A member that is null is absent too
     * (X.697 27.3.4), which isn't asked for a component whose type has null as a value.
     */
    fun member(json: JsonObject, name: String): JsonElement? = json[name].takeIf { it !is JsonNull }

    fun required(json: JsonObject, name: String, type: String): JsonElement {
        touched = json
        return json[name] ?: throw JerException("$type has no $name", json)
    }

    /** The one member of a CHOICE or of an open type value, which names what the value is. */
    fun single(json: JsonElement, type: String): Map.Entry<String, JsonElement> =
        obj(json, type).entries.singleOrNull()
            ?: throw JerException("$type is not a JSON object with one member: $json", json)

    /** Fails for the member of a CHOICE that is none of its alternatives. */
    fun unknownAlternative(json: JsonElement, name: String, type: String): Nothing =
        throw JerException("$type has no alternative $name", json)

    /**
     * The value that a string with a contents constraint holds (X.697 24.4, 25.4): the member
     * named containing, or, from a string of hex, the JSON that its octets are.
     */
    fun contained(json: JsonElement, type: String): JsonElement {
        touched = json
        if (json is JsonObject) {
            return json.entries.singleOrNull()?.takeIf { it.key == CONTAINING }?.value
                ?: throw JerException("$type is not a JSON object with the one member $CONTAINING: $json", json)
        }
        val octets = hexOf(json) { OctetString.fromHex(string(json, type)) }.toByteArray()
        return try {
            Json.parseToJsonElement(octets.decodeToString(throwOnInvalidSequence = true))
        } catch (e: Exception) {
            throw JerException("The octets of $type aren't a JSON value: ${e.message}", json)
        }
    }

    private const val CONTAINING = "containing"

    // The octets of a string that is written as the value it contains: its JER (X.697 7.6.2)
    private fun containing(json: JsonElement): ByteArray? =
        (json as? JsonObject)?.entries?.singleOrNull()?.takeIf { it.key == CONTAINING }
            ?.value?.toString()?.encodeToByteArray()

    /**
     * A string of one of the types of before Unicode, which is the octets of its characters as
     * hex (X.697 38.2).  An octet is a character here, as in BER.
     */
    fun stringOfOctets(json: JsonElement, type: String): String {
        val octets = octetString(json, type).toByteArray()
        return CharArray(octets.size) { (octets[it].toInt() and 0xFF).toChar() }.concatToString()
    }

    fun stringOfOctets(text: String, type: String): JsonElement = JsonPrimitive(OctetString(ByteArray(text.length) {
        require(text[it].code <= 0xFF) { "$type can't hold U+${text[it].code.toString(16)}" }
        text[it].code.toByte()
    }).toHex())

    /**
     * An object identifier, or a relative one, as its numbers with a dot between them.  One that
     * is read may have names (X.680 32.3): a number after its name in brackets, and a name alone
     * for the arcs that have one in X.660.
     */
    fun objectIdentifier(json: JsonElement, relative: Boolean, type: String): String =
        objectIdentifierNumbers(string(json, type), relative) { part ->
            throw JerException("$type is not an object identifier: $part has no number", json)
        }

    fun long(json: JsonElement, type: String): Long {
        touched = json
        return (json as? JsonPrimitive)?.takeIf { !it.isString }?.longOrNull
            ?: throw JerException("$type is not a whole number: $json", json)
    }

    /** A whole number of up to 2^64 - 1 */
    fun unsigned(json: JsonElement, type: String): ULong {
        touched = json
        return (json as? JsonPrimitive)?.takeIf { !it.isString }?.content?.toULongOrNull()
            ?: throw JerException("$type is not a whole number from 0 to 2^64 - 1: $json", json)
    }

    fun unsigned(number: ULong): JsonElement = Json.parseToJsonElement(number.toString())

    /** A whole number of any size */
    fun bigInt(json: JsonElement, type: String): BigInt {
        touched = json
        return (json as? JsonPrimitive)?.takeIf { !it.isString }?.content?.let { BigInt.parseOrNull(it) }
            ?: throw JerException("$type is not a whole number: $json", json)
    }

    // Unquoted, since a serializer writes a literal that isn't a Long as a Double
    @OptIn(ExperimentalSerializationApi::class)
    fun bigInt(number: BigInt): JsonElement = JsonUnquotedLiteral(number.toString())

    fun boolean(json: JsonElement, type: String): Boolean {
        touched = json
        return (json as? JsonPrimitive)?.takeIf { !it.isString }?.booleanOrNull
            ?: throw JerException("$type is not true or false: $json", json)
    }

    fun string(json: JsonElement, type: String): String {
        touched = json
        return (json as? JsonPrimitive)?.takeIf { it.isString }?.content
            ?: throw JerException("$type is not a string: $json", json)
    }

    fun nullValue(json: JsonElement, type: String) {
        touched = json
        if (json !is JsonNull) {
            throw JerException("$type is not null: $json", json)
        }
    }

    /** The item of an ENUMERATED with the name. */
    fun <T : Asn1Enumerated> enumerated(json: JsonElement, items: List<T>, type: String): T {
        val name = string(json, type)
        return items.firstOrNull { it.asn1Name == name } ?: throw JerException("$type has no item $name", json)
    }

    // What the text of a hex string says is wrong with it is about the string
    private inline fun <T> hexOf(json: JsonElement, block: () -> T): T = try {
        block()
    } catch (e: JerException) {
        throw e
    } catch (e: IllegalArgumentException) {
        throw JerException(e.message ?: e.toString(), json)
    }

    /** The octets as hex, or the value that they contain, whose JER they then are (X.697 25.4) */
    fun octetString(json: JsonElement, type: String): OctetString =
        containing(json)?.let { OctetString(it) } ?: hexOf(json) { OctetString.fromHex(string(json, type)) }

    /** A BIT STRING of a fixed size: the octets as hex (X.697 clause 24). */
    fun bitString(json: JsonElement, size: Int, type: String): BitString =
        hexOf(json) { BitString(string(json, type).hexToBytes(), size) }

    /** A BIT STRING whose size varies: an object with the octets as hex and the number of bits. */
    fun bitStringOfAnySize(json: JsonElement, type: String): BitString {
        containing(json)?.let { return BitString(it, it.size * 8) }
        val members = obj(json, type)
        val length = long(required(members, "length", type), type)
        val value = required(members, "value", type)
        return hexOf(value) { BitString(string(value, type).hexToBytes(), toIntExact(length)) }
    }

    fun bitStringOfAnySize(value: BitString): JsonElement =
        JsonObject(mapOf("value" to JsonPrimitive(value.toHex()), "length" to JsonPrimitive(value.size)))

    /** What generated code does for a type that no codec could be written for. */
    fun unsupported(reason: String): Nothing = throw UnsupportedOperationException(reason)
}
