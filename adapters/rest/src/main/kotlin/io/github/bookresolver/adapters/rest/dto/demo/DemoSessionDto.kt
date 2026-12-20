package io.github.bookresolver.adapters.rest.dto.demo

public data class DemoSessionRequest(public val persona: String)
public data class DemoSessionResponse(public val token: String, public val expiresAt: String)
