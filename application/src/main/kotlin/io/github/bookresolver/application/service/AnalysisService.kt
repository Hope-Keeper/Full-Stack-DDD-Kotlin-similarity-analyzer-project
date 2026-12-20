package io.github.bookresolver.application.service

import io.github.bookresolver.application.port.input.RunAnalysisUseCase
import io.github.bookresolver.application.port.input.result.AnalysisResult
import io.github.bookresolver.application.port.output.BookRepository
import io.github.bookresolver.application.port.output.IdentifierGenerator
import io.github.bookresolver.application.port.output.SuggestionRepository
import io.github.bookresolver.domain.exception.ConflictException
import io.github.bookresolver.domain.model.suggestion.DuplicateSuggestion
import io.github.bookresolver.domain.model.suggestion.SimilarityScore
import io.github.bookresolver.domain.service.BookMatcher
import io.github.bookresolver.domain.service.BkTreeCandidateIndex
import java.time.Clock
import java.util.concurrent.atomic.AtomicBoolean

public class AnalysisService(
    private val books: BookRepository,
    private val suggestions: SuggestionRepository,
    private val clock: Clock,
    private val identifiers: IdentifierGenerator,
    private val maxBooks: Int = 1000,
) : RunAnalysisUseCase {
    private val running = AtomicBoolean(false)

    init { require(maxBooks in 2..10000) }

    override fun run(): AnalysisResult {
        if (!running.compareAndSet(false, true)) throw ConflictException("Analysis is already running")
        try {
            val snapshot = books.active(maxBooks + 1).sortedBy { it.id }
            if (snapshot.size > maxBooks) throw ConflictException("Catalog exceeds analysis limit of $maxBooks books")
            var compared = 0
            var created = 0
            val index = BkTreeCandidateIndex(snapshot)
            for (first in snapshot) for (second in index.candidates(first).filter { it.id > first.id }) {
                compared++
                val score = SimilarityScore(BookMatcher.score(first, second))
                if (score.qualifies() && suggestions.insertIfAbsent(DuplicateSuggestion.propose(
                    identifiers.next(), first, second, score, clock.instant()))) created++
            }
            return AnalysisResult(snapshot.size, compared, created)
        } finally {
            running.set(false)
        }
    }
}
