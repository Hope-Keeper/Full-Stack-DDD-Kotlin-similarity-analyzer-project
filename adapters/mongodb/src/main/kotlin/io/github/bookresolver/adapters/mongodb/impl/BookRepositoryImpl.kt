package io.github.bookresolver.adapters.mongodb.impl

import io.github.bookresolver.adapters.mongodb.model.book.BookMongoDocument
import io.github.bookresolver.adapters.mongodb.model.book.toBook
import io.github.bookresolver.adapters.mongodb.model.book.toMongoDocument
import io.github.bookresolver.adapters.mongodb.model.suggestion.toMongoDocument
import io.github.bookresolver.application.port.output.BookRepository
import io.github.bookresolver.domain.exception.ConflictException
import io.github.bookresolver.domain.model.book.Book
import org.springframework.data.domain.Sort
import org.springframework.data.mongodb.core.FindAndModifyOptions
import org.springframework.data.mongodb.core.MongoTemplate
import org.springframework.data.mongodb.core.query.*
import org.springframework.stereotype.Repository

@Repository
public class BookRepositoryImpl(private val mongo: MongoTemplate) : BookRepository {
    override fun find(id: String): Book? =
        mongo.findOne(Query(Criteria.where("_id").`is`(id).and("deleted").ne(true)), BookMongoDocument::class.java)?.toBook()

    override fun search(query: String?, page: Int, size: Int): List<Book> {
        val q = Query(Criteria.where("deleted").ne(true))
        if (query != null) q.addCriteria(TextCriteria.forDefaultLanguage().matchingAny(query))
        q.with(Sort.by("title", "_id")).skip(page.toLong() * size).limit(size)
        return mongo.find(q, BookMongoDocument::class.java).map { it.toBook() }
    }

    override fun active(limit: Int): List<Book> =
        mongo.find(Query(Criteria.where("deleted").ne(true)).with(Sort.by("_id")).limit(limit),
            BookMongoDocument::class.java).map { it.toBook() }

    override fun insert(book: Book): Book = mongo.insert(book.toMongoDocument()).toBook()

    override fun update(book: Book, expectedRevision: Long): Book {
        val query = Query(Criteria.where("_id").`is`(book.id).and("deleted").ne(true)
            .and("revision").`is`(expectedRevision))
        val update = Update().set("title", book.title).set("author", book.author)
            .set("publicationYear", book.publicationYear).set("isbn", book.isbn)
            .set("updatedAt", book.updatedAt).set("revision", book.revision).set("deleted", book.deleted)
        return mongo.findAndModify(query, update, FindAndModifyOptions.options().returnNew(true),
            BookMongoDocument::class.java)?.toBook() ?: throw ConflictException("Book changed; reload and retry")
    }
}
