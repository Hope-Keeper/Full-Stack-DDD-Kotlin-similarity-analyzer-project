package io.github.bookresolver.domain.model

import io.github.bookresolver.domain.exception.ConflictException
import io.github.bookresolver.domain.model.book.Book
import io.github.bookresolver.domain.model.suggestion.Decision
import io.github.bookresolver.domain.model.suggestion.DuplicateSuggestion
import io.github.bookresolver.domain.model.suggestion.SuggestionStatus
import io.github.bookresolver.domain.service.BookMatcher
import java.time.Instant
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

public class DomainTest {
    private val now = Instant.parse("2026-01-01T00:00:00Z")
    private fun book(id: String, title: String = "The Clockwork Orchard", author: String = "Mira Vale"): Book =
        Book.create(id, title, author, null, null, now)
    private fun suggestion(): DuplicateSuggestion = DuplicateSuggestion.restore("s", "a", "b", 0, 0, 0.95, now)

    @Test public fun `normalization handles accents punctuation whitespace and Persian variants`() {
        assertEquals("cafe orchard", BookMatcher.normalize("  CAFÉ—Orchard!  "))
        assertEquals("کتاب ی", BookMatcher.normalize("كتاب ي"))
        assertEquals(1.0, BookMatcher.similarity("Mira Vale", "MIRA  VALE!"))
        assertEquals(0.0, BookMatcher.similarity("!!!", "..."))
        assertEquals(4.0 / 7.0, BookMatcher.similarity("kitten", "sitting"), 0.000001)
    }

    @Test public fun `matching is symmetric catches typos and rejects unrelated books`() {
        val a = book("a")
        val b = book("b", "The Clockwork Orchrd")
        val c = book("c", "Ocean Navigation", "Rowan Finch")
        assertTrue(BookMatcher.score(a, b) >= BookMatcher.THRESHOLD)
        assertEquals(BookMatcher.score(a, b), BookMatcher.score(b, a))
        assertTrue(BookMatcher.score(a, c) < BookMatcher.THRESHOLD)
        assertThrows(IllegalArgumentException::class.java) { BookMatcher.score(a, a) }
        assertThrows(IllegalArgumentException::class.java) { DuplicateSuggestion.restore("x", "a", "a", 0, 0, 1.0, now) }
    }

    @Test public fun `two independent approvals finalize a duplicate`() {
        val once = suggestion().review("one", Decision.APPROVE, now)
        assertEquals(SuggestionStatus.PENDING, once.status)
        assertThrows(ConflictException::class.java) { once.review("one", Decision.REJECT, now) }
        val twice = once.review("two", Decision.APPROVE, now)
        assertEquals(SuggestionStatus.DUPLICATE, twice.status)
        assertThrows(ConflictException::class.java) { twice.review("three", Decision.REJECT, now) }
        assertTrue(suggestion().reviews.isEmpty())
    }

    @Test public fun `split votes remain pending until a third reviewer breaks tie`() {
        val split = suggestion().review("one", Decision.REJECT, now).review("two", Decision.APPROVE, now)
        assertEquals(SuggestionStatus.PENDING, split.status)
        assertEquals(SuggestionStatus.NOT_DUPLICATE, split.review("three", Decision.REJECT, now).status)
    }

    @Test public fun `book revisions and deletions invalidate old suggestions`() {
        val a = book("a")
        val b = book("b")
        assertTrue(suggestion().appliesTo(a, b))
        assertFalse(suggestion().appliesTo(a.revise("Other title", a.author, null, null, now), b))
        assertFalse(suggestion().appliesTo(a.delete(now), b))
        assertFalse(suggestion().appliesTo(null, b))
        assertThrows(IllegalArgumentException::class.java) { book("x", " ") }
    }
}
