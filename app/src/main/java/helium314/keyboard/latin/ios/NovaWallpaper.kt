// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.ios

import android.content.Context
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.Drawable
import androidx.annotation.DrawableRes
import helium314.keyboard.latin.R
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.prefs
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * NovaType wallpapers: bundled artwork or a gallery image, drawn centre-cropped with a
 * user-selected position, darkness and blur. Processing happens once per cached drawable.
 */
object NovaWallpaper {
    const val KEY_GALLERY = "gallery"
    const val KEY_NONE = "none"

    /** ordered ids used by the wallpaper picker */
    val BUNDLED_IDS = listOf("emerald", "neon", "ocean", "purple", "dark", "black")

    @JvmStatic
    fun create(context: Context, night: Boolean): Drawable? {
        val prefs = context.prefs()
        val key = prefs.getString(Settings.PREF_NOVA_WALLPAPER, Defaults.PREF_NOVA_WALLPAPER) ?: Defaults.PREF_NOVA_WALLPAPER
        if (key == KEY_NONE) return null

        val source = if (key == KEY_GALLERY) decodeGalleryImage(context, night) else decodeBundled(context.resources, key)
        source ?: return null

        val dim = prefs.getFloat(Settings.PREF_NOVA_WALLPAPER_DIM, Defaults.PREF_NOVA_WALLPAPER_DIM).coerceIn(0f, 0.85f)
        val blur = prefs.getFloat(Settings.PREF_NOVA_WALLPAPER_BLUR, Defaults.PREF_NOVA_WALLPAPER_BLUR).coerceIn(0f, 1f)
        val offsetX = prefs.getFloat(Settings.PREF_NOVA_WALLPAPER_OFFSET_X, Defaults.PREF_NOVA_WALLPAPER_OFFSET_X).coerceIn(0f, 1f)
        val offsetY = prefs.getFloat(Settings.PREF_NOVA_WALLPAPER_OFFSET_Y, Defaults.PREF_NOVA_WALLPAPER_OFFSET_Y).coerceIn(0f, 1f)
        val zoom = prefs.getFloat(Settings.PREF_NOVA_WALLPAPER_ZOOM, Defaults.PREF_NOVA_WALLPAPER_ZOOM).coerceIn(1f, 2f)

        val processed = if (blur > 0.01f) blur(source, blur) else source
        return NovaWallpaperDrawable(processed, offsetX, offsetY, zoom, dim)
    }

    @DrawableRes
    fun bundledResource(id: String): Int = when (id) {
        "emerald" -> R.drawable.nova_wallpaper_emerald
        "neon" -> R.drawable.nova_wallpaper_neon
        "ocean" -> R.drawable.nova_wallpaper_ocean
        "purple" -> R.drawable.nova_wallpaper_purple
        "dark" -> R.drawable.nova_wallpaper_dark
        "black" -> R.drawable.nova_wallpaper_black
        else -> 0
    }

    /**
     * A wallpaper decoded for a settings preview or picker tile, downsampled to roughly
     * [reqWidth] x [reqHeight]. Keeps large gallery photos from being decoded at full resolution
     * just to draw a thumbnail.
     */
    @JvmStatic
    fun decodePreview(context: Context, key: String, reqWidth: Int, reqHeight: Int): Bitmap? {
        val decoded = if (key == KEY_GALLERY) {
            val file = galleryFile(context) ?: return null
            decodeSampledFile(file, reqWidth, reqHeight)
        } else {
            try {
                decodeSampledResource(context.resources, bundledResource(key), reqWidth, reqHeight)
            } catch (e: Throwable) {
                null
            }
        } ?: return null
        return scaleToCover(decoded, reqWidth, reqHeight)
    }

    /** Shrinks a decoded image so it covers the requested box, never enlarging it. */
    private fun scaleToCover(source: Bitmap, reqWidth: Int, reqHeight: Int): Bitmap {
        if (reqWidth <= 0 || reqHeight <= 0) return source
        val scale = max(reqWidth.toFloat() / source.width, reqHeight.toFloat() / source.height)
        if (scale >= 1f) return source
        val width = max(1, (source.width * scale).roundToInt())
        val height = max(1, (source.height * scale).roundToInt())
        val result = Bitmap.createScaledBitmap(source, width, height, true)
        if (result !== source) source.recycle()
        return result
    }

    /** The same cheap downsample/upsample blur the keyboard uses, for the preview image. */
    @JvmStatic
    fun blurPreview(source: Bitmap, amount: Float): Bitmap =
        if (amount <= 0.01f) source else try {
            blur(source, amount)
        } catch (e: Throwable) {
            source
        }

