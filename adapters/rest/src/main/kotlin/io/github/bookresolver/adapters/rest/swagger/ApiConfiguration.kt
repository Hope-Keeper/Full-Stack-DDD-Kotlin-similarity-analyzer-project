package io.github.bookresolver.adapters.rest.swagger

import io.github.bookresolver.domain.model.book.Book
import io.github.bookresolver.domain.model.suggestion.Review
import io.swagger.v3.oas.models.*
import io.swagger.v3.oas.models.info.Info
import io.swagger.v3.oas.models.security.*
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
public class ApiConfiguration {
    @Bean public fun openApi(): OpenAPI = OpenAPI()
        .info(Info().title("Book Duplicate Resolver").version("1.0")
            .description("Review likely duplicate catalog records without merging or deleting them."))
        .components(Components().addSecuritySchemes("bearer", SecurityScheme().type(SecurityScheme.Type.HTTP)
            .scheme("bearer").bearerFormat("JWT")))
        .addSecurityItem(SecurityRequirement().addList("bearer"))
}
