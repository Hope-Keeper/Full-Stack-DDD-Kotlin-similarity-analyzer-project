package io.github.bookresolver.bootstrap

import com.fasterxml.jackson.databind.ObjectMapper
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.http.MediaType
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.*
import org.testcontainers.containers.MongoDBContainer
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers

@SpringBootTest(classes = [BookResolverApplication::class], properties = ["resolver.demo.enabled=true"])
@AutoConfigureMockMvc
@Testcontainers
public class PublicDemoIntegrationTest {
    @Autowired private lateinit var mvc: MockMvc
    @Autowired private lateinit var mapper: ObjectMapper

    private fun token(persona: String): String {
        val response = mvc.perform(post("/api/demo/sessions").contentType(MediaType.APPLICATION_JSON)
            .content("""{"persona":"$persona"}""")).andExpect(status().isOk).andReturn().response.contentAsString
        return "Bearer " + mapper.readTree(response)["token"].asText()
    }

    @Test public fun `public demo seeds a shared catalog and supports real signed review sessions`() {
        val alex = token("alex")
        val mira = token("mira")
        val books = mvc.perform(get("/api/books").header("Authorization", alex))
            .andExpect(status().isOk).andReturn().response.contentAsString
        assertEquals(18, mapper.readTree(books).size())
        val candidates = mapper.readTree(mvc.perform(get("/api/suggestions").param("status", "PENDING")
            .header("Authorization", alex)).andReturn().response.contentAsString)
        val candidate = candidates.first { it["reviews"].size() == 0 }
        val id = candidate["id"].asText()
        mvc.perform(post("/api/suggestions/{id}/reviews", id).header("Authorization", alex)
            .contentType(MediaType.APPLICATION_JSON).content("""{"decision":"APPROVE"}"""))
            .andExpect(status().isOk).andExpect(jsonPath("$.reviews[0].reviewerId").value("demo:alex"))
        mvc.perform(post("/api/suggestions/{id}/reviews", id).header("Authorization", mira)
            .contentType(MediaType.APPLICATION_JSON).content("""{"decision":"APPROVE"}"""))
            .andExpect(status().isOk).andExpect(jsonPath("$.status").value("DUPLICATE"))
        mvc.perform(get("/api/books/{id}/duplicates", candidate["firstBookId"].asText()).header("Authorization", token("jonah")))
            .andExpect(status().isOk).andExpect(jsonPath("$[0].id").value(candidate["secondBookId"].asText()))
        mvc.perform(post("/api/demo/sessions").contentType(MediaType.APPLICATION_JSON)
            .content("""{"persona":"arbitrary-admin"}""")).andExpect(status().isBadRequest)
    }

    @Test public fun `only explicitly allowed browser origins receive CORS permission`() {
        mvc.perform(options("/api/books").header("Origin", "http://localhost:5173")
            .header("Access-Control-Request-Method", "POST").header("Access-Control-Request-Headers", "authorization,content-type"))
            .andExpect(status().isOk).andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"))
        mvc.perform(options("/api/books").header("Origin", "https://unlisted.example")
            .header("Access-Control-Request-Method", "POST"))
            .andExpect(status().isForbidden)
    }

    public companion object {
        @Container @JvmStatic public val container: MongoDBContainer =
            MongoDBContainer(System.getenv("MONGODB_IMAGE") ?: "mongo:8.0")
        @DynamicPropertySource @JvmStatic public fun properties(registry: DynamicPropertyRegistry) {
            registry.add("spring.data.mongodb.uri") { container.replicaSetUrl }
            registry.add("resolver.jwt.secret") { "public-demo-tests-only-secret-at-least-32-bytes" }
            registry.add("resolver.analysis.delay-ms") { "86400000" }
        }
    }
}
