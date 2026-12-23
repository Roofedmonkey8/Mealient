package gq.kirmanak.mealient.data.auth

import android.content.SharedPreferences
import android.net.Uri
import android.util.Base64
import androidx.core.content.edit
import gq.kirmanak.mealient.datasource.api.MealieApi
import gq.kirmanak.mealient.datasource.api.jsonObjectOf
import gq.kirmanak.mealient.datasource.api.string
import gq.kirmanak.mealient.datastore.DataStoreModule.Companion.ENCRYPTED
import io.ktor.http.HttpMethod
import kotlinx.serialization.json.JsonObject
import java.security.MessageDigest
import java.security.SecureRandom
import javax.inject.Inject
import javax.inject.Named

/**
 * Sign in with an external identity provider in the browser. The provider redirects back
 * to the app with a code, which is exchanged for a token by the Mealie server.
 *
 * The state is stored because the app might be killed while the browser is open.
 */
class OidcRepo @Inject constructor(
    private val api: MealieApi,
    private val authRepo: AuthRepo,
    @Named(ENCRYPTED) private val preferences: SharedPreferences,
) {

    /**
     * Returns the page of the provider which has to be opened in the browser.
     */
    suspend fun start(): String {
        val config = api.getObject("/api/auth/oauth/native/config")
        val endpoint = Uri.parse(config.string("authorization_endpoint"))
        check(endpoint.scheme == "https" || endpoint.scheme == "http") { "Invalid authorization endpoint" }

        val verifier = randomString()
        val state = randomString()
        val nonce = randomString()
        preferences.edit(commit = true) {
            putString(KEY_VERIFIER, verifier)
            putString(KEY_STATE, state)
            putString(KEY_NONCE, nonce)
        }

        val challenge = MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII))
        return endpoint.buildUpon()
            .appendQueryParameter("response_type", "code")
            .appendQueryParameter("client_id", config.string("client_id"))
            .appendQueryParameter("redirect_uri", REDIRECT_URI)
            .appendQueryParameter("scope", config.string("scope"))
            .appendQueryParameter("state", state)
            .appendQueryParameter("nonce", nonce)
            .appendQueryParameter("code_challenge", encode(challenge))
            .appendQueryParameter("code_challenge_method", "S256")
            .build()
            .toString()
    }

    suspend fun finish(redirect: Uri) {
        val verifier = preferences.getString(KEY_VERIFIER, null)
        val state = preferences.getString(KEY_STATE, null)
        val nonce = preferences.getString(KEY_NONCE, null)

        // Any app can open the redirect URI, only the response to our request can be trusted
        check(state != null && redirect.getQueryParameter("state") == state) { "Unexpected sign in response" }
        preferences.edit(commit = true) {
            remove(KEY_VERIFIER)
            remove(KEY_STATE)
            remove(KEY_NONCE)
        }

        val code = redirect.getQueryParameter("code")
        checkNotNull(code) {
            redirect.getQueryParameter("error_description")
                ?: redirect.getQueryParameter("error")
                ?: "The provider didn't return a code"
        }
        val body = jsonObjectOf(
            "code" to code,
            "code_verifier" to verifier,
            "redirect_uri" to REDIRECT_URI,
            "nonce" to nonce,
        )
        val response = api.send(HttpMethod.Post, "/api/auth/oauth/native/token", body) as JsonObject
        authRepo.authenticateWithToken(response.string("access_token"))
    }

    private fun randomString(): String = encode(ByteArray(RANDOM_BYTES).also { SecureRandom().nextBytes(it) })

    private fun encode(bytes: ByteArray): String =
        Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)

    companion object {
        /**
         * Has to match the intent filter in the manifest and the settings of the provider.
         */
        const val REDIRECT_URI = "mealient://oauth/callback"

        fun isRedirect(uri: Uri?): Boolean =
            uri != null && uri.scheme == "mealient" && uri.host == "oauth" && uri.path == "/callback"

        private const val RANDOM_BYTES = 32
        private const val KEY_VERIFIER = "oidcVerifier"
        private const val KEY_STATE = "oidcState"
        private const val KEY_NONCE = "oidcNonce"
    }
}
