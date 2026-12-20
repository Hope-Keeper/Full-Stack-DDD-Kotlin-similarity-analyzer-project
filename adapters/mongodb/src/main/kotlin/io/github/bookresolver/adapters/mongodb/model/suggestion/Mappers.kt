package io.github.bookresolver.adapters.mongodb.model.suggestion

import io.github.bookresolver.domain.model.suggestion.Decision
import io.github.bookresolver.domain.model.suggestion.DuplicateSuggestion
import io.github.bookresolver.domain.model.suggestion.Review

public fun SuggestionMongoDocument.toSuggestion(): DuplicateSuggestion =
    DuplicateSuggestion.restore(id, firstBookId, secondBookId, firstRevision, secondRevision, score, createdAt,
        reviews.map { Review(it.reviewerId, Decision.valueOf(it.decision), it.createdAt) }, version)

public fun DuplicateSuggestion.toMongoDocument(): SuggestionMongoDocument =
    SuggestionMongoDocument(id, firstBookId, secondBookId, firstRevision, secondRevision, score, createdAt,
        status.name, reviews.map { ReviewMongoDocument(it.reviewerId, it.decision.name, it.createdAt) }, version)
