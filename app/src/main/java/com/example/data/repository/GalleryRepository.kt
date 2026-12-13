package com.example.data.repository

import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import com.example.data.model.SavedPhotoItem
import com.example.utils.M02MemoryOptimizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.IOException

class GalleryRepository(private val context: Context) {
    private val tag = "GalleryRepository"

    /**
     * Saves a photo to Pictures/UltraShotAI/ using Android MediaStore API.
     * Uses IS_PENDING on Android 10+ so gallery indexers only see completed files.
     */
    suspend fun saveToUltraShotGallery(
        sourceFile: File,
        isEnhanced: Boolean,
        prefix: String = if (isEnhanced) "UltraShot_Enhanced_" else "UltraShot_Original_"
    ): Result<Uri> = withContext(Dispatchers.IO) {
        if (!sourceFile.exists() || sourceFile.length() == 0L) {
            return@withContext Result.failure(IOException("Source photo file is empty or does not exist."))
        }

        val resolver: ContentResolver = context.contentResolver
        val filename = "${prefix}${System.currentTimeMillis()}.jpg"

        val contentValues = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, filename)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.DATE_ADDED, System.currentTimeMillis() / 1000)
            put(MediaStore.Images.Media.DATE_TAKEN, System.currentTimeMillis())

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/UltraShotAI")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }

        val collectionUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }

        var itemUri: Uri? = null
        try {
            itemUri = resolver.insert(collectionUri, contentValues)
                ?: throw IOException("Failed to create MediaStore entry for $filename")

            resolver.openOutputStream(itemUri).use { outputStream ->
                if (outputStream == null) throw IOException("Failed to open MediaStore output stream")
                M02MemoryOptimizer.streamFromFile(sourceFile, outputStream)
            }

            // Release pending flag on Android 10+
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                contentValues.clear()
                contentValues.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(itemUri, contentValues, null, null)
            }

            Log.i(tag, "Successfully saved photo to Pictures/UltraShotAI/: $itemUri")
            Result.success(itemUri)
        } catch (e: Exception) {
            Log.e(tag, "Failed to save to MediaStore", e)
            itemUri?.let { uri ->
                try {
                    resolver.delete(uri, null, null)
                } catch (delErr: Exception) {
                    Log.w(tag, "Failed to clean incomplete MediaStore entry", delErr)
                }
            }
            Result.failure(e)
        }
    }

    /**
     * Queries all photos saved in Pictures/UltraShotAI/
     */
    suspend fun getSavedPhotos(): List<SavedPhotoItem> = withContext(Dispatchers.IO) {
        val photos = mutableListOf<SavedPhotoItem>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }

        val projection = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.DATE_ADDED,
            MediaStore.Images.Media.WIDTH,
            MediaStore.Images.Media.HEIGHT,
            MediaStore.Images.Media.SIZE
        )

        val selection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            "${MediaStore.Images.Media.RELATIVE_PATH} LIKE ?"
        } else {
            "${MediaStore.Images.Media.DATA} LIKE ?"
        }
        val selectionArgs = arrayOf("%UltraShotAI%")
        val sortOrder = "${MediaStore.Images.Media.DATE_ADDED} DESC"

        try {
            context.contentResolver.query(
                collection,
                projection,
                selection,
                selectionArgs,
                sortOrder
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)
                val wCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.WIDTH)
                val hCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.HEIGHT)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.SIZE)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val name = cursor.getString(nameCol)
                    val date = cursor.getLong(dateCol)
                    val width = cursor.getInt(wCol)
                    val height = cursor.getInt(hCol)
                    val size = cursor.getLong(sizeCol)
                    val uri = ContentUris.withAppendedId(collection, id).toString()

                    photos.add(
                        SavedPhotoItem(
                            id = id,
                            displayName = name,
                            contentUri = uri,
                            dateAdded = date,
                            width = width,
                            height = height,
                            sizeBytes = size
                        )
                    )
                }
            }
        } catch (e: Exception) {
            Log.e(tag, "Failed to query saved photos", e)
        }
        photos
    }
}
