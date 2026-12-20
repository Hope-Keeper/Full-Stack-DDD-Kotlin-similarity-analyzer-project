package io.github.bookresolver.domain.model.book

public data class BookRevision(public val bookId: String, public val revision: Long) {
    init {
        require(bookId.isNotBlank()) { "Book identity is required" }
        require(revision >= 0) { "Book revision cannot be negative" }
    }

    public fun matches(book: Book?): Boolean =
        book != null && !book.deleted && book.id == bookId && book.revision == revision
}
