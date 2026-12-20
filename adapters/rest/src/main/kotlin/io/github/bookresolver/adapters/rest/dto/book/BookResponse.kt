package io.github.bookresolver.adapters.rest.dto.book

import java.time.Instant

public data class BookResponse(public val id: String, public val title: String, public val author: String,
    public val publicationYear: Int?, public val isbn: String?, public val revision: Long,
    public val createdAt: Instant, public val updatedAt: Instant)
