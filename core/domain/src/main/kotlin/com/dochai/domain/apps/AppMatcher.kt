package com.dochai.domain.apps

import com.dochai.domain.text.Normalizer
import com.dochai.domain.text.StringSimilarity

data class AppMatch(val app: AppEntry, val score: Double)

sealed interface AppResolution {
    data class Single(val app: AppEntry, val score: Double) : AppResolution
    data class Ambiguous(val candidates: List<AppMatch>) : AppResolution
    data class NotFound(val suggestions: List<AppMatch>) : AppResolution
}

/**
 * Fuzzy app-name matching: exact, alias, prefix/partial, then typo-tolerant.
 * Several close candidates are never guessed between (Section 11.3).
 */
class AppMatcher(private val normalizer: Normalizer) {

    fun resolve(query: String, apps: List<AppEntry>): AppResolution {
        val q = normalizer.normalize(query).let { if (it.isEmpty) query.lowercase().trim() else it.text }
        if (q.isEmpty() || apps.isEmpty()) return AppResolution.NotFound(emptyList())
        val matches = apps.map { AppMatch(it, score(q, it)) }
            .filter { it.score >= SUGGEST_FLOOR }
            .sortedWith(compareByDescending<AppMatch> { it.score }.thenBy { it.app.label.length }.thenBy { it.app.label })
        val strong = matches.filter { it.score >= CLARIFY_FLOOR }
        val top = strong.firstOrNull() ?: return AppResolution.NotFound(matches.take(3))
        val second = strong.getOrNull(1)
        return when {
            top.score >= EXECUTE_FLOOR && (second == null || top.score - second.score >= MARGIN) ->
                AppResolution.Single(top.app, top.score)
            else -> AppResolution.Ambiguous(strong.take(4))
        }
    }

    internal fun score(query: String, app: AppEntry): Double {
        val names = listOf(app.label) + app.aliases
        return names.maxOf { scoreName(query, it) }
    }

    private fun scoreName(query: String, name: String): Double {
        val n = normalizer.normalize(name).text.ifEmpty { name.lowercase() }
        if (query == n) return 1.0
        val qTokens = query.split(' ')
        val nTokens = n.split(' ')
        // Collapsed forms match "you tube" with "youtube" and "wi fi" with "wifi".
        if (query.replace(" ", "") == n.replace(" ", "")) return 0.97
        // Query is the leading words of the name ("camera" for "camera lite") or a prefix of a word ("cam").
        if (nTokens.size >= qTokens.size && nTokens.take(qTokens.size) == qTokens) return 0.9
        if (qTokens.size == 1 && nTokens.any { it.startsWith(query) } && query.length >= 3) return 0.88
        if (qTokens.size == 1 && n.replace(" ", "").startsWith(query) && query.length >= 3) return 0.88
        // Every query word appears somewhere in the name.
        if (qTokens.all { qt -> nTokens.any { it == qt } }) return 0.8
        // Typo tolerance on the whole name and on single-word names.
        val whole = StringSimilarity.tokenSimilarity(query.replace(" ", ""), n.replace(" ", ""))
        if (whole > 0.0) return 0.55 + 0.4 * whole
        val jw = StringSimilarity.jaroWinkler(query, n)
        return if (jw >= 0.92) 0.5 + 0.4 * jw - 0.06 else 0.0
    }

    companion object {
        const val EXECUTE_FLOOR = 0.85
        const val CLARIFY_FLOOR = 0.6
        const val SUGGEST_FLOOR = 0.45
        const val MARGIN = 0.07
    }
}
