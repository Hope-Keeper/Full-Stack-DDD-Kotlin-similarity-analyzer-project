package io.github.bookresolver.domain.model.book

import java.time.Instant
import io.github.bookresolver.domain.exception.ConflictException

public class Book private constructor(
    public val id: String,
    public val title: String,
    public val author: String,
    public val publicationYear: Int?,
    public val isbn: String?,
    public val createdAt: Instant,
    public val updatedAt: Instant,
    public val revision: Long = 0,
    public val deleted: Boolean = false,
) {
    init {
        require(id.isNotBlank())
        require(title.isNotBlank() && title.length <= 200) { "Title must contain 1–200 characters" }
        require(author.isNotBlank() && author.length <= 200) { "Author must contain 1–200 characters" }
        require(publicationYear == null || publicationYear in 1..9999) { "Year must be between 1 and 9999" }
        require(isbn == null || isbn.matches(Regex("[0-9Xx -]{10,20}"))) { "ISBN must contain 10–20 digits, X, spaces or hyphens" }
        require(!updatedAt.isBefore(createdAt))
        require(revision >= 0)
    }

    public fun revise(title: String, author: String, year: Int?, isbn: String?, now: Instant): Book {
        requireActive()
        require(!now.isBefore(updatedAt)) { "A revision cannot precede the last change" }
        return Book(id, title.trim(), author.trim(), year, isbn, createdAt, now, Math.addExact(revision, 1), false)
    }

    public fun delete(now: Instant): Book {
        requireActive()
        require(!now.isBefore(updatedAt)) { "Deletion cannot precede the last change" }
        return Book(id, title, author, publicationYear, isbn, createdAt, now, Math.addExact(revision, 1), true)
    }

    private fun requireActive() {
        if (deleted) throw ConflictException("A removed book cannot be changed")
    }

    public companion object {
        public fun create(id: String, title: String, author: String, year: Int?, isbn: String?, now: Instant): Book =
            Book(id, title.trim(), author.trim(), year, isbn, now, now)

        public fun restore(id: String, title: String, author: String, year: Int?, isbn: String?,
            createdAt: Instant, updatedAt: Instant, revision: Long, deleted: Boolean): Book =
            Book(id, title, author, year, isbn, createdAt, updatedAt, revision, deleted)
    }
}
