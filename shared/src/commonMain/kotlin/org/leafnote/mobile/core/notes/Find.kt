package org.leafnote.mobile.core

/** Ranges are UTF-16 offsets into the unmodified editor text, including Markdown markup. */
data class Match(val offset: Int, val before: String, val match: String, val after: String)

object NoteFind {
    const val LIMIT = 200

    fun results(body: String, term: String): List<Match> {
        if (term.isBlank() || term.length > 160) return emptyList()
        val hits = mutableListOf<Match>()
        var next = 0
        while (next < body.length && hits.size <= LIMIT) {
            val at = body.indexOf(term, next, ignoreCase = true)
            if (at < 0) break
            next = at + term.length
            val before =
                body
                    .substring((at - 30).coerceAtLeast(0), at)
                    .dropWhile { it.isLowSurrogate() }
                    .substringAfterLast('\n')
                    .trimStart()
            val after =
                body
                    .substring(next, (next + 48).coerceAtMost(body.length))
                    .dropLastWhile { it.isHighSurrogate() }
                    .substringBefore('\n')
                    .trimEnd()
            hits.add(Match(at, before, body.substring(at, next), after))
        }
        return hits
    }
}
