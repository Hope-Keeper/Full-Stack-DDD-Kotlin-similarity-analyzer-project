package io.github.bookresolver.application.port.input

import io.github.bookresolver.application.port.input.command.WriteBookCommand
import io.github.bookresolver.domain.model.book.Book

public fun interface UpdateBookUseCase {
    public fun update(id: String, command: WriteBookCommand, expectedRevision: Long): Book
}
