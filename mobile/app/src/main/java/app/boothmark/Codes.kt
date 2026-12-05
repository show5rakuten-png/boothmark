package app.boothmark

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri

fun code(text: String): Bitmap {
    val bits = matrix(text)
    val pixels = IntArray(bits.width * bits.height) {
        if (bits[it % bits.width,it / bits.width]) 0xff10131d.toInt() else -1
    }
    return Bitmap.createBitmap(pixels,bits.width,bits.height,Bitmap.Config.ARGB_8888)
}
fun fromImage(resolver: ContentResolver, uri: Uri): String {
    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it,null,opts) }
    require(opts.outWidth > 0 && opts.outHeight > 0)
    while (maxOf(opts.outWidth,opts.outHeight) / opts.inSampleSize.coerceAtLeast(1) > 2400)
        opts.inSampleSize = opts.inSampleSize.coerceAtLeast(1) * 2
    opts.inJustDecodeBounds = false
    val image = resolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it,null,opts) }!!
    val w = image.width
    val h = image.height
    val pixels = IntArray(w*h)
    image.getPixels(pixels,0,w,0,0,w,h)
    return decodePixels(w,h,pixels)
}

