package io.github.bookresolver.application.port.input.result

import io.github.bookresolver.domain.model.suggestion.DuplicateSuggestion

public data class SuggestionResult(public val suggestion: DuplicateSuggestion, public val stale: Boolean)
