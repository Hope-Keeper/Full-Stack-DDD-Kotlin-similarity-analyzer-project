package io.github.bookresolver.domain.service

import io.github.bookresolver.domain.model.book.Book
import java.time.Instant
import kotlin.random.Random
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

public class BkTreeCandidateIndexTest {
    private fun book(id: String, title: String, author: String = "Mira Vale"): Book =
        Book.create(id, title, author, null, null, Instant.EPOCH)

    @Test public fun `candidate pruning preserves all exhaustive matches including unequal lengths`() {
        val random = Random(42)
        val books = (0..100).map { i ->
            val title = buildString { repeat(random.nextInt(1, 60)) { append("abc def"[random.nextInt(7)]) } }
            book("a$i", title)
        } + listOf(book("x", "abcdefghij"), book("y", "abcdefghijklmn"),
            book("u", "CAFÉ!"), book("v", "cafe"), book("w", "كتاب"))
        val index = BkTreeCandidateIndex(books)
        for (first in books) {
            val expected = books.filter { it.id != first.id && BookMatcher.score(first, it) >= BookMatcher.THRESHOLD }.map { it.id }.toSet()
            val actual = index.candidates(first).filter { BookMatcher.score(first, it) >= BookMatcher.THRESHOLD }.map { it.id }.toSet()
            assertEquals(expected, actual, first.title)
            assertFalse(index.candidates(first).any { it.id == first.id })
        }
    }

    @Test public fun `identical titles retain every record and unrelated branches are pruned`() {
        val books = listOf(book("a", "Orchard"), book("b", "Orchard"), book("c", "ZZZZZZZ"))
        assertEquals(listOf("b"), BkTreeCandidateIndex(books).candidates(books[0]).map { it.id })
        assertTrue(BkTreeCandidateIndex(emptyList()).candidates(books[0]).isEmpty())
        assertEquals(3, BookMatcher.distance("kitten", "sitting"))
        assertEquals(1, BookMatcher.distance("😀a", "😀b"))
    }
}
