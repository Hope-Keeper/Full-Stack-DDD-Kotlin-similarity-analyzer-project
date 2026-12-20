package io.github.bookresolver.application.port.input

import io.github.bookresolver.domain.model.book.Book

public fun interface ReadBookUseCase {
    public fun get(id: String): Book
}
