package io.github.bookresolver.adapters.mongodb.model.suggestion

import java.time.Instant

public class ReviewMongoDocument(
    public var reviewerId: String = "",
    public var decision: String = "",
    public var createdAt: Instant = Instant.EPOCH,
)
