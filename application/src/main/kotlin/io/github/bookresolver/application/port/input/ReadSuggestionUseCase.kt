package io.github.bookresolver.application.port.input

import io.github.bookresolver.application.port.input.result.SuggestionResult

public fun interface ReadSuggestionUseCase {
    public fun get(id: String): SuggestionResult
}
