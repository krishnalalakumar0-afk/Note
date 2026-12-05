package com.example.data.local

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

class LocalImageStore(private val context: Context) {

    private val imagesDir: File by lazy {
        File(context.filesDir, "page_images").apply { mkdirs() }
    }

    private val bitmapCache = object : LruCache<String, Bitmap>(24 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    suspend fun importImageFromUri(uri: Uri): Pair<String, Float>? = withContext(Dispatchers.IO) {
        runCatching {
            val inputStream = context.contentResolver.openInputStream(uri) ?: return@withContext null
            val original = inputStream.use { BitmapFactory.decodeStream(it) } ?: return@withContext null
            val maxDim = 1600
            val scaled = if (original.width > maxDim || original.height > maxDim) {
                val ratio = maxDim.toFloat() / max(original.width, original.height)
                val targetW = (original.width * ratio).roundToInt().coerceAtLeast(1)
                val targetH = (original.height * ratio).roundToInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(original, targetW, targetH, true).also {
                    if (it != original) original.recycle()
                }
            } else {
                original
            }
            val fileName = "img_${UUID.randomUUID()}.png"
            val outFile = File(imagesDir, fileName)
            FileOutputStream(outFile).use { fos ->
                scaled.compress(Bitmap.CompressFormat.PNG, 95, fos)
            }
            bitmapCache.put(fileName, scaled)
            val aspectRatio = scaled.width.toFloat() / scaled.height.coerceAtLeast(1).toFloat()
            fileName to aspectRatio
        }.getOrNull()
    }

    fun saveBitmapDirectly(bitmap: Bitmap): Pair<String, Float> {
        val fileName = "img_${UUID.randomUUID()}.png"
        val outFile = File(imagesDir, fileName)
        FileOutputStream(outFile).use { fos ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 95, fos)
        }
        bitmapCache.put(fileName, bitmap)
        val aspectRatio = bitmap.width.toFloat() / bitmap.height.coerceAtLeast(1).toFloat()
        return fileName to aspectRatio
    }

    fun getBitmapSync(fileName: String): Bitmap? {
        if (fileName.isBlank()) return null
        bitmapCache.get(fileName)?.let { return it }
        val file = File(imagesDir, fileName)
        if (!file.exists()) return null
        val decoded = BitmapFactory.decodeFile(file.absolutePath) ?: return null
        bitmapCache.put(fileName, decoded)
        return decoded
    }

    fun deleteImage(fileName: String) {
        if (fileName.isBlank()) return
        bitmapCache.remove(fileName)
        File(imagesDir, fileName).delete()
    }
}
