package io.github.bookresolver.application.port.input

import io.github.bookresolver.application.port.input.result.SuggestionResult
import io.github.bookresolver.domain.model.suggestion.SuggestionStatus

public fun interface ListSuggestionsUseCase {
    public fun list(status: SuggestionStatus?, page: Int, size: Int): List<SuggestionResult>
}
