package io.github.bookresolver.application.service

import io.github.bookresolver.application.port.input.command.CreateDemoSessionCommand
import io.github.bookresolver.application.port.output.DemoSessionTokenIssuer
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

public class DemoSessionServiceTest {
    private val now = Instant.parse("2026-01-01T00:00:00Z")
    private val clock = Clock.fixed(now, ZoneOffset.UTC)
    private val issued = mutableListOf<Triple<String, Instant, Instant>>()
    private val issuer = DemoSessionTokenIssuer { reviewer, start, end ->
        issued.add(Triple(reviewer, start, end))
        "opaque-session-token"
    }

    @Test
    public fun `each demo persona receives its own identity and a one hour session`() {
        val service = DemoSessionService(issuer, clock)
        for (persona in listOf("alex", "mira", "jonah")) {
            val session = service.create(CreateDemoSessionCommand(persona))
            assertEquals("opaque-session-token", session.token)
            assertEquals(now.plusSeconds(3600), session.expiresAt)
            assertEquals(Triple("demo:$persona", now, now.plusSeconds(3600)), issued.last())
        }
        assertEquals(3, issued.size)
    }

    @Test
    public fun `unknown personas are rejected before a token is issued`() {
        val service = DemoSessionService(issuer, clock)
        for (persona in listOf("", "admin", "Alex", " alex", "demo:alex")) {
            val error = assertThrows(IllegalArgumentException::class.java) {
                service.create(CreateDemoSessionCommand(persona))
            }
            assertEquals("Unknown demo reviewer", error.message)
        }
        assertTrue(issued.isEmpty())
    }

    @Test
    public fun `failed token issuance does not return a session`() {
        val service = DemoSessionService(DemoSessionTokenIssuer { _, _, _ ->
            throw IllegalStateException("Issuer unavailable")
        }, clock)
        val error = assertThrows(IllegalStateException::class.java) {
            service.create(CreateDemoSessionCommand("alex"))
        }
        assertEquals("Issuer unavailable", error.message)
    }
}
