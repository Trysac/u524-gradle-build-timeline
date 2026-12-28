package io.github.trysac.gradle_build_timeline

private const val MAX_DEPTH = 16
private const val HEX_RADIX = 16
private const val UNICODE_DIGITS = 4

private val LITERALS: Map<String, Boolean?> = mapOf("true" to true, "false" to false, "null" to null)

private fun fail(message: String): Nothing = throw TimelineException("invalid_json", message)

private fun simpleEscape(c: Char): Char? =
    when (c) {
        '"', '\\', '/' -> c
        'b' -> '\b'
        'f' -> '\u000C'
        'n' -> '\n'
        'r' -> '\r'
        't' -> '\t'
        else -> null
    }

/**
 * Minimal strict JSON reader for the timeline lines. Objects become maps, arrays lists, numbers
 * `Long`; nesting deeper than 16 levels is rejected.
 */
internal class MiniJson(
    private val src: String,
) {
    private var pos = 0

    fun parseDocument(): Any? {
        val result = value(0)
        skipWs()
        if (pos != src.length) {
            fail("unexpected data after the value")
        }
        return result
    }

    private fun skipWs() {
        while (pos < src.length && src[pos].isWhitespace()) {
            pos++
        }
    }

    private fun accept(c: Char): Boolean {
        skipWs()
        val hit = pos < src.length && src[pos] == c
        if (hit) {
            pos++
        }
        return hit
    }

    private fun expect(c: Char) {
        if (!accept(c)) {
            fail("expected '$c'")
        }
    }

    private fun value(depth: Int): Any? {
        if (depth > MAX_DEPTH) {
            fail("nesting too deep")
        }
        skipWs()
        val c = src.getOrNull(pos) ?: fail("unexpected end of line")
        return when {
            c == '{' -> {
                obj(depth)
            }

            c == '[' -> {
                arr(depth)
            }

            c == '"' -> {
                str()
            }

            c == '-' || c.isDigit() -> {
                num()
            }

            else -> {
                val word = LITERALS.keys.firstOrNull { src.startsWith(it, pos) } ?: fail("unexpected character")
                pos += word.length
                LITERALS[word]
            }
        }
    }

    private fun obj(depth: Int): Map<String, Any?> {
        pos++
        val map = LinkedHashMap<String, Any?>()
        if (!accept('}')) {
            do {
                skipWs()
                if (src.getOrNull(pos) != '"') {
                    fail("expected a string key")
                }
                val key = str()
                expect(':')
                map[key] = value(depth + 1)
            } while (accept(','))
            expect('}')
        }
        return map
    }

    private fun arr(depth: Int): List<Any?> {
        pos++
        val list = ArrayList<Any?>()
        if (!accept(']')) {
            do {
                list.add(value(depth + 1))
            } while (accept(','))
            expect(']')
        }
        return list
    }

    private fun str(): String {
        pos++
        val sb = StringBuilder()
        while (pos < src.length) {
            val c = src[pos++]
            if (c == '"') {
                return sb.toString()
            }
            sb.append(if (c == '\\') escape() else c)
        }
        fail("unterminated string")
    }

    private fun escape(): Char {
        val e = src.getOrNull(pos++) ?: fail("unterminated escape")
        if (e != 'u') {
            return simpleEscape(e) ?: fail("bad escape")
        }
        val hex = src.substring(pos, minOf(pos + UNICODE_DIGITS, src.length))
        if (hex.length != UNICODE_DIGITS || hex.any { it.digitToIntOrNull(HEX_RADIX) == null }) {
            fail("bad unicode escape")
        }
        pos += UNICODE_DIGITS
        return hex.toInt(HEX_RADIX).toChar()
    }

    private fun num(): Long {
        val start = pos
        while (pos < src.length && (src[pos].isDigit() || src[pos] in "+-.eE")) {
            pos++
        }
        val text = src.substring(start, pos)
        return text.toLongOrNull()
            ?: text.toDoubleOrNull()?.takeIf { it.isFinite() }?.toLong()
            ?: fail("bad number")
    }
}
