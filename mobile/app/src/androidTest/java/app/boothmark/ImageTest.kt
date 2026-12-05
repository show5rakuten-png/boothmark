package app.boothmark

import android.graphics.Bitmap
import android.net.Uri
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test

class ImageTest {
    @Test fun generatedQrSurvivesPngImport() {
        val ctx=InstrumentationRegistry.getInstrumentation().targetContext
        val text="Boothmark QR transport test\n"+"abcd1234".repeat(50)
        val file=File(ctx.cacheDir,"transport.png")
        try {
            file.outputStream().use { code(text).compress(Bitmap.CompressFormat.PNG,100,it) }
            assertEquals(text,fromImage(ctx.contentResolver,Uri.fromFile(file)))
        } finally { file.delete() }
    }
}

