package gq.kirmanak.mealient.ui.auth

import com.google.common.truth.Truth.assertThat
import gq.kirmanak.mealient.datasource.api.jsonObjectOf
import gq.kirmanak.mealient.datasource.api.string
import kotlinx.serialization.json.JsonNull
import org.junit.Test

internal class RegistrationTest {

    private fun create(token: String, group: String) = AuthenticationViewModel.createRegistration(
        jsonObjectOf("groupToken" to token, "group" to group, "username" to "user")
    )

    @Test
    fun `when invitation is a link then only its token is sent`() {
        val result = create(" https://example.com/register?token=abc-1&x=y ", "ignored")
        assertThat(result.string("groupToken")).isEqualTo("abc-1")
        assertThat(result["group"]).isEqualTo(JsonNull)
        assertThat(result.string("username")).isEqualTo("user")
    }

    @Test
    fun `when invitation is a token then it's sent as it is`() {
        assertThat(create("abc", "").string("groupToken")).isEqualTo("abc")
    }

    @Test
    fun `when there is no invitation then a group is created`() {
        val result = create("", " Family ")
        assertThat(result["groupToken"]).isEqualTo(JsonNull)
        assertThat(result.string("group")).isEqualTo("Family")
    }
}
