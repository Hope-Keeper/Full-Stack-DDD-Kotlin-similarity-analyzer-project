package io.github.bookresolver.adapters.mongodb.model.book

import java.time.Instant
import org.springframework.data.annotation.Id
import org.springframework.data.mongodb.core.index.TextIndexed
import org.springframework.data.mongodb.core.mapping.Document

@Document("books")
public class BookMongoDocument(
    @Id public var id: String = "",
    @TextIndexed public var title: String = "",
    @TextIndexed public var author: String = "",
    public var publicationYear: Int? = null,
    public var isbn: String? = null,
    public var createdAt: Instant = Instant.EPOCH,
    public var updatedAt: Instant = Instant.EPOCH,
    public var revision: Long = 0,
    public var deleted: Boolean = false,
)
