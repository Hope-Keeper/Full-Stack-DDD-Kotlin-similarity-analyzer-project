package io.github.bookresolver.application.service

import io.github.bookresolver.application.port.exception.NotFoundException
import io.github.bookresolver.application.port.input.ListSuggestionsUseCase
import io.github.bookresolver.application.port.input.ReadDuplicatesUseCase
import io.github.bookresolver.application.port.input.ReadSuggestionUseCase
import io.github.bookresolver.application.port.input.ReviewSuggestionUseCase
import io.github.bookresolver.application.port.input.result.SuggestionResult
import io.github.bookresolver.application.port.output.BookRepository
import io.github.bookresolver.application.port.output.SuggestionRepository
import io.github.bookresolver.domain.exception.ConflictException
import io.github.bookresolver.domain.model.book.Book
import io.github.bookresolver.domain.model.suggestion.Decision
import io.github.bookresolver.domain.model.suggestion.DuplicateSuggestion
import io.github.bookresolver.domain.model.suggestion.SuggestionStatus
import java.time.Clock

public class SuggestionService(
    private val suggestions: SuggestionRepository,
    private val books: BookRepository,
    private val clock: Clock,
) : ReadSuggestionUseCase, ListSuggestionsUseCase, ReviewSuggestionUseCase, ReadDuplicatesUseCase {
    private fun current(s: DuplicateSuggestion): Boolean = s.appliesTo(books.find(s.firstBookId), books.find(s.secondBookId))

    override fun get(id: String): SuggestionResult {
        val s = suggestions.find(id) ?: throw NotFoundException("Suggestion not found")
        return SuggestionResult(s, !current(s))
    }

    override fun list(status: SuggestionStatus?, page: Int, size: Int): List<SuggestionResult> {
        validatePage(page, size)
        return suggestions.list(status, page, size).map { SuggestionResult(it, !current(it)) }
    }

    override fun review(id: String, reviewer: String, decision: Decision): SuggestionResult {
        val result = get(id)
        if (result.stale) throw ConflictException("Book data changed; wait for a new analysis")
        val saved = suggestions.save(result.suggestion.review(reviewer, decision, clock.instant()))
        return SuggestionResult(saved, !current(saved))
    }

    override fun duplicates(bookId: String): List<Book> {
        val book = books.find(bookId)?.takeUnless { it.deleted } ?: throw NotFoundException("Book not found")
        return suggestions.involving(book.id).filter { it.status == SuggestionStatus.DUPLICATE && current(it) }
            .mapNotNull { books.find(if (it.firstBookId == bookId) it.secondBookId else it.firstBookId) }
            .distinctBy { it.id }
    }
}
