package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.ImageDimensions
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExampleRobolectricTest {

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("camera.ai@HH", appName)
    }

    @Test
    fun `test 4k aspect ratio preservation calculation`() {
        val landscapeDimensions = ImageDimensions(3840, 2160)
        assertEquals("16:9", landscapeDimensions.aspectRatioString)
        assertEquals("8.3 MP", landscapeDimensions.megaPixels)

        val photoDimensions = ImageDimensions(3840, 2880)
        assertEquals("4:3", photoDimensions.aspectRatioString)
        assertEquals("11.1 MP", photoDimensions.megaPixels)
    }
}
