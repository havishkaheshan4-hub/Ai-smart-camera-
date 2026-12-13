package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.CyanPrimary

/**
 * Interactive Before & After comparison slider.
 * Shows original image on left and AI Enhanced image on right with drag handle.
 */
@Composable
fun BeforeAfterSlider(
    originalBitmap: Bitmap?,
    enhancedBitmap: Bitmap?,
    modifier: Modifier = Modifier
) {
    var splitFraction by remember { mutableFloatStateOf(0.5f) }

    BoxWithConstraints(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color.Black)
            .clipToBounds()
            .pointerInput(Unit) {
                detectDragGestures { change, _ ->
                    change.consume()
                    val newFraction = change.position.x / size.width
                    splitFraction = newFraction.coerceIn(0.05f, 0.95f)
                }
            }
            .testTag("before_after_slider")
    ) {
        val widthPx = constraints.maxWidth.toFloat()
        val heightPx = constraints.maxHeight.toFloat()
        val splitX = widthPx * splitFraction

        val origImageBitmap = remember(originalBitmap) { originalBitmap?.asImageBitmap() }
        val enhImageBitmap = remember(enhancedBitmap) { enhancedBitmap?.asImageBitmap() }

        // Render both images with split clipping
        Canvas(modifier = Modifier.fillMaxSize()) {
            val canvasWidth = size.width
            val canvasHeight = size.height

            // 1. Draw Enhanced Image on the right side
            if (enhImageBitmap != null) {
                clipRect(left = splitX, top = 0f, right = canvasWidth, bottom = canvasHeight) {
                    drawImageScaled(enhImageBitmap, canvasWidth, canvasHeight)
                }
            }

            // 2. Draw Original Image on the left side
            if (origImageBitmap != null) {
                clipRect(left = 0f, top = 0f, right = splitX, bottom = canvasHeight) {
                    drawImageScaled(origImageBitmap, canvasWidth, canvasHeight)
                }
            }

            // 3. Draw Split Line
            drawLine(
                color = Color.White,
                start = Offset(splitX, 0f),
                end = Offset(splitX, canvasHeight),
                strokeWidth = 3.dp.toPx()
            )
        }

        // Circular Draggable Handle at center of split line
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = ((constraints.maxWidth * splitFraction) - 20.dp.value).dp.coerceAtLeast(0.dp))
                .size(40.dp)
                .clip(CircleShape)
                .background(Color.White)
                .testTag("slider_handle"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.CompareArrows,
                contentDescription = "Drag to compare before and after",
                tint = Color.Black,
                modifier = Modifier.size(24.dp)
            )
        }

        // "BEFORE" Badge (Left)
        Surface(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(12.dp),
            color = Color.Black.copy(alpha = 0.65f),
            shape = RoundedCornerShape(8.dp)
        ) {
            Text(
                text = "ORIGINAL",
                color = AmberAccent,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }

        // "AFTER" Badge (Right)
        Surface(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(12.dp),
            color = Color.Black.copy(alpha = 0.65f),
            shape = RoundedCornerShape(8.dp)
        ) {
            Text(
                text = "AI ENHANCED (4K)",
                color = CyanPrimary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }

        // Hint at bottom
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 8.dp),
            color = Color.Black.copy(alpha = 0.5f),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text(
                text = "◀ Drag slider to inspect fine detail ▶",
                color = Color.White.copy(alpha = 0.8f),
                fontSize = 11.sp,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawImageScaled(
    bitmap: ImageBitmap,
    targetWidth: Float,
    targetHeight: Float
) {
    val srcWidth = bitmap.width.toFloat()
    val srcHeight = bitmap.height.toFloat()

    // Fit inside canvas maintaining aspect ratio
    val srcRatio = srcWidth / srcHeight
    val dstRatio = targetWidth / targetHeight

    val dstW: Float
    val dstH: Float
    val offsetX: Float
    val offsetY: Float

    if (srcRatio > dstRatio) {
        dstW = targetWidth
        dstH = targetWidth / srcRatio
        offsetX = 0f
        offsetY = (targetHeight - dstH) / 2f
    } else {
        dstH = targetHeight
        dstW = targetHeight * srcRatio
        offsetX = (targetWidth - dstW) / 2f
        offsetY = 0f
    }

    drawImage(
        image = bitmap,
        srcOffset = IntOffset.Zero,
        srcSize = IntSize(bitmap.width, bitmap.height),
        dstOffset = IntOffset(offsetX.toInt(), offsetY.toInt()),
        dstSize = IntSize(dstW.toInt(), dstH.toInt())
    )
}
