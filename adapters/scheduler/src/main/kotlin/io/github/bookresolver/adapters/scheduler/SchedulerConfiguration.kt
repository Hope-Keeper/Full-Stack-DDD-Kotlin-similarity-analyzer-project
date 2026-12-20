package io.github.bookresolver.adapters.scheduler

import io.github.bookresolver.adapters.scheduler.analysis.AnalysisScheduler
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.Import
import org.springframework.scheduling.annotation.EnableScheduling

@Configuration
@EnableScheduling
@ConditionalOnProperty(name = ["resolver.analysis.enabled"], havingValue = "true", matchIfMissing = true)
@Import(AnalysisScheduler::class)
public class SchedulerConfiguration
