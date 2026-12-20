package io.github.bookresolver.adapters.rest.dto.book

import jakarta.validation.constraints.*

public data class UpdateBookRequest(
    @field:NotBlank @field:Size(max = 200) public val title: String,
    @field:NotBlank @field:Size(max = 200) public val author: String,
    @field:Min(1) @field:Max(9999) public val publicationYear: Int? = null,
    @field:Pattern(regexp = "[0-9Xx -]{10,20}") public val isbn: String? = null,
    @field:PositiveOrZero public val revision: Long,
)
