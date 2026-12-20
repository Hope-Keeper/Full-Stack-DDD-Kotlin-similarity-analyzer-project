package io.github.bookresolver.adapters.rest.dto.suggestion

import io.github.bookresolver.application.port.input.result.SuggestionResult
import io.github.bookresolver.domain.model.suggestion.Review

public fun SuggestionResult.toResponse(): SuggestionResponse = suggestion.let {
    SuggestionResponse(it.id, it.firstBookId, it.secondBookId, it.firstRevision, it.secondRevision,
        it.score, it.status, it.reviews.map(Review::toResponse), stale, it.createdAt)
}

public fun Review.toResponse(): ReviewResponse = ReviewResponse(reviewerId, decision, createdAt)
