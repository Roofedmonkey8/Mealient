package gq.kirmanak.mealient.ui.common

import android.app.Application
import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import gq.kirmanak.mealient.datasource.api.UploadFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.FileNotFoundException
import javax.inject.Inject

/**
 * Prepares files selected by the user to be uploaded to the server.
 */
internal class UploadFileFactory @Inject constructor(
    private val application: Application,
) {

    /**
     * @param uri as text because it is a value of [FormField.File]
     * @param field name of the field in the request to the server
     */
    suspend fun create(uri: String, field: String): UploadFile = withContext(Dispatchers.IO) {
        val parsedUri = Uri.parse(uri)
        val resolver = application.contentResolver
        val mimeType = resolver.getType(parsedUri) ?: "application/octet-stream"
        val name = resolver.getFileName(parsedUri) ?: field
        val extension = MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType)
        val size = resolver.openAssetFileDescriptor(parsedUri, "r")?.use { it.length }
        UploadFile(
            field = field,
            name = if ('.' in name || extension == null) name else "$name.$extension",
            mimeType = mimeType,
            size = size?.takeIf { it >= 0 },
            open = { resolver.openInputStream(parsedUri) ?: throw FileNotFoundException(uri) },
        )
    }
}

internal fun ContentResolver.getFileName(uri: Uri): String? = runCatching {
    query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) cursor.getString(0) else null
    }
}.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/')
