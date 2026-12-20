package io.github.bookresolver.application.port.input.result

import java.time.Instant

public data class DemoSessionResult(public val token: String, public val expiresAt: Instant)
