package com.example.data.model

import java.io.File

data class EnhanceSettings(
    val upscale4k: Boolean = true,
    val faceRestore: Boolean = true,
    val mode: String = "auto", // "auto", "portrait", "landscape", "low_light"
    val fidelity: Float = 0.7f,
    val denoiseLevel: Int = 50,
    val autoEnhanceAfterCapture: Boolean = true
)

data class ImageDimensions(
    val width: Int,
    val height: Int
) {
    val aspectRatioString: String
        get() {
            val gcd = gcd(width, height)
            val w = width / gcd
            val h = height / gcd
            return if ((w == 4 && h == 3) || (w == 3 && h == 4)) "4:3"
            else if ((w == 16 && h == 9) || (w == 9 && h == 16)) "16:9"
            else if (w == 1 && h == 1) "1:1"
            else "${width}x${height}"
        }

    val megaPixels: String
        get() = String.format("%.1f MP", (width.toLong() * height.toLong()) / 1_000_000.0)

    private fun gcd(a: Int, b: Int): Int {
        var x = a
        var y = b
        while (y != 0) {
            val t = y
            y = x % y
            x = t
        }
        return if (x == 0) 1 else kotlin.math.abs(x)
    }
}

data class EnhanceSuccessResult(
    val originalFile: File,
    val enhancedFile: File,
    val originalDimensions: ImageDimensions,
    val enhancedDimensions: ImageDimensions,
    val is4k: Boolean,
    val providerUsed: String,
    val processingTimeMs: Long,
    val isSavedToGallery: Boolean = false,
    val savedGalleryUri: String? = null
)

data class SavedPhotoItem(
    val id: Long,
    val displayName: String,
    val contentUri: String,
    val dateAdded: Long,
    val width: Int,
    val height: Int,
    val sizeBytes: Long
)

data class BackendInfo(
    val name: String,
    val version: String,
    val provider: String,
    val maxUploadSizeMb: Int,
    val zeroRetention: Boolean,
    val isReachable: Boolean = false,
    val pingMs: Long = 0
)
