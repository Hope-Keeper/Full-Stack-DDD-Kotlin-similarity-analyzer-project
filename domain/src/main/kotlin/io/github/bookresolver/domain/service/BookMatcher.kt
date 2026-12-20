package io.github.bookresolver.domain.service

import io.github.bookresolver.domain.model.book.Book
import io.github.bookresolver.domain.model.suggestion.SimilarityScore
import java.text.Normalizer
import java.util.Locale

public object BookMatcher {
    public const val THRESHOLD: Double = SimilarityScore.THRESHOLD

    public fun normalize(value: String): String = Normalizer.normalize(value, Normalizer.Form.NFKD)
        .replace(Regex("\\p{M}+"), "").lowercase(Locale.ROOT)
        .replace('ي', 'ی').replace('ك', 'ک')
        .replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim()

    public fun score(first: Book, second: Book): Double {
        require(first.id != second.id) { "Cannot compare a book with itself" }
        return (similarity(first.title, second.title) + similarity(first.author, second.author)) / 2.0
    }

    public fun similarity(left: String, right: String): Double {
        val a = normalize(left).codePoints().toArray()
        val b = normalize(right).codePoints().toArray()
        if (a.isEmpty() || b.isEmpty()) return 0.0
        return 1.0 - distance(a, b).toDouble() / maxOf(a.size, b.size)
    }

    public fun distance(left: String, right: String): Int =
        distance(left.codePoints().toArray(), right.codePoints().toArray())

    private fun distance(a: IntArray, b: IntArray): Int {
        var previous = IntArray(b.size + 1) { it }
        for (i in a.indices) {
            val current = IntArray(b.size + 1)
            current[0] = i + 1
            for (j in b.indices) current[j + 1] = minOf(current[j] + 1, previous[j + 1] + 1,
                previous[j] + if (a[i] == b[j]) 0 else 1)
            previous = current
        }
        return previous[b.size]
    }
}
