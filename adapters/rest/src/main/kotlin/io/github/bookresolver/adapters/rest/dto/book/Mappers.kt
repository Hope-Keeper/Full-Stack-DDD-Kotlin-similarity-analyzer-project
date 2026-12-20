package io.github.bookresolver.adapters.rest.dto.book

import io.github.bookresolver.application.port.input.command.WriteBookCommand
import io.github.bookresolver.domain.model.book.Book

public fun WriteBookRequest.toCommand(): WriteBookCommand = WriteBookCommand(title, author, publicationYear, isbn)


public fun UpdateBookRequest.toCommand(): WriteBookCommand = WriteBookCommand(title, author, publicationYear, isbn)


public fun Book.toResponse(): BookResponse = BookResponse(id, title, author, publicationYear, isbn, revision, createdAt, updatedAt)
