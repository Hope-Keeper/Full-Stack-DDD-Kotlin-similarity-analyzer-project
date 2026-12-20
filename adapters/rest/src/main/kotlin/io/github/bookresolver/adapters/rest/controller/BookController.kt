package io.github.bookresolver.adapters.rest.controller

import io.github.bookresolver.adapters.rest.dto.book.BookResponse
import io.github.bookresolver.adapters.rest.dto.book.UpdateBookRequest
import io.github.bookresolver.adapters.rest.dto.book.WriteBookRequest
import io.github.bookresolver.adapters.rest.dto.book.toCommand
import io.github.bookresolver.adapters.rest.dto.book.toResponse
import io.github.bookresolver.application.port.input.CreateBookUseCase
import io.github.bookresolver.application.port.input.DeleteBookUseCase
import io.github.bookresolver.application.port.input.ReadBookUseCase
import io.github.bookresolver.application.port.input.ReadDuplicatesUseCase
import io.github.bookresolver.application.port.input.SearchBooksUseCase
import io.github.bookresolver.application.port.input.UpdateBookUseCase
import jakarta.validation.Valid
import java.net.URI
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping("/api/books")
public class BookController(private val createBook: CreateBookUseCase,
    private val readBook: ReadBookUseCase,
    private val searchBooks: SearchBooksUseCase,
    private val updateBook: UpdateBookUseCase,
    private val deleteBook: DeleteBookUseCase,
    private val readDuplicates: ReadDuplicatesUseCase) {
    @PostMapping
    public fun create(@Valid @RequestBody request: WriteBookRequest): ResponseEntity<BookResponse> =
        createBook.create(request.toCommand()).let { ResponseEntity.created(URI.create("/api/books/${it.id}")).body(it.toResponse()) }

    @GetMapping
    public fun list(@RequestParam(required = false) q: String?, @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "20") size: Int): List<BookResponse> = searchBooks.search(q, page, size).map { it.toResponse() }

    @GetMapping("/{id}") public fun get(@PathVariable id: String): BookResponse = readBook.get(id).toResponse()

    @PutMapping("/{id}")
    public fun update(@PathVariable id: String, @Valid @RequestBody request: UpdateBookRequest): BookResponse =
        updateBook.update(id, request.toCommand(), request.revision).toResponse()

    @DeleteMapping("/{id}")
    public fun delete(@PathVariable id: String, @RequestParam revision: Long): ResponseEntity<Void> {
        require(revision >= 0) { "Revision must be non-negative" }
        deleteBook.delete(id, revision)
        return ResponseEntity.noContent().build()
    }

    @GetMapping("/{id}/duplicates")
    public fun duplicates(@PathVariable id: String): List<BookResponse> = readDuplicates.duplicates(id).map { it.toResponse() }
}
