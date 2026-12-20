package io.github.bookresolver.application.port.output

import io.github.bookresolver.domain.model.book.Book

public interface BookRepository {
    public fun find(id: String): Book?
    public fun search(query: String?, page: Int, size: Int): List<Book>
    public fun active(limit: Int): List<Book>
    public fun insert(book: Book): Book
    public fun update(book: Book, expectedRevision: Long): Book
}
