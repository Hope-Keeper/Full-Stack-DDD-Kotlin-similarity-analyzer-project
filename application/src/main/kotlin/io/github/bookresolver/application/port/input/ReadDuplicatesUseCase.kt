package io.github.bookresolver.application.port.input

import io.github.bookresolver.domain.model.book.Book

public fun interface ReadDuplicatesUseCase {
    public fun duplicates(bookId: String): List<Book>
}
