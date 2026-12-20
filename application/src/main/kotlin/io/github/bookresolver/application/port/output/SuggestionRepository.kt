package io.github.bookresolver.application.port.output

import io.github.bookresolver.domain.model.suggestion.DuplicateSuggestion
import io.github.bookresolver.domain.model.suggestion.SuggestionStatus

public interface SuggestionRepository {
    public fun find(id: String): DuplicateSuggestion?
    public fun list(status: SuggestionStatus?, page: Int, size: Int): List<DuplicateSuggestion>
    public fun involving(bookId: String): List<DuplicateSuggestion>
    public fun insertIfAbsent(suggestion: DuplicateSuggestion): Boolean
    public fun save(suggestion: DuplicateSuggestion): DuplicateSuggestion
}
