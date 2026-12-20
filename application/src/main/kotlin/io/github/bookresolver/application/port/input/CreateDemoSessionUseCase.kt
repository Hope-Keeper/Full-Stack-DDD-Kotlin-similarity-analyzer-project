package io.github.bookresolver.application.port.input

import io.github.bookresolver.application.port.input.command.CreateDemoSessionCommand
import io.github.bookresolver.application.port.input.result.DemoSessionResult

public fun interface CreateDemoSessionUseCase {
    public fun create(command: CreateDemoSessionCommand): DemoSessionResult
}
