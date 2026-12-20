package io.github.bookresolver.domain.model.suggestion

import java.time.Instant

public data class Review(public val reviewerId: String, public val decision: Decision, public val createdAt: Instant) {
    init { require(reviewerId.isNotBlank()) }
}
