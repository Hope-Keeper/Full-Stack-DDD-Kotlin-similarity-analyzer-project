package io.github.bookresolver.adapters.rest.controller

import io.github.bookresolver.adapters.rest.dto.analysis.AnalysisResponse
import io.github.bookresolver.adapters.rest.dto.analysis.toResponse
import io.github.bookresolver.application.port.input.RunAnalysisUseCase
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping("/api/admin/analysis")
public class AnalysisController(private val analysis: RunAnalysisUseCase) {
    @PostMapping public fun run(): AnalysisResponse = analysis.run().toResponse()
}
