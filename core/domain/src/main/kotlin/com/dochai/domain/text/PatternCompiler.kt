package com.dochai.domain.text

/**
 * Compiles the small grammar used in the locale data files into an anchored regex over *normalized* text.
 *
 *  - `word`            a literal word
 *  - `(a|b c|d)`       one of several words/phrases
 *  - `[a|b]` or `[a]`  optional word/phrase (with alternatives)
 *  - `{slot}`          captures one or more words (lazy) into slot `slot`
 *
 * Example: `(open|launch) [the] {app} [app]`.
 */
class CompiledPattern internal constructor(
    val source: String,
    private val regex: Regex,
    val slotNames: List<String>,
) {
    fun match(normalizedText: String): Map<String, String>? {
        // Every atom carries its own leading space, so the text is matched with one prepended.
        val m = regex.matchEntire(" $normalizedText") ?: return null
        return slotNames.associateWith { name -> m.groups[name]?.value.orEmpty() }
    }
}

object PatternCompiler {
    private data class Atom(val body: String, val optional: Boolean)

    fun compile(source: String): CompiledPattern {
        val atoms = mutableListOf<Atom>()
        val slots = mutableListOf<String>()
        var i = 0
        while (i < source.length) {
            when (val c = source[i]) {
                ' ' -> i++
                '(', '[' -> {
                    val close = if (c == '(') ')' else ']'
                    val end = source.indexOf(close, i)
                    require(end > i) { "Unclosed '$c' in pattern: $source" }
                    val alts = source.substring(i + 1, end).split('|').map { phrase(it) }
                    atoms += Atom("(?:" + alts.joinToString("|") + ")", optional = c == '[')
                    i = end + 1
                }
                '{' -> {
                    val end = source.indexOf('}', i)
                    require(end > i) { "Unclosed '{' in pattern: $source" }
                    val name = source.substring(i + 1, end).substringBefore(':').trim()
                    require(name.matches(Regex("[a-z][a-z0-9]*"))) { "Bad slot name '$name' in: $source" }
                    require(name !in slots) { "Duplicate slot '$name' in: $source" }
                    slots += name
                    atoms += Atom("(?<$name>\\S+(?: \\S+)*?)", optional = false)
                    i = end + 1
                }
                else -> {
                    var end = i
                    while (end < source.length && source[end] !in " ([{") end++
                    atoms += Atom(Regex.escape(source.substring(i, end)), optional = false)
                    i = end
                }
            }
        }
        val sb = StringBuilder()
        atoms.forEach { atom ->
            if (atom.optional) sb.append("(?: ").append(atom.body).append(")?") else sb.append(' ').append(atom.body)
        }
        return CompiledPattern(source, Regex(sb.toString()), slots)
    }

    private fun phrase(text: String): String =
        text.trim().split(' ').filter { it.isNotEmpty() }.joinToString(" ") { Regex.escape(it) }
}
