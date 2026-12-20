package io.github.bookresolver.adapters.rest.dto.demo

import io.github.bookresolver.application.port.input.command.CreateDemoSessionCommand
import io.github.bookresolver.application.port.input.result.DemoSessionResult

public fun DemoSessionRequest.toCommand(): CreateDemoSessionCommand = CreateDemoSessionCommand(persona)

public fun DemoSessionResult.toResponse(): DemoSessionResponse = DemoSessionResponse(token, expiresAt.toString())
