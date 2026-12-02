package com.courieriot.frontier.game

/**
 * Tiny dependency-free JSON reader/writer used for game content files.
 * Objects become LinkedHashMap<String, Any?>, arrays List<Any?>, numbers Double.
 */
object Json {
    fun parse(text: String): Any? = Parser(text).run {
        val v = value()
        ws()
        if (i < s.length) err("trailing characters")
        v
    }

    private class Parser(val s: String) {
        var i = 0

        fun err(msg: String): Nothing = throw IllegalArgumentException("JSON $msg at ${line()}")
        fun line(): String {
            var ln = 1
            for (k in 0 until minOf(i, s.length)) if (s[k] == '\n') ln++
            return "line $ln"
        }

        fun ws() {
            while (i < s.length) {
                val c = s[i]
                if (c == ' ' || c == '\n' || c == '\r' || c == '\t') i++
                else if (c == '/' && i + 1 < s.length && s[i + 1] == '/') {
                    // allow // comments in content files
                    while (i < s.length && s[i] != '\n') i++
                } else break
            }
        }

        fun value(): Any? {
            ws()
            if (i >= s.length) err("unexpected end")
            return when (val c = s[i]) {
                '{' -> obj()
                '[' -> arr()
                '"' -> str()
                't' -> lit("true", true)
                'f' -> lit("false", false)
                'n' -> lit("null", null)
                else -> if (c == '-' || c.isDigit()) num() else err("unexpected '$c'")
            }
        }

        fun lit(word: String, v: Any?): Any? {
            if (!s.startsWith(word, i)) err("expected $word")
            i += word.length
            return v
        }

        fun num(): Double {
            val start = i
            if (s[i] == '-') i++
            while (i < s.length && (s[i].isDigit() || s[i] == '.' || s[i] == 'e' || s[i] == 'E' || s[i] == '+' || s[i] == '-')) i++
            return s.substring(start, i).toDoubleOrNull() ?: err("bad number")
        }

        fun str(): String {
            i++ // opening quote
            val sb = StringBuilder()
            while (true) {
                if (i >= s.length) err("unterminated string")
                val c = s[i++]
                when (c) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        val e = s[i++]
                        when (e) {
                            'n' -> sb.append('\n')
                            't' -> sb.append('\t')
                            'r' -> sb.append('\r')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'u' -> {
                                sb.append(s.substring(i, i + 4).toInt(16).toChar())
                                i += 4
                            }
                            else -> sb.append(e)
                        }
                    }
                    else -> sb.append(c)
                }
            }
        }

        fun arr(): List<Any?> {
            i++
            val out = ArrayList<Any?>()
            ws()
            if (s[i] == ']') { i++; return out }
            while (true) {
                out.add(value())
                ws()
                when (s[i++]) {
                    ',' -> { ws(); if (s[i] == ']') { i++; return out } }
                    ']' -> return out
                    else -> err("expected , or ]")
                }
            }
        }

        fun obj(): Map<String, Any?> {
            i++
            val out = LinkedHashMap<String, Any?>()
            ws()
            if (s[i] == '}') { i++; return out }
            while (true) {
                ws()
                if (s[i] != '"') err("expected key")
                val k = str()
                ws()
                if (s[i++] != ':') err("expected :")
                out[k] = value()
                ws()
                when (s[i++]) {
                    ',' -> { ws(); if (s[i] == '}') { i++; return out } }
                    '}' -> return out
                    else -> err("expected , or }")
                }
            }
        }
    }

    fun write(v: Any?, indent: String = "  "): String = StringBuilder().also { w(it, v, indent, "") }.toString()

    private fun w(sb: StringBuilder, v: Any?, ind: String, cur: String) {
        when (v) {
            null -> sb.append("null")
            is String -> quote(sb, v)
            is Boolean -> sb.append(v)
            is Int, is Long -> sb.append(v)
            is Float -> num(sb, v.toDouble())
            is Double -> num(sb, v)
            is Map<*, *> -> {
                if (v.isEmpty()) { sb.append("{}"); return }
                // short flat objects stay on one line, so content files are easy to scan
                val flat = v.values.none { it is Map<*, *> || (it is List<*> && it.isNotEmpty()) } && v.size <= 12
                if (flat) {
                    sb.append("{ ")
                    v.entries.forEachIndexed { k, e ->
                        if (k > 0) sb.append(", ")
                        quote(sb, e.key.toString()); sb.append(": "); w(sb, e.value, ind, cur)
                    }
                    sb.append(" }")
                    return
                }
                sb.append("{\n")
                val next = cur + ind
                v.entries.forEachIndexed { k, e ->
                    sb.append(next); quote(sb, e.key.toString()); sb.append(": "); w(sb, e.value, ind, next)
                    if (k < v.size - 1) sb.append(',')
                    sb.append('\n')
                }
                sb.append(cur).append('}')
            }
            is List<*> -> {
                if (v.isEmpty()) { sb.append("[]"); return }
                val flat = v.all { it !is Map<*, *> && it !is List<*> }
                if (flat) {
                    sb.append('[')
                    v.forEachIndexed { k, e -> if (k > 0) sb.append(", "); w(sb, e, ind, cur) }
                    sb.append(']')
                    return
                }
                sb.append("[\n")
                val next = cur + ind
                v.forEachIndexed { k, e ->
                    sb.append(next); w(sb, e, ind, next)
                    if (k < v.size - 1) sb.append(',')
                    sb.append('\n')
                }
                sb.append(cur).append(']')
            }
            is Enum<*> -> quote(sb, v.name)
            else -> quote(sb, v.toString())
        }
    }

    private fun num(sb: StringBuilder, d: Double) {
        if (d == Math.floor(d) && kotlin.math.abs(d) < 1e15) sb.append(d.toLong()) else sb.append(d)
    }

    private fun quote(sb: StringBuilder, s: String) {
        sb.append('"')
        for (c in s) {
            when (c) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\n' -> sb.append("\\n")
                '\t' -> sb.append("\\t")
                else -> if (c < ' ') sb.append(String.format("\\u%04x", c.code)) else sb.append(c)
            }
        }
        sb.append('"')
    }
}

// ---------------- small typed accessors ----------------

@Suppress("UNCHECKED_CAST")
fun Any?.obj(): Map<String, Any?> = this as? Map<String, Any?> ?: emptyMap()

@Suppress("UNCHECKED_CAST")
fun Any?.list(): List<Any?> = this as? List<Any?> ?: emptyList()

fun Map<String, Any?>.str(k: String, def: String = ""): String = (this[k] as? String) ?: def
fun Map<String, Any?>.strOrNull(k: String): String? = this[k] as? String
fun Map<String, Any?>.dbl(k: String, def: Double = 0.0): Double = (this[k] as? Double) ?: def
fun Map<String, Any?>.flt(k: String, def: Float = 0f): Float = (this[k] as? Double)?.toFloat() ?: def
fun Map<String, Any?>.int(k: String, def: Int = 0): Int = (this[k] as? Double)?.toInt() ?: def
fun Map<String, Any?>.bool(k: String, def: Boolean = false): Boolean = (this[k] as? Boolean) ?: def
fun Map<String, Any?>.long(k: String, def: Long = 0L): Long = (this[k] as? Double)?.toLong() ?: def
