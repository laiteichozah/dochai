package com.dochai.domain.engine

import com.dochai.domain.data.LocaleData

/** Chooses which phrasing variant to use. Phrasing varies; facts never do. */
fun interface VariantPicker {
    fun pick(size: Int, key: String): Int
}

/** Rotates through variants so the same reply is not repeated back-to-back. Deterministic for tests. */
class RotatingVariantPicker : VariantPicker {
    private val last = HashMap<String, Int>()

    override fun pick(size: Int, key: String): Int {
        if (size <= 1) return 0
        val next = ((last[key] ?: -1) + 1) % size
        last[key] = next
        return next
    }
}

/** Renders response templates from the active locale's data file. */
class ResponseComposer(private val locale: LocaleData, private val picker: VariantPicker) {

    /** Template [key] of [intentId] (falling back to the shared `common` table), with `{name}` placeholders filled. */
    fun render(intentId: String?, key: String, args: Map<String, String> = emptyMap()): String {
        val variants = variants(intentId, key)
            ?: error("No response template '$key' for intent '$intentId' in locale '${locale.locale}'")
        val template = variants[picker.pick(variants.size, "${intentId.orEmpty()}.$key")]
        return fill(template, args)
    }

    /** Short spoken form, when the locale provides `<key>.spoken`; otherwise the visual text. */
    fun renderSpoken(intentId: String?, key: String, args: Map<String, String>, fallback: String): String {
        val variants = variants(intentId, "$key.spoken") ?: return fallback
        return fill(variants.first(), args)
    }

    fun has(intentId: String?, key: String): Boolean = variants(intentId, key) != null

    private fun variants(intentId: String?, key: String): List<String>? =
        intentId?.let { locale.intents[it]?.responses?.get(key) } ?: locale.common[key]

    private fun fill(template: String, args: Map<String, String>): String {
        var out = template
        args.forEach { (k, v) -> out = out.replace("{$k}", v) }
        require(!PLACEHOLDER.containsMatchIn(out)) { "Unfilled placeholder in '$out'" }
        return out
    }

    private companion object {
        val PLACEHOLDER = Regex("\\{[a-z_]+\\}")
    }
}
