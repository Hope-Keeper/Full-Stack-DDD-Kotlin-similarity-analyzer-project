package io.github.bookresolver.adapters.rest.dto.suggestion

import io.github.bookresolver.domain.model.suggestion.Decision
import jakarta.validation.constraints.*

public data class ReviewRequest(public val decision: Decision)
