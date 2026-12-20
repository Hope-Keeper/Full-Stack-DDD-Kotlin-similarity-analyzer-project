package io.github.bookresolver.adapters.rest.controller

import io.github.bookresolver.adapters.rest.dto.suggestion.ReviewRequest
import io.github.bookresolver.adapters.rest.dto.suggestion.SuggestionResponse
import io.github.bookresolver.adapters.rest.dto.suggestion.toResponse
import io.github.bookresolver.application.port.input.ListSuggestionsUseCase
import io.github.bookresolver.application.port.input.ReadSuggestionUseCase
import io.github.bookresolver.application.port.input.ReviewSuggestionUseCase
import io.github.bookresolver.domain.model.suggestion.SuggestionStatus
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping("/api/suggestions")
public class SuggestionController(private val readSuggestion: ReadSuggestionUseCase,
    private val listSuggestions: ListSuggestionsUseCase,
    private val reviewSuggestion: ReviewSuggestionUseCase) {
    @GetMapping
    public fun list(@RequestParam(required = false) status: SuggestionStatus?,
        @RequestParam(defaultValue = "0") page: Int, @RequestParam(defaultValue = "20") size: Int): List<SuggestionResponse> =
        listSuggestions.list(status, page, size).map { it.toResponse() }

    @GetMapping("/{id}") public fun get(@PathVariable id: String): SuggestionResponse = readSuggestion.get(id).toResponse()

    @PostMapping("/{id}/reviews")
    public fun review(@PathVariable id: String, @RequestBody request: ReviewRequest,
        @AuthenticationPrincipal jwt: Jwt): SuggestionResponse =
        reviewSuggestion.review(id, jwt.subject, request.decision).toResponse()
}
