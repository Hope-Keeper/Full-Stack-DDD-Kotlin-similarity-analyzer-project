package io.github.bookresolver.domain.model.suggestion

import io.github.bookresolver.domain.exception.ConflictException
import io.github.bookresolver.domain.model.book.Book
import io.github.bookresolver.domain.model.book.BookRevision
import java.time.Instant

public class DuplicateSuggestion private constructor(
    public val id: String,
    public val pair: SuggestionPair,
    public val similarity: SimilarityScore,
    public val createdAt: Instant,
    reviews: List<Review> = emptyList(),
    public val version: Long? = null,
) {
    public val firstBookId: String get() = pair.first.bookId
    public val secondBookId: String get() = pair.second.bookId
    public val firstRevision: Long get() = pair.first.revision
    public val secondRevision: Long get() = pair.second.revision
    public val score: Double get() = similarity.value
    public val reviews: List<Review> = java.util.List.copyOf(reviews)
    public val status: SuggestionStatus
        get() = when {
            reviews.count { it.decision == Decision.APPROVE } >= 2 -> SuggestionStatus.DUPLICATE
            reviews.count { it.decision == Decision.REJECT } >= 2 -> SuggestionStatus.NOT_DUPLICATE
            else -> SuggestionStatus.PENDING
        }

    init {
        require(id.isNotBlank()) { "Suggestion identity is required" }
        require(version == null || version >= 0) { "Version cannot be negative" }
        require(reviews.map { it.reviewerId }.distinct().size == reviews.size)
        require(reviews.size <= 3)
        reviews.forEachIndexed { index, review ->
            val earlier = reviews.take(index)
            require(earlier.count { it.decision == Decision.APPROVE } < 2 &&
                earlier.count { it.decision == Decision.REJECT } < 2) { "Review history continues after finalization" }
            require(!review.createdAt.isBefore(earlier.lastOrNull()?.createdAt ?: createdAt)) {
                "Reviews must follow suggestion creation and previous reviews"
            }
        }
    }

    public fun review(reviewer: String, decision: Decision, now: Instant): DuplicateSuggestion {
        if (status != SuggestionStatus.PENDING) throw ConflictException("Suggestion is already final")
        if (reviews.any { it.reviewerId == reviewer }) throw ConflictException("Reviewer has already voted")
        return DuplicateSuggestion(id, pair, similarity, createdAt, reviews + Review(reviewer, decision, now), version)
    }

    public fun appliesTo(first: Book?, second: Book?): Boolean =
        pair.appliesTo(first, second)

    public companion object {
        public fun propose(id: String, first: Book, second: Book, score: SimilarityScore, now: Instant): DuplicateSuggestion {
            require(!first.deleted && !second.deleted) { "Cannot propose removed books" }
            require(score.qualifies()) { "Similarity is below the review threshold" }
            return DuplicateSuggestion(id, SuggestionPair.between(first, second), score, now)
        }

        public fun restore(id: String, firstBookId: String, secondBookId: String, firstRevision: Long,
            secondRevision: Long, score: Double, createdAt: Instant, reviews: List<Review> = emptyList(),
            version: Long? = null): DuplicateSuggestion =
            DuplicateSuggestion(id, SuggestionPair(BookRevision(firstBookId, firstRevision),
                BookRevision(secondBookId, secondRevision)), SimilarityScore(score), createdAt, reviews, version)
    }
}
