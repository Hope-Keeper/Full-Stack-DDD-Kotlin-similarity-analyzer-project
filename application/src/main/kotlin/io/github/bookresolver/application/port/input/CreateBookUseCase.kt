package io.github.bookresolver.application.port.input

import io.github.bookresolver.application.port.input.command.WriteBookCommand
import io.github.bookresolver.domain.model.book.Book

public fun interface CreateBookUseCase {
    public fun create(command: WriteBookCommand): Book
}
