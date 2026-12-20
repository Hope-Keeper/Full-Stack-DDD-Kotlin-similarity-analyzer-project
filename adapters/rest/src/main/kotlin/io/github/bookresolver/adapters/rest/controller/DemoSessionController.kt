package io.github.bookresolver.adapters.rest.controller

import io.github.bookresolver.adapters.rest.dto.demo.DemoSessionRequest
import io.github.bookresolver.adapters.rest.dto.demo.DemoSessionResponse
import io.github.bookresolver.adapters.rest.dto.demo.toCommand
import io.github.bookresolver.adapters.rest.dto.demo.toResponse
import io.github.bookresolver.application.port.input.CreateDemoSessionUseCase
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping("/api/demo/sessions")
@ConditionalOnProperty(name = ["resolver.demo.enabled"], havingValue = "true")
public class DemoSessionController(
    private val sessions: CreateDemoSessionUseCase,
) {
    @PostMapping
    public fun create(@RequestBody request: DemoSessionRequest): DemoSessionResponse =
        sessions.create(request.toCommand()).toResponse()
}
