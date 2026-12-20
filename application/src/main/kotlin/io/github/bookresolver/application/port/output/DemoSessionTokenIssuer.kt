package io.github.bookresolver.application.port.output

import java.time.Instant

public fun interface DemoSessionTokenIssuer {
    public fun issue(reviewerId: String, issuedAt: Instant, expiresAt: Instant): String
}
