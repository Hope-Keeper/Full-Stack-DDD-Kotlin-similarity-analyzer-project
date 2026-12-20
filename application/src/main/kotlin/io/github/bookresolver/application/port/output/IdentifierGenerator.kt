package io.github.bookresolver.application.port.output

public fun interface IdentifierGenerator {
    public fun next(): String
}
