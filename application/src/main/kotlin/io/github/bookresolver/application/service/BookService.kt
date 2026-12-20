package io.github.bookresolver.application.service

import io.github.bookresolver.application.port.exception.NotFoundException
import io.github.bookresolver.application.port.input.CreateBookUseCase
import io.github.bookresolver.application.port.input.DeleteBookUseCase
import io.github.bookresolver.application.port.input.ReadBookUseCase
import io.github.bookresolver.application.port.input.SearchBooksUseCase
import io.github.bookresolver.application.port.input.UpdateBookUseCase
import io.github.bookresolver.application.port.input.command.WriteBookCommand
import io.github.bookresolver.application.port.output.BookRepository
import io.github.bookresolver.application.port.output.IdentifierGenerator
import io.github.bookresolver.domain.exception.ConflictException
import io.github.bookresolver.domain.model.book.Book
import java.time.Clock

public class BookService(private val books: BookRepository, private val clock: Clock,
    private val identifiers: IdentifierGenerator) : CreateBookUseCase, ReadBookUseCase, SearchBooksUseCase, UpdateBookUseCase, DeleteBookUseCase {
    override fun create(command: WriteBookCommand): Book {
        val now = clock.instant()
        return books.insert(Book.create(identifiers.next(), command.title, command.author,
            command.publicationYear, command.isbn, now))
    }

    override fun get(id: String): Book = books.find(id)?.takeUnless { it.deleted }
        ?: throw NotFoundException("Book not found")

    override fun search(query: String?, page: Int, size: Int): List<Book> {
        validatePage(page, size)
        require(query == null || query.length <= 200) { "Query is too long" }
        return books.search(query?.takeIf { it.isNotBlank() }, page, size)
    }

    override fun update(id: String, command: WriteBookCommand, expectedRevision: Long): Book {
        val book = get(id)
        if (book.revision != expectedRevision) throw ConflictException("Book changed; reload before editing")
        return books.update(book.revise(command.title, command.author, command.publicationYear, command.isbn,
            clock.instant()), expectedRevision)
    }

    override fun delete(id: String, expectedRevision: Long) {
        val book = get(id)
        if (book.revision != expectedRevision) throw ConflictException("Book changed; reload before deleting")
        books.update(book.delete(clock.instant()), expectedRevision)
    }
}
