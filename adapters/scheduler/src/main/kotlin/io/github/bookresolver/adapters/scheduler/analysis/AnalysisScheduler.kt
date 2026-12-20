package io.github.bookresolver.adapters.scheduler.analysis

import io.github.bookresolver.application.port.input.RunAnalysisUseCase
import org.slf4j.LoggerFactory
import org.springframework.scheduling.annotation.Scheduled

public class AnalysisScheduler(private val analysis: RunAnalysisUseCase) {
    private val logger = LoggerFactory.getLogger(javaClass)

    @Scheduled(fixedDelayString = "\${resolver.analysis.delay-ms}", initialDelayString = "\${resolver.analysis.delay-ms}")
    public fun execute() {
        try {
            logger.info("Duplicate analysis completed: {}", analysis.run())
        } catch (exception: Exception) {
            logger.warn("Duplicate analysis failed: {}", exception.message)
        }
    }
}
