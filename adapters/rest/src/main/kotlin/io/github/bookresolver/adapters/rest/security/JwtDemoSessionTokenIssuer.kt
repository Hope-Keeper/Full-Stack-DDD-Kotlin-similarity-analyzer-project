package io.github.bookresolver.adapters.rest.security

import com.nimbusds.jose.jwk.source.ImmutableSecret
import com.nimbusds.jose.proc.SecurityContext
import io.github.bookresolver.application.port.output.DemoSessionTokenIssuer
import java.time.Instant
import org.springframework.security.oauth2.jose.jws.MacAlgorithm
import org.springframework.security.oauth2.jwt.JwtClaimsSet
import org.springframework.security.oauth2.jwt.JwtEncoder
import org.springframework.security.oauth2.jwt.JwtEncoderParameters
import org.springframework.security.oauth2.jwt.JwsHeader
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder

public class JwtDemoSessionTokenIssuer(secret: String) : DemoSessionTokenIssuer {
    private val encoder: JwtEncoder = NimbusJwtEncoder(ImmutableSecret<SecurityContext>(secret.toByteArray()))

    public override fun issue(reviewerId: String, issuedAt: Instant, expiresAt: Instant): String {
        val claims = JwtClaimsSet.builder()
            .issuer("book-resolver-local")
            .audience(listOf("book-resolver"))
            .subject(reviewerId)
            .issuedAt(issuedAt)
            .expiresAt(expiresAt)
            .claim("scope", "catalog review admin")
            .build()
        val header = JwsHeader.with(MacAlgorithm.HS256).build()
        return encoder.encode(JwtEncoderParameters.from(header, claims)).tokenValue
    }
}
