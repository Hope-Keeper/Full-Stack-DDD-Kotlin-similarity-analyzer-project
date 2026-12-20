package io.github.bookresolver.bootstrap

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import com.nimbusds.jose.*
import com.nimbusds.jose.crypto.MACSigner
import com.nimbusds.jwt.*
import io.github.bookresolver.adapters.mongodb.model.book.BookMongoDocument
import io.github.bookresolver.adapters.mongodb.model.suggestion.SuggestionMongoDocument
import io.github.bookresolver.adapters.scheduler.analysis.AnalysisScheduler
import io.github.bookresolver.application.port.input.command.WriteBookCommand
import io.github.bookresolver.application.port.output.SuggestionRepository
import io.github.bookresolver.application.service.AnalysisService
import io.github.bookresolver.application.service.BookService
import io.github.bookresolver.domain.exception.ConflictException
import io.github.bookresolver.domain.model.suggestion.Decision
import io.github.bookresolver.domain.model.suggestion.DuplicateSuggestion
import java.time.Instant
import java.util.Date
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.data.mongodb.core.MongoTemplate
import org.springframework.data.mongodb.core.query.Query
import org.springframework.http.MediaType
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.*
import org.testcontainers.containers.MongoDBContainer
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers

@SpringBootTest(classes = [BookResolverApplication::class])
@AutoConfigureMockMvc
@Testcontainers
public class ApiIntegrationTest {
    @Autowired private lateinit var mvc: MockMvc
    @Autowired private lateinit var mapper: ObjectMapper
    @Autowired private lateinit var mongo: MongoTemplate
    @Autowired private lateinit var books: BookService
    @Autowired private lateinit var analysis: AnalysisService
    @Autowired private lateinit var suggestions: SuggestionRepository
    @Autowired private lateinit var scheduler: AnalysisScheduler

    @BeforeEach public fun reset() {
        mongo.remove(Query(), BookMongoDocument::class.java)
        mongo.remove(Query(), SuggestionMongoDocument::class.java)
    }

    private fun token(subject: String = "admin", scope: String = "catalog review admin",
        expires: Instant = Instant.now().plusSeconds(3600), secret: String = SECRET,
        audience: String? = "book-resolver"): String {
        val jwt = SignedJWT(JWSHeader(JWSAlgorithm.HS256), JWTClaimsSet.Builder().subject(subject)
            .issuer("book-resolver-local").audience(audience).expirationTime(Date.from(expires))
            .issueTime(Date.from(Instant.now())).claim("scope", scope).build())
        jwt.sign(MACSigner(secret))
        return "Bearer " + jwt.serialize()
    }

    private fun create(title: String = "The Clockwork Orchard", author: String = "Mira Vale"): JsonNode {
        val body = mapper.writeValueAsString(mapOf("title" to title, "author" to author))
        return mapper.readTree(mvc.perform(post("/api/books").header("Authorization", token())
            .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isCreated)
            .andExpect(header().exists("Location")).andReturn().response.contentAsString)
    }

