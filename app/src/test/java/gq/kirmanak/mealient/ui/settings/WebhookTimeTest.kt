package gq.kirmanak.mealient.ui.settings

import com.google.common.truth.Truth.assertThat
import gq.kirmanak.mealient.ui.common.LocalizedException
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

internal class WebhookTimeTest {

    private val zone = ZoneId.of("America/New_York")
    private val winter = Instant.parse("2024-01-15T12:00:00Z")

    private fun convert(time: String, fromUtc: Boolean) =
        HouseholdViewModel.convertTime(time, fromUtc, zone, winter)

    @Test
    fun `when time is converted then the zone offset is applied`() {
        assertThat(convert("18:30", fromUtc = false)).isEqualTo("23:30")
        assertThat(convert("23:30", fromUtc = true)).isEqualTo("18:30")
    }

    @Test
    fun `when conversion crosses midnight then time is still valid`() {
        assertThat(convert("22:00", fromUtc = false)).isEqualTo("03:00")
        assertThat(convert("9:05", fromUtc = false)).isEqualTo("14:05")
    }

    @Test
    fun `when time is invalid then it's rejected`() {
        assertThrows(LocalizedException::class.java) { convert("25:00", fromUtc = false) }
        assertThrows(LocalizedException::class.java) { convert("evening", fromUtc = false) }
    }
}
