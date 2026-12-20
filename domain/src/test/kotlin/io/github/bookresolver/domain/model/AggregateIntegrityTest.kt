package io.github.bookresolver.domain.model

import io.github.bookresolver.domain.exception.ConflictException
import io.github.bookresolver.domain.model.book.Book
import io.github.bookresolver.domain.model.book.BookRevision
import io.github.bookresolver.domain.model.suggestion.Decision
import io.github.bookresolver.domain.model.suggestion.DuplicateSuggestion
import io.github.bookresolver.domain.model.suggestion.Review
import io.github.bookresolver.domain.model.suggestion.SimilarityScore
import io.github.bookresolver.domain.model.suggestion.SuggestionPair
import io.github.bookresolver.domain.model.suggestion.SuggestionStatus
import java.time.Instant
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

public class AggregateIntegrityTest {
    private val now = Instant.parse("2026-01-01T00:00:00Z")
    private fun book(id: String): Book = Book.create(id, "Orchard", "Mira Vale", null, null, now)
    private fun suggestion(): DuplicateSuggestion =
        DuplicateSuggestion.propose("pair", book("a"), book("b"), SimilarityScore(0.95), now)

    @Test public fun `revision references require the actual book identity`() {
        val suggestion = suggestion()
        assertTrue(suggestion.appliesTo(book("a"), book("b")))
        assertFalse(suggestion.appliesTo(book("c"), book("d")))
        assertFalse(suggestion.appliesTo(book("b"), book("a")))
        assertFalse(suggestion.appliesTo(book("a"), null))
    }

    @Test public fun `canonical pair retains the revision belonging to each book`() {
        val a = book("a").revise("Orchard revised", "Mira Vale", null, null, now.plusSeconds(1))
        val b = book("b")
        val pair = SuggestionPair.between(b, a)
        assertEquals(SuggestionPair.between(a, b), pair)
        assertEquals(BookRevision("a", 1), pair.first)
        assertEquals(BookRevision("b", 0), pair.second)
        assertThrows(IllegalArgumentException::class.java) { SuggestionPair.between(a, a) }
        assertThrows(IllegalArgumentException::class.java) { BookRevision("", 0) }
        assertThrows(IllegalArgumentException::class.java) { BookRevision("a", -1) }
    }

    @Test public fun `removed books have no mutation or resurrection operation`() {
        val original = book("a")
        val removed = original.delete(now.plusSeconds(1))
        assertFalse(original.deleted)
        assertEquals(0, original.revision)
        assertTrue(removed.deleted)
        assertEquals(1, removed.revision)
        assertThrows(ConflictException::class.java) { removed.revise("New", "Writer", null, null, now.plusSeconds(2)) }
        assertThrows(ConflictException::class.java) { removed.delete(now.plusSeconds(2)) }
        assertFalse(Book::class.java.methods.any { it.name == "copy" })
    }

    @Test public fun `book changes cannot move history backwards`() {
        val revised = book("a").revise("Orchard II", "Mira Vale", null, null, now.plusSeconds(10))
        assertThrows(IllegalArgumentException::class.java) { revised.delete(now) }
        assertThrows(IllegalArgumentException::class.java) { revised.revise("Orchard", "Mira", null, null, now) }
        val restored = Book.restore(revised.id, revised.title, revised.author, revised.publicationYear,
            revised.isbn, revised.createdAt, revised.updatedAt, revised.revision, revised.deleted)
        assertEquals(revised.revision, restored.revision)
        assertEquals(revised.updatedAt, restored.updatedAt)
    }

    @Test public fun `new suggestions require qualifying scores and active distinct books`() {
        assertTrue(SimilarityScore(0.85).qualifies())
        assertFalse(SimilarityScore(0.849).qualifies())
        for (invalid in listOf(Double.NaN, Double.POSITIVE_INFINITY, -0.1, 1.1)) {
            assertThrows(IllegalArgumentException::class.java) { SimilarityScore(invalid) }
        }
        assertThrows(IllegalArgumentException::class.java) {
            DuplicateSuggestion.propose("s", book("a"), book("b"), SimilarityScore(0.84), now)
        }
        assertThrows(IllegalArgumentException::class.java) {
            DuplicateSuggestion.propose("s", book("a").delete(now), book("b"), SimilarityScore(0.95), now)
        }
    }

    @Test public fun `review history cannot be mutated through the exposed collection`() {
        val source = mutableListOf(Review("one", Decision.APPROVE, now), Review("two", Decision.APPROVE, now))
        val restored = DuplicateSuggestion.restore("s", "a", "b", 0, 0, 0.95, now, source, 1)
        source.clear()
        assertEquals(2, restored.reviews.size)
        assertThrows(UnsupportedOperationException::class.java) { (restored.reviews as MutableList<Review>).clear() }
        assertEquals(SuggestionStatus.DUPLICATE, restored.status)
        assertThrows(ConflictException::class.java) { restored.review("third", Decision.REJECT, now) }
    }

    @Test public fun `rehydration rejects votes after a final decision`() {
        val invalid = listOf(Review("one", Decision.APPROVE, now), Review("two", Decision.APPROVE, now),
            Review("three", Decision.REJECT, now))
        assertThrows(IllegalArgumentException::class.java) {
            DuplicateSuggestion.restore("s", "a", "b", 0, 0, 0.95, now, invalid)
        }
        val valid = listOf(invalid[0], invalid[2], invalid[1])
        assertEquals(SuggestionStatus.DUPLICATE,
            DuplicateSuggestion.restore("s", "a", "b", 0, 0, 0.95, now, valid).status)
    }

    @Test public fun `rehydration rejects invalid identities versions and chronological history`() {
        assertThrows(IllegalArgumentException::class.java) { DuplicateSuggestion.restore("", "a", "b", 0, 0, 0.9, now) }
        assertThrows(IllegalArgumentException::class.java) { DuplicateSuggestion.restore("s", "a", "b", -1, 0, 0.9, now) }
        assertThrows(IllegalArgumentException::class.java) { DuplicateSuggestion.restore("s", "a", "b", 0, 0, 0.9, now, version = -1) }
        assertThrows(IllegalArgumentException::class.java) { suggestion().review("one", Decision.APPROVE, now.minusSeconds(1)) }
        val reviewed = suggestion().review("one", Decision.APPROVE, now.plusSeconds(10))
        assertThrows(IllegalArgumentException::class.java) { reviewed.review("two", Decision.REJECT, now.plusSeconds(1)) }
    }
}
