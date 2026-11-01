package jp.desktime.android

import android.content.Context
import android.graphics.ImageDecoder
import android.net.Uri
import android.provider.DocumentsContract
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

internal object Photos {
    // Enumerate once on selection/resume, never on each slide. No recursive traversal.
    suspend fun list(
        context: Context,
        settings: Settings,
    ): List<Uri> =
        withContext(Dispatchers.IO) {
            if (settings.mode == 0 || settings.source.isEmpty()) return@withContext emptyList()
            val uri = Uri.parse(settings.source)
            if (settings.mode == 1) return@withContext listOf(uri)
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(uri, DocumentsContract.getTreeDocumentId(uri))
            val columns =
                arrayOf(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_MIME_TYPE,
                )
            val files = mutableListOf<Pair<String, Uri>>()
            context.contentResolver.query(children, columns, null, null, null)?.use { cursor ->
                while (cursor.moveToNext()) {
                    if (cursor.getString(2)?.startsWith("image/") == true) {
                        files += (cursor.getString(1) ?: "") to DocumentsContract.buildDocumentUriUsingTree(uri, cursor.getString(0))
                    }
                }
            } ?: error("フォルダを読み取れませんでした。もう一度選択してください。")
            files.sortedBy { it.first.lowercase() }.map { it.second }
        }

    suspend fun decode(
        context: Context,
        uri: Uri,
        maxEdge: Int,
    ): ImageBitmap =
        withContext(Dispatchers.IO) {
            // ImageDecoder applies EXIF orientation. Decode only the first frame of animated files.
            ImageDecoder
                .decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
                    val scale = minOf(1.0, maxEdge.coerceIn(256, 2048).toDouble() / maxOf(info.size.width, info.size.height))
                    decoder.setTargetSize(
                        (info.size.width * scale).roundToInt().coerceAtLeast(1),
                        (info.size.height * scale).roundToInt().coerceAtLeast(1),
                    )
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }.asImageBitmap()
        }
}
