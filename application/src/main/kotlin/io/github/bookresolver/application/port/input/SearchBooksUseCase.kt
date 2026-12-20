package io.github.bookresolver.application.port.input

import io.github.bookresolver.domain.model.book.Book

public fun interface SearchBooksUseCase {
    public fun search(query: String?, page: Int, size: Int): List<Book>
}
