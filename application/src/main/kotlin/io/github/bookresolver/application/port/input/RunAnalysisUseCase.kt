package io.github.bookresolver.application.port.input

import io.github.bookresolver.application.port.input.result.AnalysisResult

public fun interface RunAnalysisUseCase {
    public fun run(): AnalysisResult
}
