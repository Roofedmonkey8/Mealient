package gq.kirmanak.mealient.ui.common

import kotlinx.datetime.Instant
import java.text.DateFormat
import java.util.Date

internal fun formatDateTime(instant: Instant): String =
    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
        .format(Date(instant.toEpochMilliseconds()))
