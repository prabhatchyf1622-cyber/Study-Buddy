package com.example.files

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.max

/**
 * Stores optional photo attachments strictly in app-private storage (filesDir/attachments).
 * No cloud upload, no broad media permissions, and enforces size/dimension caps per Part 8.4.
 */
class LocalAttachmentStore(context: Context) {

    private val appContext = context.applicationContext
    private val dir: File = File(appContext.filesDir, "attachments").apply { mkdirs() }

    suspend fun importImage(uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val attachmentId = UUID.randomUUID().toString()
            val outFile = File(dir, "$attachmentId.jpg")

            val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            appContext.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOptions)
            } ?: error("Unable to read selected image.")

            val maxDim = max(boundsOptions.outWidth, boundsOptions.outHeight)
            var sampleSize = 1
            while (maxDim / sampleSize > MAX_DIMENSION) {
                sampleSize *= 2
            }

            val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val bitmap = appContext.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOptions)
            } ?: error("Failed to decode image.")

            val scaled = scaleDownIfNeeded(bitmap, MAX_DIMENSION)
            FileOutputStream(outFile).use { fos ->
                scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, fos)
            }
            if (scaled !== bitmap) scaled.recycle()
            bitmap.recycle()

            if (outFile.length() > MAX_FILE_BYTES) {
                outFile.delete()
                error("Compressed image exceeds the 2 MB local attachment limit.")
            }
            attachmentId
        }
    }

    fun getFile(attachmentId: String): File? {
        if (!SAFE_ID_REGEX.matches(attachmentId)) return null
        val file = File(dir, "$attachmentId.jpg")
        return if (file.exists()) file else null
    }

    fun deleteAttachments(attachmentIds: List<String>) {
        attachmentIds.forEach { id ->
            if (SAFE_ID_REGEX.matches(id)) {
                File(dir, "$id.jpg").delete()
            }
        }
    }

    fun clearAllAttachments() {
        dir.listFiles()?.forEach { it.delete() }
    }

    private fun scaleDownIfNeeded(source: Bitmap, maxSide: Int): Bitmap {
        val w = source.width
        val h = source.height
        if (w <= maxSide && h <= maxSide) return source
        val ratio = maxSide.toFloat() / max(w, h).toFloat()
        val newW = (w * ratio).toInt().coerceAtLeast(1)
        val newH = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, newW, newH, true)
    }

    companion object {
        private const val MAX_DIMENSION = 1600
        private const val JPEG_QUALITY = 82
        private const val MAX_FILE_BYTES = 2 * 1024 * 1024L
        private val SAFE_ID_REGEX = Regex("^[a-zA-Z0-9_\\-]+$")
    }
}
