package gq.kirmanak.mealient.database

import androidx.room.TypeConverter
import gq.kirmanak.mealient.database.recipe.entity.IngredientFormat
import gq.kirmanak.mealient.database.recipe.entity.RecipeDetails
import kotlinx.datetime.*
import kotlinx.serialization.json.Json

object RoomTypeConverters {
    @TypeConverter
    fun localDateTimeToTimestamp(localDateTime: LocalDateTime) =
        localDateTime.toInstant(TimeZone.UTC).toEpochMilliseconds()

    @TypeConverter
    fun timestampToLocalDateTime(timestamp: Long) =
        Instant.fromEpochMilliseconds(timestamp).toLocalDateTime(TimeZone.UTC)

    @TypeConverter
    fun localDateToTimeStamp(date: LocalDate) =
        localDateTimeToTimestamp(date.atTime(0, 0))

    @TypeConverter
    fun timestampToLocalDate(timestamp: Long) =
        timestampToLocalDateTime(timestamp).date

    @TypeConverter
    fun recipeDetailsToJson(details: RecipeDetails): String =
        json.encodeToString(RecipeDetails.serializer(), details)

    @TypeConverter
    fun jsonToRecipeDetails(value: String): RecipeDetails =
        json.decodeFromString(RecipeDetails.serializer(), value)

    @TypeConverter
    fun ingredientFormatToJson(format: IngredientFormat?): String? =
        format?.let { json.encodeToString(IngredientFormat.serializer(), it) }

    @TypeConverter
    fun jsonToIngredientFormat(value: String?): IngredientFormat? =
        value?.let { json.decodeFromString(IngredientFormat.serializer(), it) }

    private val json = Json { ignoreUnknownKeys = true }
}
