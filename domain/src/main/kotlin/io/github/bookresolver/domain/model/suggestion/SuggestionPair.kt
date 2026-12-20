package io.github.bookresolver.domain.model.suggestion

import io.github.bookresolver.domain.model.book.Book
import io.github.bookresolver.domain.model.book.BookRevision

public data class SuggestionPair(public val first: BookRevision, public val second: BookRevision) {
    init { require(first.bookId < second.bookId) { "A suggestion needs two distinct, sorted book IDs" } }

    public fun appliesTo(firstBook: Book?, secondBook: Book?): Boolean =
        first.matches(firstBook) && second.matches(secondBook)

    public companion object {
        public fun between(first: Book, second: Book): SuggestionPair {
            val ordered = listOf(first, second).sortedBy { it.id }
            return SuggestionPair(BookRevision(ordered[0].id, ordered[0].revision),
                BookRevision(ordered[1].id, ordered[1].revision))
        }
    }
}
