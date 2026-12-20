package io.github.bookresolver.application.service

import io.github.bookresolver.application.port.input.CreateDemoSessionUseCase
import io.github.bookresolver.application.port.input.command.CreateDemoSessionCommand
import io.github.bookresolver.application.port.input.result.DemoSessionResult
import io.github.bookresolver.application.port.output.DemoSessionTokenIssuer
import java.time.Clock

public class DemoSessionService(
    private val tokens: DemoSessionTokenIssuer,
    private val clock: Clock,
) : CreateDemoSessionUseCase {
    public override fun create(command: CreateDemoSessionCommand): DemoSessionResult {
        require(command.persona in PERSONAS) { "Unknown demo reviewer" }
        val now = clock.instant()
        val expiresAt = now.plusSeconds(SESSION_SECONDS)
        return DemoSessionResult(tokens.issue("demo:${command.persona}", now, expiresAt), expiresAt)
    }

    private companion object {
        private val PERSONAS = setOf("alex", "mira", "jonah")
        private const val SESSION_SECONDS = 3600L
    }
}
