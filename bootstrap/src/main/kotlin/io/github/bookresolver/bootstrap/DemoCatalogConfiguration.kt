package io.github.bookresolver.bootstrap

import io.github.bookresolver.application.port.input.CreateBookUseCase
import io.github.bookresolver.application.port.input.ListSuggestionsUseCase
import io.github.bookresolver.application.port.input.ReviewSuggestionUseCase
import io.github.bookresolver.application.port.input.RunAnalysisUseCase
import io.github.bookresolver.application.port.input.SearchBooksUseCase
import io.github.bookresolver.application.port.input.command.WriteBookCommand
import io.github.bookresolver.domain.model.suggestion.Decision
import org.springframework.boot.ApplicationRunner
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
@ConditionalOnProperty(name = ["resolver.demo.enabled"], havingValue = "true")
public class DemoCatalogConfiguration {
    @Bean
    public fun demoCatalog(
        create: CreateBookUseCase,
        search: SearchBooksUseCase,
        analysis: RunAnalysisUseCase,
        suggestions: ListSuggestionsUseCase,
        review: ReviewSuggestionUseCase,
    ): ApplicationRunner = ApplicationRunner {
        if (search.search(null, 0, 1).isNotEmpty()) return@ApplicationRunner
        val catalog = listOf(
            Triple("The Clockwork Orchard", "Mira Vale", 2022),
            Triple("The Clockwork Orchrd", "Mira Vale", 2022),
            Triple("Maps of the Quiet Sea", "Rowan Finch", 2021),
            Triple("Maps of the Quiet Sea!", "Rowan Finch", 2021),
            Triple("The Art of Slow Living", "Elena Brooks", 2023),
            Triple("The Art of Slow Livng", "Elena Brooks", 2023),
            Triple("Letters from the Moon", "Oliver Hart", 2020),
            Triple("Letters From The Moon", "Oliver Hart", 2020),
            Triple("A Pocket Guide to Cloud Gardens", "Tessa Brook", 2023),
            Triple("The Last Bookshop on Willow Lane", "Clara West", 2024),
            Triple("The Last Bookshop on Willow Ln", "Clara West", 2024),
            Triple("Beneath the Paper Sky", "Noah Ellis", 2019),
            Triple("Beneath the Paper Skies", "Noah Ellis", 2020),
            Triple("An Atlas of Small Wonders", "Ada Mercer", 2024),
            Triple("Wildwood & Other Stories", "Luca Reed", 2021),
            Triple("Wildwood and Other Stories", "Luca Reed", 2021),
            Triple("The Geometry of Home", "Iris Bell", 2022),
            Triple("Where the River Remembers", "Samuel Ash", 2023),
        )
        val books = catalog.map { (title, author, year) -> create.create(WriteBookCommand(title, author, year)) }
        analysis.run()
        val candidates = suggestions.list(null, 0, 100)
        fun reviewPair(index: Int, first: Decision, second: Decision?) {
            val candidate = candidates.find {
                setOf(it.suggestion.firstBookId, it.suggestion.secondBookId) == setOf(books[index].id, books[index + 1].id)
            } ?: return
            review.review(candidate.suggestion.id, "demo:mira", first)
            second?.let { review.review(candidate.suggestion.id, "demo:jonah", it) }
        }
        reviewPair(2, Decision.APPROVE, Decision.APPROVE)
        reviewPair(11, Decision.REJECT, Decision.REJECT)
        reviewPair(4, Decision.APPROVE, Decision.REJECT)
        reviewPair(0, Decision.APPROVE, null)
    }
}
