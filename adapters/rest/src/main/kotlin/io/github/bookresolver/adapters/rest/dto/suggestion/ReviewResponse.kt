package io.github.bookresolver.adapters.rest.dto.suggestion

import io.github.bookresolver.domain.model.suggestion.Decision
import java.time.Instant

public data class ReviewResponse(
    public val reviewerId: String,
    public val decision: Decision,
    public val createdAt: Instant,
)
