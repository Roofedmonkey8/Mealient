package gq.kirmanak.mealient.data.auth

import android.content.Context
import android.net.Uri
import android.util.Base64
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import gq.kirmanak.mealient.datasource.api.MealieApi
import gq.kirmanak.mealient.datasource.api.jsonObjectOf
import gq.kirmanak.mealient.datasource.api.string
import gq.kirmanak.mealient.datasource.runCatchingExceptCancel
import io.ktor.http.HttpMethod
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.security.MessageDigest

@RunWith(AndroidJUnit4::class)
@Config(application = android.app.Application::class, manifest = Config.NONE, sdk = [Config.NEWEST_SDK])
class OidcRepoTest {

    private val api = mockk<MealieApi>()
    private val authRepo = mockk<AuthRepo>(relaxUnitFun = true)
    private val body = slot<JsonElement>()
    private lateinit var subject: OidcRepo

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        subject = OidcRepo(api, authRepo, context.getSharedPreferences("test", Context.MODE_PRIVATE))
        coEvery { api.getObject("/api/auth/oauth/native/config", any()) } returns jsonObjectOf(
            "authorization_endpoint" to "https://idp.example.com/authorize?tenant=a",
            "client_id" to "client",
            "scope" to "openid email",
        )
        coEvery {
            api.send(HttpMethod.Post, "/api/auth/oauth/native/token", capture(body), any(), any())
        } returns jsonObjectOf("access_token" to "token")
    }

    private fun redirect(vararg parameters: Pair<String, String?>): Uri =
        Uri.parse(OidcRepo.REDIRECT_URI).buildUpon()
            .apply { parameters.forEach { (key, value) -> appendQueryParameter(key, value) } }
            .build()

    @Test
    fun `when sign in succeeds then code is exchanged with the matching verifier`() = runTest {
        val page = Uri.parse(subject.start())
        assertThat(page.getQueryParameter("tenant")).isEqualTo("a")
        assertThat(page.getQueryParameter("redirect_uri")).isEqualTo("mealient://oauth/callback")

        subject.finish(redirect("code" to "code", "state" to page.getQueryParameter("state")))

        val request = body.captured as JsonObject
        val digest = MessageDigest.getInstance("SHA-256").digest(request.string("code_verifier").toByteArray())
        val challenge = Base64.encodeToString(digest, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
        assertThat(page.getQueryParameter("code_challenge")).isEqualTo(challenge)
        assertThat(request.string("nonce")).isEqualTo(page.getQueryParameter("nonce"))
        coVerify { authRepo.authenticateWithToken("token") }
    }

    @Test
    fun `when state doesn't match then the redirect is rejected`() = runTest {
        subject.start()
        val results = listOf(redirect("code" to "code", "state" to "other"), redirect("code" to "code"))
            .map { runCatchingExceptCancel { subject.finish(it) } }
        assertThat(results.none { it.isSuccess }).isTrue()
        coVerify(inverse = true) { authRepo.authenticateWithToken(any()) }
    }

    @Test
    fun `when nothing was started then the redirect is rejected`() = runTest {
        assertThat(runCatchingExceptCancel { subject.finish(redirect("code" to "code")) }.isFailure).isTrue()
    }

    @Test
    fun `when provider returns an error then its description is available`() = runTest {
        val state = Uri.parse(subject.start()).getQueryParameter("state")
        val uri = redirect("error" to "access_denied", "error_description" to "No access", "state" to state)
        val error = runCatchingExceptCancel { subject.finish(uri) }.exceptionOrNull()
        assertThat(error).hasMessageThat().isEqualTo("No access")
    }
}
