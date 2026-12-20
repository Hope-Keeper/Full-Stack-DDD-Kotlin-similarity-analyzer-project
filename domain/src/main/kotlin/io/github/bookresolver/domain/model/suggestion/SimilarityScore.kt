package io.github.bookresolver.domain.model.suggestion

public data class SimilarityScore(public val value: Double) {
    init { require(value.isFinite() && value in 0.0..1.0) { "Similarity must be between zero and one" } }

    public fun qualifies(): Boolean = value >= THRESHOLD

    public companion object {
        public const val THRESHOLD: Double = 0.85
    }
}
