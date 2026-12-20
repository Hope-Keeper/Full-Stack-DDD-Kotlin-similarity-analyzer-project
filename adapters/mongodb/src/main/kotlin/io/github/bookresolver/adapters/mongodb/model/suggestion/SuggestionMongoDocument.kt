package io.github.bookresolver.adapters.mongodb.model.suggestion

import java.time.Instant
import org.springframework.data.annotation.Id
import org.springframework.data.annotation.Version
import org.springframework.data.mongodb.core.index.CompoundIndex
import org.springframework.data.mongodb.core.mapping.Document

@Document("suggestions")
@CompoundIndex(name = "unique_pair_revision", def = "{'firstBookId':1,'secondBookId':1,'firstRevision':1,'secondRevision':1}", unique = true)
@CompoundIndex(name = "status_created", def = "{'status':1,'createdAt':1,'_id':1}")
@CompoundIndex(name = "first_status", def = "{'firstBookId':1,'status':1}")
@CompoundIndex(name = "second_status", def = "{'secondBookId':1,'status':1}")
public class SuggestionMongoDocument(
    @Id public var id: String = "",
    public var firstBookId: String = "",
    public var secondBookId: String = "",
    public var firstRevision: Long = 0,
    public var secondRevision: Long = 0,
    public var score: Double = 0.0,
    public var createdAt: Instant = Instant.EPOCH,
    public var status: String = "PENDING",
    public var reviews: List<ReviewMongoDocument> = emptyList(),
    @Version public var version: Long? = null,
)
