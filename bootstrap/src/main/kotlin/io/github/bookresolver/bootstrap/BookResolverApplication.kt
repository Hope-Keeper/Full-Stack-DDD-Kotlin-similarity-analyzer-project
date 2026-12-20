package io.github.bookresolver.bootstrap

import io.github.bookresolver.application.port.output.BookRepository
import io.github.bookresolver.application.port.output.IdentifierGenerator
import io.github.bookresolver.application.port.output.SuggestionRepository
import io.github.bookresolver.application.service.AnalysisService
import io.github.bookresolver.application.service.BookService
import io.github.bookresolver.application.service.SuggestionService
import java.time.Clock
import java.util.UUID
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication
import org.springframework.context.annotation.Bean

@SpringBootApplication(scanBasePackages = ["io.github.bookresolver"])
public class BookResolverApplication {
    @Bean public fun clock(): Clock = Clock.systemUTC()
    @Bean public fun identifiers(): IdentifierGenerator = IdentifierGenerator { UUID.randomUUID().toString() }
    @Bean public fun books(repository: BookRepository, clock: Clock, identifiers: IdentifierGenerator): BookService =
        BookService(repository, clock, identifiers)
    @Bean public fun suggestions(repository: SuggestionRepository, books: BookRepository, clock: Clock): SuggestionService =
        SuggestionService(repository, books, clock)
    @Bean public fun analysis(books: BookRepository, suggestions: SuggestionRepository, clock: Clock, identifiers: IdentifierGenerator,
        @Value("\${resolver.analysis.max-books}") maxBooks: Int): AnalysisService =
        AnalysisService(books, suggestions, clock, identifiers, maxBooks)
}

public fun main(args: Array<String>) { runApplication<BookResolverApplication>(*args) }
