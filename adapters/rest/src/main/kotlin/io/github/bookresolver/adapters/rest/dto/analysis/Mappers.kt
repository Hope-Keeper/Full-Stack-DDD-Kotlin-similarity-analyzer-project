package io.github.bookresolver.adapters.rest.dto.analysis

import io.github.bookresolver.application.port.input.result.AnalysisResult

public fun AnalysisResult.toResponse(): AnalysisResponse = AnalysisResponse(books, compared, created)
