package gq.kirmanak.mealient.test

import gq.kirmanak.mealient.datasource.models.GetUserInfoResponse
import gq.kirmanak.mealient.datasource.models.GetUserRatingResponse
import gq.kirmanak.mealient.datasource.models.GetUserRatingsResponse
import gq.kirmanak.mealient.datasource.models.VersionResponse

object AuthImplTestData {
    const val TEST_USERNAME = "TEST_USERNAME"
    const val TEST_PASSWORD = "TEST_PASSWORD"
    const val TEST_BASE_URL = "https://example.com"
    const val TEST_TOKEN = "TEST_TOKEN"
    const val TEST_API_TOKEN = "TEST_API_TOKEN"

    val USER_INFO = GetUserInfoResponse("userId")
    val USER_RATINGS = GetUserRatingsResponse(
        ratings = listOf(
            GetUserRatingResponse(recipeId = "1", rating = 4.0, isFavorite = true),
            GetUserRatingResponse(recipeId = "2", rating = 5.0, isFavorite = false),
            GetUserRatingResponse(recipeId = "3", rating = null, isFavorite = true),
        )
    )
    val VERSION_RESPONSE = VersionResponse("1.0.0")
}