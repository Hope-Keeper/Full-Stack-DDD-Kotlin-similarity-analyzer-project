package io.github.bookresolver.application.port.input.command

public data class WriteBookCommand(public val title: String, public val author: String,
    public val publicationYear: Int? = null, public val isbn: String? = null)