    @Test public fun `real JWT signature expiry audience subject and scope are enforced`() {
        mvc.perform(post("/api/demo/sessions").contentType(MediaType.APPLICATION_JSON)
            .content("""{"persona":"alex"}""")).andExpect(status().isNotFound)
        mvc.perform(get("/api/books")).andExpect(status().isUnauthorized)
        mvc.perform(get("/api/books").header("Authorization", token(expires = Instant.now().minusSeconds(300))))
            .andExpect(status().isUnauthorized)
        mvc.perform(get("/api/books").header("Authorization", token(secret = "wrong-secret-that-is-at-least-32-bytes")))
            .andExpect(status().isUnauthorized)
        mvc.perform(get("/api/books").header("Authorization", token(audience = "other")))
            .andExpect(status().isUnauthorized)
        mvc.perform(get("/api/books").header("Authorization", token(audience = null)))
            .andExpect(status().isUnauthorized)
        mvc.perform(get("/api/books").header("Authorization", token(subject = " ")))
            .andExpect(status().isUnauthorized)
        mvc.perform(post("/api/admin/analysis").header("Authorization", token("alice", "review")))
            .andExpect(status().isForbidden)
        mvc.perform(get("/api/books").header("Authorization", token("alice", "review")))
            .andExpect(status().isOk)
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk)
    }

    @Test public fun `CRUD text search and errors work through HTTP`() {
        val book = create()
        val id = book["id"].asText()
        mvc.perform(get("/api/books").param("q", "Orchard").header("Authorization", token()))
            .andExpect(status().isOk).andExpect(jsonPath("$[0].id").value(id))
        mvc.perform(get("/api/books").param("q", "Mira").header("Authorization", token()))
            .andExpect(jsonPath("$[0].id").value(id))
        mvc.perform(get("/api/books/{id}", id).header("Authorization", token()))
            .andExpect(jsonPath("$.revision").value(0))
        mvc.perform(put("/api/books/{id}", id).header("Authorization", token()).contentType(MediaType.APPLICATION_JSON)
            .content("""{"title":"New Orchard","author":"Mira Vale","revision":null}"""))
            .andExpect(status().isBadRequest)
        mvc.perform(put("/api/books/{id}", id).header("Authorization", token()).contentType(MediaType.APPLICATION_JSON)
            .content("""{"title":"New Orchard","author":"Mira Vale"}"""))
            .andExpect(status().isBadRequest)
        mvc.perform(put("/api/books/{id}", id).header("Authorization", token()).contentType(MediaType.APPLICATION_JSON)
            .content("""{"title":"New Orchard","author":"Mira Vale","revision":0}"""))
            .andExpect(status().isOk).andExpect(jsonPath("$.revision").value(1))
        mvc.perform(put("/api/books/{id}", id).header("Authorization", token()).contentType(MediaType.APPLICATION_JSON)
            .content("""{"title":"New Orchard","author":"Mira Vale","revision":0}"""))
            .andExpect(status().isConflict)
        mvc.perform(post("/api/books").header("Authorization", token()).contentType(MediaType.APPLICATION_JSON).content("{"))
            .andExpect(status().isBadRequest).andExpect(jsonPath("$.status").value(400))
        mvc.perform(post("/api/books").header("Authorization", token()).contentType(MediaType.APPLICATION_JSON)
            .content("""{"title":" ","author":"Mira"}""")).andExpect(status().isBadRequest)
        mvc.perform(get("/api/books").param("size", "0").header("Authorization", token())).andExpect(status().isBadRequest)
        mvc.perform(delete("/api/books/{id}", id).param("revision", "1").header("Authorization", token()))
            .andExpect(status().isNoContent)
        mvc.perform(get("/api/books/{id}", id).header("Authorization", token())).andExpect(status().isNotFound)
        mvc.perform(get("/api/books").param("q", "Orchard").header("Authorization", token()))
            .andExpect(jsonPath("$.length()").value(0))
    }

    @Test public fun `analysis voting filters and duplicate relations complete the demo`() {
        val a = create()
        val b = create("The Clockwork Orchrd")
        mvc.perform(post("/api/admin/analysis").header("Authorization", token()))
            .andExpect(status().isOk).andExpect(jsonPath("$.created").value(1))
        mvc.perform(post("/api/admin/analysis").header("Authorization", token())).andExpect(jsonPath("$.created").value(0))
        val s = mapper.readTree(mvc.perform(get("/api/suggestions").param("status", "PENDING")
            .header("Authorization", token())).andExpect(status().isOk).andReturn().response.contentAsString)[0]
        val id = s["id"].asText()
        fun vote(who: String) = mvc.perform(post("/api/suggestions/{id}/reviews", id)
            .header("Authorization", token(who, "review")).contentType(MediaType.APPLICATION_JSON)
            .content("""{"decision":"APPROVE"}"""))
        vote("alice").andExpect(status().isOk).andExpect(jsonPath("$.status").value("PENDING"))
        vote("alice").andExpect(status().isConflict)
        vote("bob").andExpect(status().isOk).andExpect(jsonPath("$.status").value("DUPLICATE"))
        vote("charlie").andExpect(status().isConflict)
        mvc.perform(get("/api/suggestions").param("status", "PENDING").header("Authorization", token()))
            .andExpect(jsonPath("$.length()").value(0))
        mvc.perform(get("/api/books/{id}/duplicates", a["id"].asText()).header("Authorization", token()))
            .andExpect(jsonPath("$[0].id").value(b["id"].asText()))
        mvc.perform(get("/api/books").header("Authorization", token())).andExpect(jsonPath("$.length()").value(2))
        books.update(a["id"].asText(), WriteBookCommand("The Clockwork Orchard!", "Mira Vale"), 0)
        mvc.perform(get("/api/suggestions/{id}", id).header("Authorization", token())).andExpect(jsonPath("$.stale").value(true))
        mvc.perform(get("/api/books/{id}/duplicates", b["id"].asText()).header("Authorization", token()))
            .andExpect(jsonPath("$.length()").value(0))
    }

    @Test public fun `Mongo unique pair index optimistic review locking and scheduler are functional`() {
        create()
        create("The Clockwork Orchrd")
        scheduler.execute()
        val s = suggestions.list(null, 0, 20).single()
        assertFalse(suggestions.insertIfAbsent(DuplicateSuggestion.restore("another-id", s.firstBookId, s.secondBookId,
            s.firstRevision, s.secondRevision, s.score, s.createdAt)))
        val first = suggestions.find(s.id)!!
        val concurrent = suggestions.find(s.id)!!
        suggestions.save(first.review("alice", Decision.APPROVE, Instant.now()))
        assertThrows(ConflictException::class.java) {
            suggestions.save(concurrent.review("bob", Decision.APPROVE, Instant.now()))
        }
        assertEquals(1, suggestions.find(s.id)!!.reviews.size)
        val indexes = mongo.indexOps(SuggestionMongoDocument::class.java).indexInfo
        assertTrue(indexes.any { it.name == "unique_pair_revision" && it.isUnique })
        assertTrue(mongo.indexOps(BookMongoDocument::class.java).indexInfo.any { index -> index.indexFields.any { it.isText } })
        assertEquals(0, analysis.run().created)
    }

    public companion object {
        private const val SECRET = "integration-tests-only-secret-at-least-32-bytes"
        @Container @JvmStatic public val container: MongoDBContainer =
            MongoDBContainer(System.getenv("MONGODB_IMAGE") ?: "mongo:8.0")
        @DynamicPropertySource @JvmStatic public fun properties(registry: DynamicPropertyRegistry) {
            registry.add("spring.data.mongodb.uri") { container.replicaSetUrl }
            registry.add("resolver.jwt.secret") { SECRET }
            registry.add("resolver.analysis.delay-ms") { "86400000" }
        }
    }
}
