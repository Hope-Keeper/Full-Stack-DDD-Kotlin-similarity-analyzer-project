package io.github.bookresolver.adapters.rest.dto.suggestion

import io.github.bookresolver.domain.model.suggestion.SuggestionStatus
import java.time.Instant

public data class SuggestionResponse(public val id: String, public val firstBookId: String,
    public val secondBookId: String, public val firstRevision: Long, public val secondRevision: Long,
    public val score: Double, public val status: SuggestionStatus, public val reviews: List<ReviewResponse>,
    public val stale: Boolean, public val createdAt: Instant)
