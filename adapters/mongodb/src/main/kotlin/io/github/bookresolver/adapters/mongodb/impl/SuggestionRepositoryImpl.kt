package io.github.bookresolver.adapters.mongodb.impl

import io.github.bookresolver.adapters.mongodb.model.book.toMongoDocument
import io.github.bookresolver.adapters.mongodb.model.suggestion.SuggestionMongoDocument
import io.github.bookresolver.adapters.mongodb.model.suggestion.toMongoDocument
import io.github.bookresolver.adapters.mongodb.model.suggestion.toSuggestion
import io.github.bookresolver.application.port.output.SuggestionRepository
import io.github.bookresolver.domain.exception.ConflictException
import io.github.bookresolver.domain.model.suggestion.DuplicateSuggestion
import io.github.bookresolver.domain.model.suggestion.SuggestionStatus
import org.springframework.dao.DuplicateKeyException
import org.springframework.dao.OptimisticLockingFailureException
import org.springframework.data.domain.Sort
import org.springframework.data.mongodb.core.MongoTemplate
import org.springframework.data.mongodb.core.query.Criteria
import org.springframework.data.mongodb.core.query.Query
import org.springframework.stereotype.Repository

@Repository
public class SuggestionRepositoryImpl(private val mongo: MongoTemplate) : SuggestionRepository {
    override fun find(id: String): DuplicateSuggestion? =
        mongo.findById(id, SuggestionMongoDocument::class.java)?.toSuggestion()

    override fun list(status: SuggestionStatus?, page: Int, size: Int): List<DuplicateSuggestion> {
        val query = Query()
        if (status != null) query.addCriteria(Criteria.where("status").`is`(status.name))
        query.with(Sort.by("createdAt", "_id")).skip(page.toLong() * size).limit(size)
        return mongo.find(query, SuggestionMongoDocument::class.java).map { it.toSuggestion() }
    }

    override fun involving(bookId: String): List<DuplicateSuggestion> =
        mongo.find(Query(Criteria().orOperator(Criteria.where("firstBookId").`is`(bookId),
            Criteria.where("secondBookId").`is`(bookId)).and("status").`is`("DUPLICATE")),
            SuggestionMongoDocument::class.java).map { it.toSuggestion() }

    override fun insertIfAbsent(suggestion: DuplicateSuggestion): Boolean = try {
        mongo.insert(suggestion.toMongoDocument())
        true
    } catch (_: DuplicateKeyException) { false }

    override fun save(suggestion: DuplicateSuggestion): DuplicateSuggestion = try {
        mongo.save(suggestion.toMongoDocument()).toSuggestion()
    } catch (_: OptimisticLockingFailureException) {
        throw ConflictException("Another reviewer updated this suggestion; reload and retry")
    }
}
