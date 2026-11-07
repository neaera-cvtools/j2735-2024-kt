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

/**
 * Where the parts of a value are in its encoding, which a decoder records when the buffer it reads
 * has a trace: codecs generated with tracing call enter and exit of the buffer around each
 * component, alternative and item.
 */
class Trace {

    /**
     * The bits of a part of the value.
     *
     * @param path As in a constraint violation without the name of the type, eg `.fruit[1].apple`,
     *     or empty for the whole value
     * @param from The first bit, from the start of the encoding
     * @param to The bit after the last
     */
    data class Span(val path: String, val from: Int, val to: Int)

    private val paths = ArrayList<String>()
    private val starts = ArrayList<Int>()
    private val recorded = ArrayList<Span>()

    /** In the order they end, the whole value last */
    val spans: List<Span> get() = recorded

    internal fun enter(segment: String, at: Int) {
        paths.add((paths.lastOrNull() ?: "") + segment)
        starts.add(at)
    }

    internal fun exit(at: Int) {
        val from = starts.removeAt(starts.size - 1)
        recorded.add(Span(paths.removeAt(paths.size - 1), from, maxOf(from, at)))
    }

    companion object {
        /**
         * Decodes an encoding with a trace.
         *
         * @param strict Whether the encoding is DER, which has nothing after the value
         * @return The value, and where its parts are
         */
        fun <T> of(bytes: ByteArray, strict: Boolean = false, decode: (BitBuffer) -> T): Pair<T, List<Span>> {
            val bits = BitBuffer.wrap(bytes)
            bits.strict = strict
            val trace = Trace()
            bits.trace = trace
            val value = decode(bits)
            require(!strict || bits.isEmpty) { "${bits.length / 8} octets after the value" }
            trace.recorded.add(Span("", 0, bits.position))
            return Pair(value, trace.spans)
        }
    }
}
