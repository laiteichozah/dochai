package com.dochai.testing

/** One line of the utterance corpus. */
data class CorpusEntry(
    val utterance: String,
    /** Intent id the utterance must resolve to, or null when it must NOT run any intent. */
    val expectedIntent: String?,
    val expectedSlots: Map<String, String>,
    /** Soft: may also resolve to a clarification offering that intent, but must never run a different one. */
    val soft: Boolean = false,
)

object Corpus {
    fun load(resource: String): List<CorpusEntry> {
        val stream = Corpus::class.java.classLoader.getResourceAsStream(resource)
            ?: error("Missing corpus resource $resource")
        return stream.bufferedReader(Charsets.UTF_8).readLines()
            .filter { it.isNotBlank() && !it.startsWith("#") }
            .map { line ->
                val (utterance, expect) = line.split('\t').also { require(it.size == 2) { "Bad corpus line: $line" } }
                if (expect.startsWith("soft:")) {
                    CorpusEntry(utterance, expect.removePrefix("soft:"), emptyMap(), soft = true)
                } else if (expect == "nonrun") {
                    CorpusEntry(utterance, null, emptyMap())
                } else {
                    val parts = expect.removePrefix("run:").split(':')
                    CorpusEntry(utterance, parts.first(), parts.drop(1).associate { it.substringBefore('=') to it.substringAfter('=') })
                }
            }
    }
}
