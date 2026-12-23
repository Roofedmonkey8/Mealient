package gq.kirmanak.mealient.datasource.api

import gq.kirmanak.mealient.datasource.NetworkError
import gq.kirmanak.mealient.datasource.ServerUrlProvider
import gq.kirmanak.mealient.logging.Logger
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.ResponseException
import io.ktor.client.plugins.timeout
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.forms.MultiPartFormDataContent
import io.ktor.client.request.forms.formData
import io.ktor.client.request.header
import io.ktor.client.request.prepareRequest
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.escapeIfNeeded
import io.ktor.http.path
import io.ktor.http.takeFrom
import io.ktor.utils.io.jvm.javaio.copyTo
import io.ktor.utils.io.streams.asInput
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.io.File
import java.io.IOException
import java.io.InputStream
import javax.inject.Inject
import javax.inject.Provider

/**
 * Generic access to the server API. Most of the server's update endpoints replace the whole object,
 * so objects are kept as JSON: fields which the app doesn't know about are sent back untouched.
 *
 * Neither requests nor responses are logged because they contain passwords and tokens.
 */
class MealieApi @Inject internal constructor(
    private val httpClient: HttpClient,
    private val serverUrlProviderProvider: Provider<ServerUrlProvider>,
    private val json: Json,
    private val logger: Logger,
) {

    suspend fun get(path: String, parameters: ApiParameters = emptyList()): JsonElement =
        call(HttpMethod.Get, path, parameters).parse()

    suspend fun getObject(path: String, parameters: ApiParameters = emptyList()): JsonObject =
        get(path, parameters) as? JsonObject ?: throw SerializationException("$path isn't an object")

    /**
     * Returns every item of a paginated or a plain list.
     */
    suspend fun getList(path: String, parameters: ApiParameters = emptyList()): List<JsonObject> {
        val response = get(path, listOf("perPage" to "-1") + parameters)
        val items = if (response is JsonObject) response["items"] else response
        return (items as? JsonArray).orEmpty().filterIsInstance<JsonObject>()
    }

    /**
     * @param isSlow the server does a lot of work before it answers, e.g. scrapes a web page
     */
    suspend fun send(
        method: HttpMethod,
        path: String,
        body: JsonElement? = null,
        parameters: ApiParameters = emptyList(),
        isSlow: Boolean = false,
    ): JsonElement = call(method, path, parameters, isSlow) {
        if (body != null) {
            contentType(ContentType.Application.Json)
            setBody(body)
        }
    }.parse()

    suspend fun upload(
        method: HttpMethod,
        path: String,
        fields: List<Pair<String, String>>,
        files: List<UploadFile>,
        isSlow: Boolean = true,
    ): JsonElement = call(method, path, emptyList(), isSlow) {
        val content = formData {
            fields.forEach { (key, value) -> append(key, value) }
            files.forEach { file ->
                val headers = Headers.build {
                    append(HttpHeaders.ContentType, file.mimeType)
                    append(HttpHeaders.ContentDisposition, "filename=${file.name.escapeIfNeeded()}")
                }
                appendInput(file.field, headers, file.size) { file.open().asInput() }
            }
        }
        setBody(MultiPartFormDataContent(content))
    }.parse()

    suspend fun download(
        path: String,
        destination: File,
        parameters: ApiParameters = emptyList(),
    ): Unit = handleErrors(path) {
        httpClient.prepareRequest {
            configure(HttpMethod.Get, path, parameters, isSlow = true)
        }.execute { response ->
            destination.outputStream().use { response.bodyAsChannel().copyTo(it) }
        }
    }

    private suspend fun call(
        method: HttpMethod,
        path: String,
        parameters: ApiParameters,
        isSlow: Boolean = false,
        block: HttpRequestBuilder.() -> Unit = {},
    ): HttpResponse = handleErrors(path) {
        httpClient.request {
            configure(method, path, parameters, isSlow)
            block()
        }
    }

    private suspend fun HttpRequestBuilder.configure(
        method: HttpMethod,
        path: String,
        parameters: ApiParameters,
        isSlow: Boolean,
    ) {
        this.method = method
        val baseUrl = checkNotNull(serverUrlProviderProvider.get().getUrl()) { "Server URL is not set" }
        url {
            takeFrom(baseUrl)
            path(path)
            parameters.forEach { (key, value) -> this.parameters.append(key, value) }
        }
        header(HEADER_SKIP_BODY_LOGGING, "true")
        if (isSlow) {
            timeout {
                requestTimeoutMillis = HttpTimeout.INFINITE_TIMEOUT_MS
                socketTimeoutMillis = SLOW_TIMEOUT_MILLIS
            }
        }
    }

    private suspend fun HttpResponse.parse(): JsonElement {
        val text = bodyAsText()
        return if (text.isBlank()) JsonNull else json.parseToJsonElement(text)
    }

    private suspend fun <T> handleErrors(path: String, block: suspend () -> T): T = try {
        block()
    } catch (e: ResponseException) {
        logger.e(e.cause) { "Request to $path failed with ${e.response.status}" }
        throw if (e.response.status == HttpStatusCode.Unauthorized) {
            NetworkError.Unauthorized(e)
        } else {
            ApiException(getServerMessage(e) ?: e.response.status.toString(), e.response.status.value, e)
        }
    } catch (e: IOException) {
        logger.e(e) { "Request to $path failed" }
        throw NetworkError.NoServerConnection(e)
    }

    private suspend fun getServerMessage(exception: ResponseException): String? {
        val body = try {
            json.parseToJsonElement(exception.response.bodyAsText())
        } catch (e: SerializationException) {
            return null
        }
        return when (val detail = (body as? JsonObject)?.get("detail")) {
            is JsonPrimitive -> detail.content
            is JsonObject -> detail.string("message")
            is JsonArray -> detail.filterIsInstance<JsonObject>().joinToString("\n") { it.string("msg") }
            else -> null
        }?.takeUnless { it.isBlank() || it == "null" }
    }

    internal companion object {
        /**
         * Never leaves the device, see the logging interceptor.
         */
        const val HEADER_SKIP_BODY_LOGGING = "X-Mealient-Skip-Body-Logging"

        private const val SLOW_TIMEOUT_MILLIS = 5 * 60 * 1000L
    }
}

typealias ApiParameters = List<Pair<String, String>>

/**
 * The server refused the request, [message] is its explanation.
 */
class ApiException(
    override val message: String,
    val statusCode: Int,
    cause: Throwable? = null,
) : RuntimeException(message, cause)

class UploadFile(
    val field: String,
    val name: String,
    val mimeType: String,
    val size: Long?,
    val open: () -> InputStream,
)
