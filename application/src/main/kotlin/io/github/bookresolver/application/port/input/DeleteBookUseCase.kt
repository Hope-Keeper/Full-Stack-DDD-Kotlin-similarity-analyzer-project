package io.github.bookresolver.application.port.input

public fun interface DeleteBookUseCase {
    public fun delete(id: String, expectedRevision: Long)
}
