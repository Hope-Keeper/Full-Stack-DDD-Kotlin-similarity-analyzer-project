package io.github.bookresolver.bootstrap

import io.github.bookresolver.adapters.rest.security.JwtDemoSessionTokenIssuer
import io.github.bookresolver.application.port.input.CreateDemoSessionUseCase
import io.github.bookresolver.application.port.output.DemoSessionTokenIssuer
import io.github.bookresolver.application.service.DemoSessionService
import java.time.Clock
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
@ConditionalOnProperty(name = ["resolver.demo.enabled"], havingValue = "true")
public class DemoSessionConfiguration {
    @Bean
    public fun demoSessionTokenIssuer(@Value("\${resolver.jwt.secret}") secret: String): DemoSessionTokenIssuer =
        JwtDemoSessionTokenIssuer(secret)

    @Bean
    public fun demoSessions(tokens: DemoSessionTokenIssuer, clock: Clock): CreateDemoSessionUseCase =
        DemoSessionService(tokens, clock)
}
