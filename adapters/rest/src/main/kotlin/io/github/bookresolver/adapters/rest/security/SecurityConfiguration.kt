package io.github.bookresolver.adapters.rest.security

import javax.crypto.spec.SecretKeySpec
import org.springframework.web.cors.CorsConfiguration
import org.springframework.web.cors.CorsConfigurationSource
import org.springframework.web.cors.UrlBasedCorsConfigurationSource
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.HttpMethod
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.http.SessionCreationPolicy
import org.springframework.security.oauth2.core.*
import org.springframework.security.oauth2.jose.jws.MacAlgorithm
import org.springframework.security.oauth2.jwt.*
import org.springframework.security.web.SecurityFilterChain

@Configuration
public class SecurityConfiguration {
    @Bean
    public fun jwtDecoder(@Value("\${resolver.jwt.secret}") secret: String): JwtDecoder {
        require(secret.toByteArray().size >= 32) { "JWT_SECRET must contain at least 32 bytes" }
        val decoder = NimbusJwtDecoder.withSecretKey(SecretKeySpec(secret.toByteArray(), "HmacSHA256"))
            .macAlgorithm(MacAlgorithm.HS256).build()
        val claims = OAuth2TokenValidator<Jwt> { jwt ->
            if (!jwt.subject.isNullOrBlank() && jwt.audience?.contains("book-resolver") == true && jwt.expiresAt != null)
                OAuth2TokenValidatorResult.success()
            else OAuth2TokenValidatorResult.failure(OAuth2Error("invalid_token", "Required claims missing", null))
        }
        decoder.setJwtValidator(DelegatingOAuth2TokenValidator(JwtValidators.createDefaultWithIssuer("book-resolver-local"), claims))
        return decoder
    }

    @Bean
    public fun corsConfigurationSource(
        @Value("\${resolver.cors.allowed-origins}") origins: String,
    ): CorsConfigurationSource {
        val configuration = CorsConfiguration()
        configuration.allowedOrigins = origins.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        configuration.allowedMethods = listOf("GET", "POST", "PUT", "DELETE", "OPTIONS")
        configuration.allowedHeaders = listOf("Authorization", "Content-Type")
        configuration.exposedHeaders = listOf("Location")
        return UrlBasedCorsConfigurationSource().apply { registerCorsConfiguration("/api/**", configuration) }
    }

    @Bean
    public fun security(http: HttpSecurity): SecurityFilterChain =
        http.cors {}.csrf { it.disable() }
            .sessionManagement { it.sessionCreationPolicy(SessionCreationPolicy.STATELESS) }
            .authorizeHttpRequests {
                it.requestMatchers(HttpMethod.GET, "/", "/index.html", "/assets/**", "/favicon.svg").permitAll()
                it.requestMatchers(HttpMethod.POST, "/api/demo/sessions").permitAll()
                it.requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").permitAll()
                it.requestMatchers("/api/admin/**").hasAuthority("SCOPE_admin")
                it.requestMatchers(HttpMethod.GET, "/api/**").authenticated()
                it.requestMatchers(HttpMethod.POST, "/api/suggestions/*/reviews").hasAuthority("SCOPE_review")
                it.requestMatchers("/api/books/**").hasAuthority("SCOPE_catalog")
                it.anyRequest().authenticated()
            }
            .oauth2ResourceServer { it.jwt {} }
            .build()
}
