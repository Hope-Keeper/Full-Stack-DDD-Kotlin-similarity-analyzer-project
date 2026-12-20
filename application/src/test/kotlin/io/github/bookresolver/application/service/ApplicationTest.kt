package io.github.bookresolver.application.service

import io.github.bookresolver.application.port.exception.NotFoundException
import io.github.bookresolver.application.port.input.command.WriteBookCommand
import io.github.bookresolver.application.port.input.result.AnalysisResult
import io.github.bookresolver.application.port.output.BookRepository
import io.github.bookresolver.application.port.output.IdentifierGenerator
import io.github.bookresolver.application.port.output.SuggestionRepository
import io.github.bookresolver.domain.exception.ConflictException
import io.github.bookresolver.domain.model.book.Book
import io.github.bookresolver.domain.model.suggestion.Decision
import io.github.bookresolver.domain.model.suggestion.DuplicateSuggestion
import io.github.bookresolver.domain.model.suggestion.SuggestionStatus
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

public class ApplicationTest {
    private val clock = Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC)
    private val books = MemoryBooks()
    private val suggestions = MemorySuggestions()
    private var nextId = 0
    private val identifiers = IdentifierGenerator { "id-${++nextId}" }
    private val catalog = BookService(books, clock, identifiers)
    private val review = SuggestionService(suggestions, books, clock)
    private val analysis = AnalysisService(books, suggestions, clock, identifiers)

    private fun seed(): List<Book> = listOf(
        catalog.create(WriteBookCommand("The Clockwork Orchard", "Mira Vale")),
        catalog.create(WriteBookCommand("The Clockwork Orchrd", "Mira Vale")),
    )

    @Test public fun `injected identity and clock make use cases deterministic without infrastructure`() {
        val pair = seed()
        assertEquals(listOf("id-1", "id-2"), pair.map { it.id })
        assertTrue(pair.all { it.createdAt == clock.instant() })
        analysis.run()
        assertEquals("id-3", suggestions.values.values.single().id)
    }

    @Test public fun `repeated analysis is idempotent and approved links preserve records`() {
        val pair = seed()
        assertEquals(1, analysis.run().created)
        assertEquals(0, analysis.run().created)
        val id = suggestions.values.values.single().id
        review.review(id, "alice", Decision.APPROVE)
        review.review(id, "bob", Decision.APPROVE)
        assertEquals(listOf(pair[1].id), review.duplicates(pair[0].id).map { it.id })
        assertEquals(2, catalog.search(null, 0, 20).size)
        catalog.update(pair[0].id, WriteBookCommand("The Clockwork Orchard!", "Mira Vale"), 0)
        assertTrue(review.get(id).stale)
        assertTrue(review.duplicates(pair[1].id).isEmpty())
        assertEquals(1, analysis.run().created)
    }

    @Test public fun `stale and missing records and revision conflicts are explicit`() {
        val pair = seed()
        analysis.run()
        val id = suggestions.values.values.single().id
        catalog.delete(pair[0].id, 0)
        assertThrows(ConflictException::class.java) { review.review(id, "alice", Decision.APPROVE) }
        assertThrows(NotFoundException::class.java) { catalog.get(pair[0].id) }
        assertThrows(ConflictException::class.java) { catalog.update(pair[1].id, WriteBookCommand("x", "y"), 99) }
        assertThrows(IllegalArgumentException::class.java) { catalog.search(null, -1, 20) }
        assertEquals(0, analysis.run().created)
    }

    @Test public fun `analysis guard rejects overlap and releases after failures`() {
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val blocking = object : BookRepository by books {
            override fun active(limit: Int): List<Book> {
                entered.countDown()
                check(release.await(5, TimeUnit.SECONDS))
                throw IllegalStateException("simulated storage failure")
            }
        }
        val service = AnalysisService(blocking, suggestions, clock, identifiers)
        val executor = Executors.newSingleThreadExecutor()
        try {
            val first = executor.submit<AnalysisResult> { service.run() }
            assertTrue(entered.await(5, TimeUnit.SECONDS))
            assertThrows(ConflictException::class.java) { service.run() }
            release.countDown()
            assertThrows(java.util.concurrent.ExecutionException::class.java) { first.get(5, TimeUnit.SECONDS) }
            assertThrows(IllegalStateException::class.java) { service.run() }
        } finally { release.countDown(); executor.shutdownNow() }
    }

    @Test public fun `catalog cap fails instead of silently analyzing a subset`() {
        seed()
        catalog.create(WriteBookCommand("Cloud Gardens", "Tessa Brook"))
        assertThrows(ConflictException::class.java) { AnalysisService(books, suggestions, clock, identifiers, 2).run() }
    }
}

private class MemoryBooks : BookRepository {
    private val values = linkedMapOf<String, Book>()
    override fun find(id: String): Book? = values[id]?.takeUnless { it.deleted }
    override fun search(query: String?, page: Int, size: Int): List<Book> = values.values.filter { !it.deleted }
        .filter { query == null || it.title.contains(query) || it.author.contains(query) }.drop(page * size).take(size)
    override fun active(limit: Int): List<Book> = values.values.filter { !it.deleted }.take(limit)
    override fun insert(book: Book): Book = book.also { values[it.id] = it }
    override fun update(book: Book, expectedRevision: Long): Book {
        if (values[book.id]?.revision != expectedRevision) throw ConflictException("Revision conflict")
        values[book.id] = book
        return book
    }
}

private class MemorySuggestions : SuggestionRepository {
    val values = linkedMapOf<String, DuplicateSuggestion>()
    override fun find(id: String): DuplicateSuggestion? = values[id]
    override fun list(status: SuggestionStatus?, page: Int, size: Int): List<DuplicateSuggestion> =
        values.values.filter { status == null || it.status == status }.drop(page * size).take(size)
    override fun involving(bookId: String): List<DuplicateSuggestion> =
        values.values.filter { it.firstBookId == bookId || it.secondBookId == bookId }
    override fun insertIfAbsent(suggestion: DuplicateSuggestion): Boolean {
        if (values.values.any { it.firstBookId == suggestion.firstBookId && it.secondBookId == suggestion.secondBookId &&
            it.firstRevision == suggestion.firstRevision && it.secondRevision == suggestion.secondRevision }) return false
        values[suggestion.id] = suggestion
        return true
    }
    override fun save(suggestion: DuplicateSuggestion): DuplicateSuggestion = suggestion.also { values[it.id] = it }
}
