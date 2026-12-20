package io.github.bookresolver.adapters.mongodb.model.book

import io.github.bookresolver.domain.model.book.Book

public fun BookMongoDocument.toBook(): Book =
    Book.restore(id, title, author, publicationYear, isbn, createdAt, updatedAt, revision, deleted)

public fun Book.toMongoDocument(): BookMongoDocument =
    BookMongoDocument(id, title, author, publicationYear, isbn, createdAt, updatedAt, revision, deleted)
