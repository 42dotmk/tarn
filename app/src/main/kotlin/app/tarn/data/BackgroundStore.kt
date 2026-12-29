package app.tarn.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ColorSpace
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.scale
import app.tarn.core.GreyGrid
import app.tarn.core.boxBlur
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A background picture, the same picture frosted, and how bright each is where. */
class Backdrop(val image: ImageBitmap, val frosted: ImageBitmap, val greys: GreyGrid, val frostedGreys: GreyGrid)

/** Keeps Tarn's own copy of the chosen picture, so it survives the original being moved or deleted. */
class BackgroundStore(private val context: Context) {
    private val folder = File(context.filesDir, "background")

    /** Copies the picture in at screen size and returns its file name, or null if it can't be read. */
    suspend fun import(source: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) decode(source) else decodeLegacy(source)
            folder.mkdirs()
            val name = "${System.currentTimeMillis()}.jpg"
            val target = File(folder, name)
            val saved = target.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 92, it) }
            if (!saved) {
                target.delete()
                error("Could not save the picture")
            }
            name
        }.onFailure { Log.w("Tarn", "Could not import the picture", it) }.getOrNull()
    }

    /** Deletes every stored picture but [name]. Call once the settings point at it. */
    suspend fun keepOnly(name: String) = withContext(Dispatchers.IO) {
        folder.listFiles().orEmpty().filter { it.name != name }.forEach { it.delete() }
    }

    suspend fun load(name: String): Backdrop? = withContext(Dispatchers.IO) {
        val bitmap = BitmapFactory.decodeFile(File(folder, name).path) ?: return@withContext null
        backdropOf(bitmap)
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun decode(source: Uri): Bitmap =
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, source)) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.setTargetColorSpace(ColorSpace.get(ColorSpace.Named.SRGB))
            val scale = MAX_SIDE / max(info.size.width, info.size.height).toFloat()
            if (scale < 1f) decoder.setTargetSize(scaled(info.size.width, scale), scaled(info.size.height, scale))
        }

    private fun decodeLegacy(source: Uri): Bitmap {
        fun <T> open(read: (java.io.InputStream) -> T): T =
            checkNotNull(context.contentResolver.openInputStream(source)) { "Nothing to read" }.use(read)
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        open { BitmapFactory.decodeStream(it, null, options) }
        val side = max(options.outWidth, options.outHeight)
        options.inJustDecodeBounds = false
        options.inSampleSize = 1
        while (side / (options.inSampleSize * 2) >= MAX_SIDE) options.inSampleSize *= 2
        val bitmap = checkNotNull(open { BitmapFactory.decodeStream(it, null, options) }) { "Not a picture" }
        val degrees = when (open { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, 0) }) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, Matrix().apply { postRotate(degrees) }, true)
    }

    private fun scaled(side: Int, scale: Float) = (side * scale).roundToInt().coerceAtLeast(1)

    companion object {
        private const val MAX_SIDE = 2400

        /** Blurred this small, the picture also needs little memory. It is smooth enough to be stretched back up. */
        private const val FROSTED_SIDE = 160
        private const val FROSTED_RADIUS = 5
        private const val GRID = 48

        fun backdropOf(bitmap: Bitmap): Backdrop {
            val frosted = frost(bitmap)
            return Backdrop(bitmap.asImageBitmap(), frosted.asImageBitmap(), greysOf(bitmap), greysOf(frosted))
        }

        private fun frost(bitmap: Bitmap): Bitmap {
            val scale = minOf(1f, FROSTED_SIDE / max(bitmap.width, bitmap.height).toFloat())
            val width = (bitmap.width * scale).roundToInt().coerceAtLeast(1)
            val height = (bitmap.height * scale).roundToInt().coerceAtLeast(1)
            val pixels = IntArray(width * height)
            bitmap.scale(width, height).getPixels(pixels, 0, width, 0, 0, width, height)
            boxBlur(pixels, width, height, FROSTED_RADIUS)
            return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
        }

        private fun greysOf(bitmap: Bitmap): GreyGrid {
            val pixels = IntArray(GRID * GRID)
            bitmap.scale(GRID, GRID).getPixels(pixels, 0, GRID, 0, 0, GRID, GRID)
            val greys = FloatArray(pixels.size) { i ->
                val p = pixels[i]
                (0.2126f * (p shr 16 and 0xFF) + 0.7152f * (p shr 8 and 0xFF) + 0.0722f * (p and 0xFF)) / 255f
            }
            return GreyGrid(greys, GRID, bitmap.width / bitmap.height.toFloat())
        }
    }
}
