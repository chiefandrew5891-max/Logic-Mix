package com.akynex.logicmix.core.designsystem

import android.content.res.Resources
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Decoded artwork sized to what is actually shown. The PNG cards are about 1300 x 1200 px (about 6 MB decoded) but are shown
 * far smaller; decoding them at full size on the main thread, for every card at once, costs RAM, GC and frame time.
 * Here the bitmap is decoded off the main thread with `inSampleSize` so that it is never smaller than the displayed size
 * (no visible quality loss), and kept in a small LRU cache bounded by bytes.
 */
internal object SizedBitmaps {
    class Entry(val bitmap: ImageBitmap, val srcW: Int, val srcH: Int, val sample: Int)

    private val cache = object : LruCache<Int, Entry>(budgetBytes()) {
        override fun sizeOf(key: Int, value: Entry) = value.bitmap.width * value.bitmap.height * 4
    }

    private fun budgetBytes(): Int = (Runtime.getRuntime().maxMemory() / 8).coerceIn(8L shl 20, 48L shl 20).toInt()

    @Synchronized fun peek(id: Int): Entry? = cache.get(id)

    /** Releases decoded artwork under memory pressure; images are re-decoded on demand. */
    @Synchronized fun trim() = cache.evictAll()

    /** Header-only read: cheap, and gives the layout the same intrinsic size the full image would have. */
    private val boundsCache = java.util.concurrent.ConcurrentHashMap<Int, IntSize>()

    fun bounds(res: Resources, id: Int): IntSize = boundsCache.getOrPut(id) {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeResource(res, id, o)
        IntSize(o.outWidth.coerceAtLeast(1), o.outHeight.coerceAtLeast(1))
    }

    fun decode(res: Resources, id: Int, reqW: Int, reqH: Int): Entry? {
        val b = bounds(res, id)
        val sample = ImageSampling.sampleSize(b.width, b.height, reqW, reqH)
        peek(id)?.let { if (it.sample <= sample) return it }
        val o = BitmapFactory.Options().apply { inSampleSize = sample }
        val bmp = BitmapFactory.decodeResource(res, id, o) ?: return null
        return Entry(bmp.asImageBitmap(), b.width, b.height, sample).also { synchronized(this) { cache.put(id, it) } }
    }
}

private class SizedPainter(private val entry: SizedBitmaps.Entry?, private val intrinsic: IntSize) : Painter() {
    override val intrinsicSize: Size = Size(intrinsic.width.toFloat(), intrinsic.height.toFloat())

    override fun DrawScope.onDraw() {
        val e = entry ?: return
        drawImage(e.bitmap, dstOffset = IntOffset.Zero, dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()), filterQuality = FilterQuality.Medium)
    }
}

/** Drop-in for `Image(painterResource(id), ...)` with bitmap artwork; layout is identical (same intrinsic size). */
@Composable
fun SizedImage(
    id: Int,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Fit,
) {
    val res = LocalContext.current.resources
    val intrinsic = remember(id) { SizedBitmaps.peek(id)?.let { IntSize(it.srcW, it.srcH) } ?: SizedBitmaps.bounds(res, id) }
    var shown by remember(id) { mutableStateOf(SizedBitmaps.peek(id)) }
    var target by remember(id) { mutableStateOf(IntSize.Zero) }
    LaunchedEffect(id, target) {
        if (target.width <= 0 || target.height <= 0) return@LaunchedEffect
        val current = shown
        if (current != null && ImageSampling.sampleSize(intrinsic.width, intrinsic.height, target.width, target.height) >= current.sample) return@LaunchedEffect
        val e = withContext(Dispatchers.IO) { SizedBitmaps.decode(res, id, target.width, target.height) }
        if (e != null) shown = e
    }
    val painter = remember(shown, intrinsic) { SizedPainter(shown, intrinsic) }
    Image(painter, contentDescription, modifier.onSizeChanged { target = it }, contentScale = contentScale)
}
