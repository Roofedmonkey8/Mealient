package gq.kirmanak.mealient.datasource.api

import com.google.common.truth.Truth.assertThat
import gq.kirmanak.mealient.datasource.FakeProvider
import gq.kirmanak.mealient.datasource.NetworkError
import gq.kirmanak.mealient.datasource.ServerUrlProvider
import gq.kirmanak.mealient.datasource.impl.MealieServiceKtor
import gq.kirmanak.mealient.datasource.models.RecipeQuery
import gq.kirmanak.mealient.test.BaseUnitTest
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.HttpMethod
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test

internal class MealieApiTest : BaseUnitTest() {

    private val server = MockWebServer()
    private val json = Json { ignoreUnknownKeys = true }
    private val httpClient = HttpClient(OkHttp) {
        expectSuccess = true
        install(ContentNegotiation) { json(json) }
        install(HttpTimeout)
    }
    private lateinit var urlProvider: FakeProvider<ServerUrlProvider>
    private lateinit var subject: MealieApi

    @Before
    override fun setUp() {
        super.setUp()
        server.start()
        val url = server.url("/").toString()
        urlProvider = FakeProvider(
            object : ServerUrlProvider {
                override suspend fun getUrl(): String = url
            }
        )
        subject = MealieApi(httpClient, urlProvider, json, logger)
    }

    @After
    fun shutDown() {
        httpClient.close()
        server.shutdown()
    }

    private fun respond(code: Int, body: String) = server.enqueue(
        MockResponse().setResponseCode(code).setHeader("Content-Type", "application/json").setBody(body)
    )

    @Test
    fun `when list is requested then both paginated and plain lists are returned`() = runBlocking<Unit> {
        respond(200, """{"page": 1, "items": [{"id": "1"}]}""")
        respond(200, """[{"id": "2"}]""")
        assertThat(subject.getList("/api/foods").single().string("id")).isEqualTo("1")
        assertThat(subject.getList("/api/foods").single().string("id")).isEqualTo("2")
        assertThat(server.takeRequest().path).isEqualTo("/api/foods?perPage=-1")
    }

    @Test
    fun `when response is empty then result is null`() = runBlocking<Unit> {
        respond(204, "")
        assertThat(subject.send(HttpMethod.Delete, "/api/foods/1")).isEqualTo(JsonNull)
    }

    @Test
    fun `when server explains the error then its message is available`() {
        val bodies = listOf(
            """{"detail": "Not allowed"}""",
            """{"detail": {"message": "Not allowed", "error": true}}""",
            """{"detail": [{"msg": "Not allowed", "loc": ["body"]}]}""",
        )
        bodies.forEach { body ->
            respond(403, body)
            val error = assertThrows(ApiException::class.java) {
                runBlocking { subject.send(HttpMethod.Post, "/api/foods", jsonObjectOf("name" to "a")) }
            }
            assertThat(error).hasMessageThat().isEqualTo("Not allowed")
            assertThat(error.statusCode).isEqualTo(403)
        }
    }

    @Test
    fun `when response isn't JSON then status is the message`() {
        respond(500, "<html>")
        val error = assertThrows(ApiException::class.java) { runBlocking { subject.get("/api/foods") } }
        assertThat(error).hasMessageThat().contains("500")
    }

    @Test
    fun `when token is rejected then error is unauthorized`() {
        respond(401, "{}")
        assertThrows(NetworkError.Unauthorized::class.java) { runBlocking { subject.get("/api/foods") } }
    }

    @Test
    fun `when recipes are requested without filters then there are no empty parameters`() = runBlocking<Unit> {
        respond(200, """{"items": []}""")
        MealieServiceKtor(httpClient, urlProvider).getRecipeSummary(1, 10, RecipeQuery(tags = listOf("a", "b")))
        assertThat(server.takeRequest().path).isEqualTo("/api/recipes?page=1&perPage=10&tags=a&tags=b")
    }
}