    /** Whether [file] still contains an image; uses bounds only, so huge photos cannot exhaust memory. */
    @JvmStatic
    fun isDecodableImage(file: File): Boolean = try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        bounds.outWidth > 0 && bounds.outHeight > 0
    } catch (e: Throwable) {
        false
    }

    private fun decodeBundled(resources: Resources, id: String): Bitmap? {
        val resId = bundledResource(id)
        if (resId == 0) return null
        return try {
            BitmapFactory.decodeResource(resources, resId)
        } catch (e: Throwable) {
            null
        }
    }

    /** The gallery file the picker wrote; older night/landscape files are fallbacks for existing installs. */
    private fun galleryFile(context: Context): File? {
        val landscape = context.resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
        val night = (context.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES
        val candidates = buildList {
            // the NovaType picker always writes the portrait/day file; read it first so a new
            // import is not shadowed by an older Glasskey night or landscape image
            add(Settings.getCustomBackgroundFile(context, false, false))
            add(Settings.getCustomBackgroundFile(context, night, landscape))
            if (landscape) add(Settings.getCustomBackgroundFile(context, night, false))
            add(Settings.getCustomBackgroundFile(context, !night, landscape))
        }
        return candidates.firstOrNull { it.isFile }
    }

    private fun decodeGalleryImage(context: Context, night: Boolean): Bitmap? {
        val landscape = context.resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
        val candidates = buildList {
            add(Settings.getCustomBackgroundFile(context, false, false))
            add(Settings.getCustomBackgroundFile(context, night, landscape))
            if (landscape) add(Settings.getCustomBackgroundFile(context, night, false))
            add(Settings.getCustomBackgroundFile(context, !night, landscape))
        }
        val file: File = candidates.firstOrNull { it.isFile } ?: return null
        val width = context.resources.displayMetrics.widthPixels
        // the keyboard is never screen-height, so a square target avoids decoding a huge photo at full size
        return decodeSampledFile(file, width, width)
    }

    private fun decodeSampledFile(file: File, reqWidth: Int, reqHeight: Int): Bitmap? = try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        val options = BitmapFactory.Options().apply { inSampleSize = sampleSize(bounds, reqWidth, reqHeight) }
        BitmapFactory.decodeFile(file.absolutePath, options)
    } catch (e: Throwable) {
        null
    }

    private fun decodeSampledResource(resources: Resources, @DrawableRes resId: Int, reqWidth: Int, reqHeight: Int): Bitmap? {
        if (resId == 0) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeResource(resources, resId, bounds)
        val options = BitmapFactory.Options().apply { inSampleSize = sampleSize(bounds, reqWidth, reqHeight) }
        return BitmapFactory.decodeResource(resources, resId, options)
    }

    /** Largest power-of-two downsample that still covers the requested size. */
    private fun sampleSize(bounds: BitmapFactory.Options, reqWidth: Int, reqHeight: Int): Int {
        val width = bounds.outWidth
        val height = bounds.outHeight
        if (width <= 0 || height <= 0 || reqWidth <= 0 || reqHeight <= 0) return 1
        var sample = 1
        while (width / (sample * 2) >= reqWidth && height / (sample * 2) >= reqHeight) sample *= 2
        return sample
    }

    /** Removes every stored gallery variant, including files left by older Glasskey versions. */
    @JvmStatic
    fun deleteGalleryFiles(context: Context) {
        for (night in booleanArrayOf(false, true)) {
            for (landscape in booleanArrayOf(false, true)) {
                runCatching { Settings.getCustomBackgroundFile(context, night, landscape).delete() }
            }
        }
    }

    /** cheap, allocation-bounded blur: downsample then upsample with bilinear filtering */
    private fun blur(source: Bitmap, amount: Float): Bitmap {
        val factor = 2f + amount * 18f
        val smallWidth = max(1, (source.width / factor).roundToInt())
        val smallHeight = max(1, (source.height / factor).roundToInt())
        val small = Bitmap.createScaledBitmap(source, smallWidth, smallHeight, true)
        val result = Bitmap.createScaledBitmap(small, source.width, source.height, true)
        if (small !== result) small.recycle()
        return result
    }
}

private class NovaWallpaperDrawable(
    private val bitmap: Bitmap,
    private val offsetX: Float,
    private val offsetY: Float,
    private val zoom: Float,
    private val dim: Float,
) : Drawable() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val dimPaint = Paint()
    private val dest = Rect()

    override fun draw(canvas: Canvas) {
        val bounds = bounds
        if (bounds.isEmpty || bitmap.isRecycled) return

        // fill the view (centre-crop), shifted by the user's position preference
        val scale = max(bounds.width().toFloat() / bitmap.width, bounds.height().toFloat() / bitmap.height) * zoom
        val scaledWidth = (bitmap.width * scale).roundToInt()
        val scaledHeight = (bitmap.height * scale).roundToInt()
        val left = bounds.left + ((bounds.width() - scaledWidth) * offsetX).roundToInt()
        val top = bounds.top + ((bounds.height() - scaledHeight) * offsetY).roundToInt()
        dest.set(left, top, left + scaledWidth, top + scaledHeight)
        canvas.drawBitmap(bitmap, null, dest, paint)

        if (dim > 0.001f) {
            dimPaint.color = Color.argb((dim * 255).roundToInt(), 0, 0, 0)
            canvas.drawRect(bounds, dimPaint)
        }
    }

    override fun setAlpha(alpha: Int) {
        paint.alpha = alpha
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        paint.colorFilter = colorFilter
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
