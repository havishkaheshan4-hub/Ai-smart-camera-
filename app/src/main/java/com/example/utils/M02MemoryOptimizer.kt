package com.example.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import com.example.data.model.ImageDimensions
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream

/**
 * Memory Optimizer specifically tuned for Samsung Galaxy M02 (4GB RAM / MediaTek MT6739W).
 *
 * Prevents OutOfMemoryErrors (OOM) by:
 * 1. Inspecting image bounds without allocating pixel memory (inJustDecodeBounds).
 * 2. Downsampling high-resolution / 4K images for interactive UI and Before/After slider.
 * 3. Streaming all file I/O using buffered streams (16KB chunking) instead of loading byte arrays into RAM.
 * 4. Cleaning up temporary captures in app cache directory.
 */
object M02MemoryOptimizer {
    private const val TAG = "M02Optimizer"
    private const val MAX_DISPLAY_DIMENSION = 1920 // Sufficient for 720p/1080p display on M02

    /**
     * Reads image width & height without decoding pixel buffer into heap.
     */
    fun getImageDimensions(file: File): ImageDimensions {
        if (!file.exists() || file.length() == 0L) {
            return ImageDimensions(0, 0)
        }
        val options = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        BitmapFactory.decodeFile(file.absolutePath, options)
        return ImageDimensions(options.outWidth, options.outHeight)
    }

    /**
     * Safely decodes a bitmap sampled down to avoid exceeding Samsung Galaxy M02 heap limits.
     */
    fun decodeSampledBitmap(
        file: File,
        reqWidth: Int = MAX_DISPLAY_DIMENSION,
        reqHeight: Int = MAX_DISPLAY_DIMENSION
    ): Bitmap? {
        if (!file.exists() || file.length() == 0L) return null

        try {
            // First pass: inspect dimensions
            val options = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }
            BitmapFactory.decodeFile(file.absolutePath, options)

            // Calculate optimal inSampleSize (power of 2)
            options.inSampleSize = calculateInSampleSize(options, reqWidth, reqHeight)
            options.inJustDecodeBounds = false
            // Use RGB_565 for low memory devices where alpha is not needed
            options.inPreferredConfig = Bitmap.Config.RGB_565

            return BitmapFactory.decodeFile(file.absolutePath, options)
        } catch (oom: OutOfMemoryError) {
            Log.e(TAG, "OOM while decoding bitmap from ${file.name}. Triggering emergency GC.", oom)
            System.gc()
            // Retry with higher sample size
            return try {
                val emergencyOptions = BitmapFactory.Options().apply {
                    inSampleSize = 4
                    inPreferredConfig = Bitmap.Config.RGB_565
                }
                BitmapFactory.decodeFile(file.absolutePath, emergencyOptions)
            } catch (e: Throwable) {
                null
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error decoding bitmap from ${file.name}", e)
            return null
        }
    }

    private fun calculateInSampleSize(
        options: BitmapFactory.Options,
        reqWidth: Int,
        reqHeight: Int
    ): Int {
        val (height: Int, width: Int) = options.outHeight to options.outWidth
        var inSampleSize = 1

        if (height > reqHeight || width > reqWidth) {
            val halfHeight: Int = height / 2
            val halfWidth: Int = width / 2

            while (halfHeight / inSampleSize >= reqHeight && halfWidth / inSampleSize >= reqWidth) {
                inSampleSize *= 2
            }
        }
        return inSampleSize.coerceAtLeast(1)
    }

    /**
     * Streams data from an InputStream directly into a File without holding whole bytes in RAM.
     */
    fun streamToFile(input: InputStream, targetFile: File): Long {
        var totalBytes = 0L
        FileOutputStream(targetFile).use { output ->
            val buffer = ByteArray(16 * 1024) // 16KB buffer
            var bytesRead: Int
            while (input.read(buffer).also { bytesRead = it } != -1) {
                output.write(buffer, 0, bytesRead)
                totalBytes += bytesRead
            }
            output.flush()
        }
        return totalBytes
    }

    /**
     * Streams data from a File directly to an OutputStream.
     */
    fun streamFromFile(sourceFile: File, output: OutputStream): Long {
        var totalBytes = 0L
        FileInputStream(sourceFile).use { input ->
            val buffer = ByteArray(16 * 1024)
            var bytesRead: Int
            while (input.read(buffer).also { bytesRead = it } != -1) {
                output.write(buffer, 0, bytesRead)
                totalBytes += bytesRead
            }
            output.flush()
        }
        return totalBytes
    }

    /**
     * Cleans up aged temporary captures to conserve device flash storage.
     */
    fun cleanTempFiles(context: Context, maxAgeMinutes: Long = 60) {
        try {
            val cutoff = System.currentTimeMillis() - (maxAgeMinutes * 60 * 1000)
            context.cacheDir.listFiles()?.forEach { file ->
                if (file.name.startsWith("capture_") || file.name.startsWith("enhanced_") || file.name.startsWith("temp_")) {
                    if (file.lastModified() < cutoff) {
                        file.delete()
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Cache cleanup error: ${e.message}")
        }
    }
}
