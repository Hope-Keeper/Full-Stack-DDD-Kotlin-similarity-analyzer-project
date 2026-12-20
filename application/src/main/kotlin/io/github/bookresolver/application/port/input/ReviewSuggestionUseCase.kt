package io.github.bookresolver.application.port.input

import io.github.bookresolver.application.port.input.result.SuggestionResult
import io.github.bookresolver.domain.model.suggestion.Decision

public fun interface ReviewSuggestionUseCase {
    public fun review(id: String, reviewer: String, decision: Decision): SuggestionResult
}
