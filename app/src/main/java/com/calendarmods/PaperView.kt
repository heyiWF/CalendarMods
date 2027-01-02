package com.calendarmods

import android.graphics.Bitmap
import android.graphics.Rect
import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.min
import kotlin.math.roundToInt

/** Page and table are kept at their natural aspect ratios even in split-screen and landscape. */
internal data class Placement(val width: Float, val height: Float, val split: Int) {
    fun limit(pan: Offset, factor: Float, bounds: IntSize): Offset {
        val dx = ((width * factor - bounds.width) / 2f).coerceAtLeast(0f)
        val dy = ((height * factor - bounds.height) / 2f).coerceAtLeast(0f)
        return Offset(pan.x.coerceIn(-dx, dx), pan.y.coerceIn(-dy, dy))
    }
}

internal fun placement(space: IntSize, inset: Float, day: Leaf?): Placement {
    val width = (space.width - 2 * inset).coerceAtLeast(1f)
    val height = (space.height - 2 * inset).coerceAtLeast(1f)
    val split = if (day != null && width > height * 1.42f) {
        if (day.spring) 895 else TABLE_TOP + 8
    } else 0
    val aspect = if (split > 0) 2f * PAGE_WIDTH / split else PAGE_WIDTH.toFloat() / PAGE_HEIGHT
    val fit = min(width, height * aspect)
    return Placement(fit, fit / aspect, split)
}

@Composable
internal fun PaperView(
    shop: PrintShop,
    day: Leaf?,
    full: Boolean,
    active: Boolean,
    reset: Int,
    onZoom: (Boolean) -> Unit,
    onTap: () -> Unit,
    onRead: () -> Unit,
    onFirstPage: () -> Unit,
) {
    var size by remember { mutableStateOf(IntSize.Zero) }
    var scale by remember(reset, day) { mutableFloatStateOf(1f) }
    var pan by remember(reset, day) { mutableStateOf(Offset.Zero) }
    val gap = with(androidx.compose.ui.platform.LocalDensity.current) { if (full) 0f else 9.dp.toPx() }
    val frame = remember(size, gap, day) { placement(size, gap, day) }
    val center = Offset(size.width / 2f, size.height / 2f)
    val width = (frame.width / if (frame.split == 0) 1 else 2).roundToInt()
    val base = width.coerceIn(840, 1640)
    val enlarged = scale > 1.14f && active
    val resolution = if (enlarged) (base * 2).coerceIn(1950, 2800) else base
    val image by produceState<Bitmap?>(null, shop, day, resolution, width > 1) {
        if (width > 1) value = withContext(Dispatchers.Default) { shop.print(day, resolution) }
    }
    val currentReady by rememberUpdatedState(onFirstPage)
    LaunchedEffect(active, image) { if (active && image != null) currentReady() }
    LaunchedEffect(active, size, reset) {
        if (!active || scale <= 1f) {
            scale = 1f
            pan = Offset.Zero
            if (active) onZoom(false)
        } else {
            pan = frame.limit(pan, scale, size)
        }
    }

    fun changeZoom(newScale: Float, focus: Offset, delta: Offset = Offset.Zero) {
        val next = newScale.coerceIn(1f, 5f)
        val shift = focus - center
        pan = frame.limit((pan - shift) * (next / scale) + shift + delta, next, size)
        scale = next
        onZoom(next > 1f)
    }
    val transform = rememberTransformableState { centroid, factor, delta, _ ->
        changeZoom(scale * factor, if (centroid == Offset.Unspecified) center else centroid, delta)
    }
    val tapped by rememberUpdatedState(onTap)
    val read by rememberUpdatedState(onRead)
    val paint = remember { android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG) }
    Box(Modifier.fillMaxSize().clipToBounds(), contentAlignment = Alignment.Center) {
        Canvas(
            Modifier.fillMaxSize()
                .testTag(if (active && image != null) "paper-" + (day?.ordinal ?: "century") else "adjacent-page")
                .onSizeChanged { size = it }
                .semantics {
                    contentDescription = day?.let { it.label + "，" + it.lunar + "，" + it.caption } ?: "丁未年2027百岁图"
                    stateDescription = if (scale > 1f) "已放大" else "整页"
                    onClick(if (full) "显示工具栏" else "全屏阅读") { tapped(); true }
                    onLongClick("阅读文字") { read(); true }
                    customActions = listOf(CustomAccessibilityAction(if (scale > 1) "还原" else "放大") {
                        changeZoom(if (scale > 1) 1f else 2.4f, center)
                        true
                    })
                }
                .pointerInput(frame, reset, day) {
                    detectTapGestures(
                        onTap = { if (scale > 1f) changeZoom(1f, it) else tapped() },
                        onDoubleTap = { changeZoom(if (scale > 1f) 1f else 2.45f, it) },
                        onLongPress = { read() },
                    )
                }
                .transformable(transform, canPan = { scale > 1f }),
        ) {
            val bitmap = image ?: return@Canvas
            val left = center.x + pan.x - frame.width * scale / 2
            val top = center.y + pan.y - frame.height * scale / 2
            val w = frame.width * scale
            val h = frame.height * scale
            val split = frame.split
            fun piece(x: Float, y: Float, width: Float, height: Float, first: Int, last: Int) {
                val gapPx = 2.dp.toPx()
                if (!full && scale == 1f) {
                    repeat(4) { i ->
                        val d = gapPx * (4 - i) / 2f
                        drawRect(Color(0x0A533923), Offset(x - d, y), Size(width + 2 * d, height + d * 1.7f))
                    }
                    drawRect(Color(0xfffaf7ee), Offset(x + gapPx, y + gapPx * 1.6f), Size(width - gapPx * 2, height))
                    drawRect(Color(0xffd6cbb8), Offset(x, y + height), Size(width, gapPx * .43f))
                }
                drawIntoCanvas {
                    it.nativeCanvas.drawBitmap(
                        bitmap, Rect(0, first, bitmap.width, last), RectF(x, y, x + width, y + height), paint,
                    )
                }
            }
            if (split == 0) {
                piece(left, top, w, h, 0, bitmap.height)
            } else {
                val boundary = (bitmap.height * split.toFloat() / PAGE_HEIGHT).roundToInt()
                val halfWidth = w * .496f
                val first = halfWidth * split / PAGE_WIDTH
                val second = halfWidth * (PAGE_HEIGHT - split) / PAGE_WIDTH
                piece(left, top + (h - first) / 2f, halfWidth, first, 0, boundary)
                piece(left + w - halfWidth, top + (h - second) / 2f, halfWidth, second, boundary, bitmap.height)
            }
        }
    }
}
