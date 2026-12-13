package lk.sihela.keyboard.ime

import android.graphics.Bitmap
import android.media.ExifInterface
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class PhotoOrientationTest {
    private fun jpeg(orientation: Int?): ByteArray {
        val f = File.createTempFile("photo", ".jpg")
        f.outputStream().use { Bitmap.createBitmap(40, 20, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.JPEG, 90, it) }
        if (orientation != null) ExifInterface(f.path).apply { setAttribute(ExifInterface.TAG_ORIENTATION, orientation.toString()); saveAttributes() }
        return f.readBytes().also { f.delete() }
    }

    @Test fun cameraPhotosAreTurnedUpright() {
        val bmp = Bitmap.createBitmap(40, 20, Bitmap.Config.ARGB_8888)
        val turned = KeyboardStyle.upright(bmp, jpeg(ExifInterface.ORIENTATION_ROTATE_90))
        assertEquals(20, turned.width)
        assertEquals(40, turned.height)
        val same = KeyboardStyle.upright(bmp, jpeg(null))
        assertEquals(40, same.width)
    }
}
