package gq.kirmanak.mealient.data.recipes

import android.app.Application
import gq.kirmanak.mealient.R
import gq.kirmanak.mealient.data.baseurl.ServerInfoRepo
import gq.kirmanak.mealient.data.recipes.edit.extension
import gq.kirmanak.mealient.datasource.MealieDataSource
import gq.kirmanak.mealient.datasource.api.MealieApi
import gq.kirmanak.mealient.datasource.api.UploadFile
import gq.kirmanak.mealient.datasource.api.boolean
import gq.kirmanak.mealient.datasource.api.children
import gq.kirmanak.mealient.datasource.api.jsonObjectOf
import gq.kirmanak.mealient.datasource.api.string
import gq.kirmanak.mealient.datasource.models.GetRecipeSummaryResponse
import gq.kirmanak.mealient.datasource.models.RecipeQuery
import gq.kirmanak.mealient.datasource.models.UpdateLastMadeRequest
import io.ktor.http.HttpMethod
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.serialization.json.JsonObject
import javax.inject.Inject

class TimelineRepo @Inject constructor(
    private val application: Application,
    private val api: MealieApi,
    private val dataSource: MealieDataSource,
    private val serverInfoRepo: ServerInfoRepo,
) {

    /**
     * Events of a single recipe or of all recipes in the group, the latest event is first.
     */
    suspend fun getEvents(recipeId: String?, page: Int): TimelinePage {
        val user = api.getObject("/api/users/self")
        val filter = if (recipeId == null) {
            "recipe.group_id=\"${user.string("groupId")}\""
        } else {
            "recipe.id=\"$recipeId\""
        }
        val response = api.getObject(
            path = PATH,
            parameters = listOf(
                "page" to page.toString(),
                "perPage" to PAGE_SIZE.toString(),
                "orderBy" to "timestamp",
                "orderDirection" to "desc",
                "queryFilter" to filter,
            ),
        )
        val events = response.children("items")
        val recipes = getRecipes(events.map { it.string("recipeId") }.distinct())
        val baseUrl = checkNotNull(serverInfoRepo.getUrl()).trimEnd('/')
        return TimelinePage(
            events = events.map { event ->
                val isOwn = event.string("userId") == user.string("id") || user.boolean("admin")
                event.toTimelineEvent(recipes[event.string("recipeId")], baseUrl, isOwn)
            },
            hasMore = events.size == PAGE_SIZE,
        )
    }

    private suspend fun getRecipes(ids: List<String>): Map<String, GetRecipeSummaryResponse> {
        if (ids.isEmpty()) return emptyMap()
        val filter = ids.joinToString(prefix = "id IN [", postfix = "]") { "\"$it\"" }
        return dataSource.requestRecipes(page = 1, perPage = -1, query = RecipeQuery(filter = filter))
            .associateBy { it.remoteId }
    }

    private fun JsonObject.toTimelineEvent(
        recipe: GetRecipeSummaryResponse?,
        baseUrl: String,
        isEditable: Boolean,
    ): TimelineEvent {
        val id = string("id")
        val imagePath = "/api/media/recipes/${string("recipeId")}/images/timeline/$id/min-original.webp"
        return TimelineEvent(
            id = id,
            recipeSlug = recipe?.slug,
            recipeName = recipe?.name.orEmpty(),
            subject = string("subject"),
            message = string("eventMessage"),
            timestamp = Instant.parse(string("timestamp")),
            imageUrl = (baseUrl + imagePath).takeIf { string("image") == "has image" },
            isEditable = isEditable,
        )
    }

    /**
     * Remembers when the recipe was made. The comment and the photo are added to the timeline.
     */
    suspend fun markAsMade(slug: String, recipeId: String, comment: String, photo: UploadFile?) {
        val userName = api.getObject("/api/users/self").string("fullName")
        val now = Clock.System.now()
        val event = jsonObjectOf(
            "recipeId" to recipeId,
            "subject" to application.getString(R.string.timeline_made_subject, userName),
            "eventType" to "comment",
            "eventMessage" to comment.trim().ifEmpty { null },
            "timestamp" to now,
        )
        val created = api.send(HttpMethod.Post, PATH, event) as JsonObject
        dataSource.updateLastMade(slug, UpdateLastMadeRequest(now))
        if (photo != null) {
            api.upload(
                method = HttpMethod.Put,
                path = "$PATH/${created.string("id")}/image",
                fields = listOf("extension" to photo.extension),
                files = listOf(photo),
            )
        }
    }

    suspend fun updateEvent(event: TimelineEvent, message: String) {
        val image = if (event.imageUrl == null) "does not have image" else "has image"
        val body = jsonObjectOf("subject" to event.subject, "eventMessage" to message, "image" to image)
        api.send(HttpMethod.Put, "$PATH/${event.id}", body)
    }

    suspend fun deleteEvent(id: String) {
        api.send(HttpMethod.Delete, "$PATH/$id")
    }

    companion object {
        private const val PATH = "/api/recipes/timeline/events"
        private const val PAGE_SIZE = 50
    }
}

data class TimelinePage(
    val events: List<TimelineEvent>,
    val hasMore: Boolean,
)

data class TimelineEvent(
    val id: String,
    val recipeSlug: String?,
    val recipeName: String,
    val subject: String,
    val message: String,
    val timestamp: Instant,
    val imageUrl: String?,
    val isEditable: Boolean,
)
