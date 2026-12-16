/*
 * Copyright (C) 2026 The AviumUI Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.avium.lockscreenedit.edit

import android.app.WallpaperManager
import android.content.Context
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.system.Os
import android.system.OsConstants
import android.util.LruCache
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.avium.lockscreenedit.R

enum class ClockColorTarget {
    Hour,
    Minute,
    Day,
    Dot,
}

object LockscreenStyleMeta {
    private val COLON_STYLES = setOf(8, 10, 11, 12, 13, 14, 15, 16, 18)

    fun supportsColon(styleId: Int): Boolean = styleId in COLON_STYLES

    fun usesBlurredWallpaper(styleId: Int): Boolean = styleId == 18

    /**
     * Groups closely related styles (e.g. normal-tall vs ultra-stretched, stacked vs aligned,
     * and the 6 Apple font variants) so users can seamlessly compare & switch variants inside
     * the customizer without losing their chosen colors.
     */
    fun variantFamily(styleId: Int): List<Int> = when (styleId) {
        1, 2 -> listOf(1, 2)
        5, 6 -> listOf(5, 6)
        in 11..16 -> listOf(11, 12, 13, 14, 15, 16)
        else -> emptyList()
    }

    /** Semantic short label for variant controls (e.g. Tall vs Extra Tall, Stacked vs Aligned). */
    fun variantLabelRes(styleId: Int): Int? = when (styleId) {
        1 -> R.string.variant_layout_stacked
        2 -> R.string.variant_layout_aligned
        5 -> R.string.variant_tall_standard
        6 -> R.string.variant_tall_extra
        else -> null
    }
}

private object WallpaperBitmapCache {
    @Volatile
    var cachedId: Int = Int.MIN_VALUE

    @Volatile
    var cachedBitmap: ImageBitmap? = null
}

/**
 * Loads the user's actual current lockscreen wallpaper off the main thread (downsampled for low
 * memory footprint and cached by wallpaper ID), returning null if unavailable so callers fall back
 * cleanly to setting_bg.
 */
@Composable
fun rememberLockscreenWallpaperBitmap(): ImageBitmap? {
    val context = LocalContext.current
    var bitmap by remember { mutableStateOf(WallpaperBitmapCache.cachedBitmap) }

    LaunchedEffect(context) {
        val loaded = withContext(Dispatchers.IO) {
            runCatching {
                val wm = WallpaperManager.getInstance(context)
                val lockId = wm.getWallpaperId(WallpaperManager.FLAG_LOCK)
                val sysId = wm.getWallpaperId(WallpaperManager.FLAG_SYSTEM)
                val effectiveId = if (lockId >= 0) lockId else sysId
                if (effectiveId >= 0 &&
                    effectiveId == WallpaperBitmapCache.cachedId &&
                    WallpaperBitmapCache.cachedBitmap != null
                ) {
                    return@runCatching WallpaperBitmapCache.cachedBitmap
                }

                val pfd = wm.getWallpaperFile(WallpaperManager.FLAG_LOCK)
                    ?: wm.getWallpaperFile(WallpaperManager.FLAG_SYSTEM)
                val decoded = pfd?.use { descriptor ->
                    val fd = descriptor.fileDescriptor
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFileDescriptor(fd, null, bounds)
                    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@use null

                    // Rewind FD back to offset 0 before actual pixel decode
                    Os.lseek(fd, 0L, OsConstants.SEEK_SET)

                    val maxDim = max(bounds.outWidth, bounds.outHeight)
                    var sample = 1
                    while (maxDim / sample > 1440) {
                        sample *= 2
                    }
                    val opts = BitmapFactory.Options().apply {
                        inSampleSize = sample
                        inPreferredConfig = Bitmap.Config.RGB_565
                    }
                    BitmapFactory.decodeFileDescriptor(fd, null, opts)?.asImageBitmap()
                }
                if (decoded != null && effectiveId >= 0) {
                    WallpaperBitmapCache.cachedId = effectiveId
                    WallpaperBitmapCache.cachedBitmap = decoded
                }
                decoded
            }.getOrNull()
        }
        if (loaded != null) {
            bitmap = loaded
        }
    }
    return bitmap
}

private data class DigitAssetSet(
    val digits: List<ImageBitmap?>,
    val colon: ImageBitmap? = null,
    val aspectRatio: Float = 0.65f,
)

/**
 * Loads the real lockscreen digit drawables and fonts directly from SystemUI so the customizer
 * preview matches the actual lockscreen pixel-for-pixel, with graceful fallbacks if unavailable.
 */
private object SystemUiAssetCache {
    private const val SYSTEMUI_PKG = "com.android.systemui"
    private const val MAX_BITMAP_CACHE_KB = 10 * 1024
    private const val MAX_DIGIT_SET_CACHE_ENTRIES = 3

    private val bitmapCache = object : LruCache<String, Bitmap>(MAX_BITMAP_CACHE_KB) {
        override fun sizeOf(key: String, value: Bitmap): Int =
            (value.allocationByteCount / 1024).coerceAtLeast(1)
    }
    private val digitSetCache = LruCache<Int, DigitAssetSet>(MAX_DIGIT_SET_CACHE_ENTRIES)
    private val fontCache = HashMap<String, FontFamily?>()

    @Volatile
    private var cachedSysUiContext: Context? = null

    fun peekDigitSet(styleId: Int): DigitAssetSet? = digitSetCache.get(styleId)

    fun peekFontFamily(fontName: String): FontFamily? = synchronized(fontCache) {
        fontCache[fontName]
    }

    fun peekDrawableBitmap(drawableName: String, maxSidePx: Int = 360): ImageBitmap? =
        bitmapCache.get("$drawableName@$maxSidePx")?.asImageBitmap()

    private fun getSysUiContext(context: Context): Context? {
        cachedSysUiContext?.let { return it }
        return try {
            context.applicationContext
                .createPackageContext(SYSTEMUI_PKG, Context.CONTEXT_IGNORE_SECURITY)
                .also { cachedSysUiContext = it }
        } catch (_: Exception) {
            null
        }
    }

    fun loadDrawableBitmap(context: Context, drawableName: String, maxSidePx: Int = 360): ImageBitmap? {
        val key = "$drawableName@$maxSidePx"
        bitmapCache.get(key)?.let { return it.asImageBitmap() }
        val sysUi = getSysUiContext(context) ?: return null
        val res = sysUi.resources
        val id = res.getIdentifier(drawableName, "drawable", SYSTEMUI_PKG)
        val result = if (id != 0) {
            try {
                val drawable = res.getDrawable(id, sysUi.theme)
                drawable?.let { renderDrawableToBitmap(it, maxSidePx) }
            } catch (_: Exception) {
                null
            }
        } else {
            null
        }
        if (result != null) {
            bitmapCache.put(key, result)
        }
        return result?.asImageBitmap()
    }

    fun loadFontFamily(context: Context, fontName: String): FontFamily? {
        synchronized(fontCache) {
            if (fontCache.containsKey(fontName)) return fontCache[fontName]
        }
        val sysUi = getSysUiContext(context) ?: return null
        val res = sysUi.resources
        val id = res.getIdentifier(fontName, "font", SYSTEMUI_PKG)
        val result = if (id != 0) {
            try {
                val tf: Typeface? = res.getFont(id)
                tf?.let { FontFamily(it) }
            } catch (_: Resources.NotFoundException) {
                null
            } catch (_: Exception) {
                null
            }
        } else {
            null
        }
        synchronized(fontCache) {
            fontCache[fontName] = result
        }
        return result
    }

    fun loadDigitSet(context: Context, styleId: Int): DigitAssetSet? {
        digitSetCache.get(styleId)?.let { return it }
        val names: List<String>
        var colonName: String? = null
        var defaultRatio = 0.65f

        when (styleId) {
            1, 2 -> {
                names = (0..9).map { "clock_bigboom_0$it" }
                defaultRatio = 0.68f
            }
            5 -> {
                names = (0..9).map { "thin_baa_$it" }
                defaultRatio = 94f / 340f
            }
            6 -> {
                names = (0..9).map { "moremorethin_$it" }
                defaultRatio = 117f / 450f
            }
            8 -> {
                names = (0..9).map { "normaltime_$it" }
                colonName = "normaltime_colon"
                defaultRatio = 55f / 84f
            }
            9 -> {
                names = (0..9).map { "runrun_clock_$it" }
                defaultRatio = 187f / 184f
            }
            11 -> {
                names = (0..9).map { "avium_guo_type1_$it" }
                colonName = "avium_guo_type1_dot"
                defaultRatio = 0.68f
            }
            12 -> {
                names = (0..9).map { "avium_guo_type2_$it" }
                colonName = "avium_guo_type2_dot"
                defaultRatio = 0.68f
            }
            13 -> {
                names = (0..9).map { "avium_guo_type3_$it" }
                colonName = "avium_guo_type3_dot"
                defaultRatio = 0.68f
            }
            14 -> {
                names = (0..9).map { "avium_guo_type4_$it" }
                colonName = "avium_guo_type4_dot"
                defaultRatio = 0.68f
            }
            15 -> {
                names = (0..9).map { "avium_guo_type5_$it" }
                colonName = "avium_guo_type5_dot"
                defaultRatio = 0.68f
            }
            16 -> {
                names = (0..9).map { "avium_guo_type6_$it" }
                colonName = "avium_guo_type5_dot"
                defaultRatio = 0.68f
            }
            else -> return null
        }

        val bitmaps = names.map { loadDrawableBitmap(context, it) }
        val colon = colonName?.let { loadDrawableBitmap(context, it) }
        val sample = bitmaps.firstOrNull { it != null }
        val computedRatio = if (sample != null && sample.height > 0) {
            sample.width.toFloat() / sample.height.toFloat()
        } else {
            defaultRatio
        }
        val assetSet = DigitAssetSet(
            digits = bitmaps,
            colon = colon,
            aspectRatio = computedRatio,
        )
        digitSetCache.put(styleId, assetSet)
        return assetSet
    }

    private fun renderDrawableToBitmap(drawable: Drawable, maxSidePx: Int): Bitmap {
        val iw = drawable.intrinsicWidth.takeIf { it > 0 } ?: 180
        val ih = drawable.intrinsicHeight.takeIf { it > 0 } ?: 240
        val scale = maxSidePx.toFloat() / max(iw, ih).toFloat()
        val targetW = (iw * scale).roundToInt().coerceAtLeast(1)
        val targetH = (ih * scale).roundToInt().coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, targetW, targetH)
        drawable.draw(canvas)
        return bitmap
    }
}

@Composable
private fun rememberAsyncDigitSet(styleId: Int): DigitAssetSet? {
    val context = LocalContext.current
    val initial = remember(styleId) { SystemUiAssetCache.peekDigitSet(styleId) }
    val state by produceState(initialValue = initial, key1 = context, key2 = styleId) {
        if (value == null) {
            value = withContext(Dispatchers.IO) {
                SystemUiAssetCache.loadDigitSet(context, styleId)
            }
        }
    }
    return state
}

@Composable
private fun rememberAsyncSystemUiFont(fontName: String, fallback: FontFamily): FontFamily {
    val context = LocalContext.current
    val initial = remember(fontName) { SystemUiAssetCache.peekFontFamily(fontName) }
    val state by produceState(initialValue = initial, key1 = context, key2 = fontName) {
        if (value == null) {
            value = withContext(Dispatchers.IO) {
                SystemUiAssetCache.loadFontFamily(context, fontName)
            }
        }
    }
    return state ?: fallback
}

@Composable
private fun rememberAsyncSystemUiBitmap(drawableName: String, maxSidePx: Int = 420): ImageBitmap? {
    val context = LocalContext.current
    val initial = remember(drawableName, maxSidePx) {
        SystemUiAssetCache.peekDrawableBitmap(drawableName, maxSidePx)
    }
    val state by produceState(initialValue = initial, key1 = context, key2 = drawableName) {
        if (value == null) {
            value = withContext(Dispatchers.IO) {
                SystemUiAssetCache.loadDrawableBitmap(context, drawableName, maxSidePx)
            }
        }
    }
    return state
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LiveLockscreenStylePreview(
    styleId: Int,
    calendar: Calendar,
    localizedDate: String,
    hourColor: Color,
    minuteColor: Color,
    dayColor: Color,
    dotColor: Color,
    isBlurEnabled: Boolean,
    activeTarget: ClockColorTarget?,
    onSelectTarget: (ClockColorTarget) -> Unit,
    modifier: Modifier = Modifier,
) {
    val fastSpatialFloat = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    val fastEffectsFloat = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    val glassAlpha by animateFloatAsState(
        targetValue = if (isBlurEnabled) 0.58f else 1f,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "previewGlassAlpha",
    )

    val effectiveHour = if (isBlurEnabled) Color.White.copy(alpha = glassAlpha) else hourColor
    val effectiveMinute = if (isBlurEnabled) Color.White.copy(alpha = glassAlpha) else minuteColor
    val effectiveDot = if (isBlurEnabled) Color.White.copy(alpha = glassAlpha) else dotColor
    val effectiveDay = dayColor

    AnimatedContent(
        targetState = styleId,
        transitionSpec = {
            (fadeIn(fastEffectsFloat) +
                scaleIn(initialScale = 0.94f, animationSpec = fastSpatialFloat)) togetherWith
                (fadeOut(fastEffectsFloat) +
                    scaleOut(targetScale = 0.96f, animationSpec = fastSpatialFloat))
        },
        modifier = modifier,
        label = "liveClockStylePreview",
    ) { currentStyleId ->
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            val h = maxHeight
            val w = maxWidth
            val hour = calendar.get(Calendar.HOUR_OF_DAY)
            val minute = calendar.get(Calendar.MINUTE)
            val h1 = hour / 10
            val h2 = hour % 10
            val m1 = minute / 10
            val m2 = minute % 10

            when (currentStyleId) {
                1 -> BigBoomPreview(
                    w = w,
                    h = h,
                    h1 = h1,
                    h2 = h2,
                    m1 = m1,
                    m2 = m2,
                    dateText = localizedDate,
                    hourColor = effectiveHour,
                    minuteColor = effectiveMinute,
                    dayColor = effectiveDay,
                    activeTarget = activeTarget,
                    onSelectTarget = onSelectTarget,
                )

                2 -> SmallCutePreview(
                    w = w,
                    h = h,
                    h1 = h1,
                    h2 = h2,
                    m1 = m1,
                    m2 = m2,
                    dateText = localizedDate,
                    hourColor = effectiveHour,
                    minuteColor = effectiveMinute,
                    dayColor = effectiveDay,
                    glassMode = isBlurEnabled,
                    activeTarget = activeTarget,
                    onSelectTarget = onSelectTarget,
                )

                3 -> EasternCharactersPreview(
                    h = h,
                    calendar = calendar,
                    dateText = localizedDate,
                    hourColor = effectiveHour,
                    minuteColor = effectiveMinute,
                    dayColor = effectiveDay,
                    activeTarget = activeTarget,
                    onSelectTarget = onSelectTarget,
                )

                4 -> TextTimePreview(
                    w = w,
                    h = h,
                    calendar = calendar,
                    hourColor = effectiveHour,
                    minuteColor = effectiveMinute,
                    dayColor = effectiveDay,
                    activeTarget = activeTarget,
                    onSelectTarget = onSelectTarget,
                )

                5, 6 -> StretchedTallPreview(
                    styleId = currentStyleId,
                    w = w,
                    h = h,
                    h1 = h1,
                    h2 = h2,
                    m1 = m1,
                    m2 = m2,
                    calendar = calendar,
                    hourColor = effectiveHour,
                    minuteColor = effectiveMinute,
                    dayColor = effectiveDay,
                    glassMode = isBlurEnabled,
                    activeTarget = activeTarget,
                    onSelectTarget = onSelectTarget,
                )

                8 -> NormalTimePreview(
                    w = w,
                    h = h,
                    h1 = h1,
                    h2 = h2,
                    m1 = m1,
                    m2 = m2,
                    dateText = localizedDate,
                    hourColor = effectiveHour,
                    minuteColor = effectiveMinute,
                    dayColor = effectiveDay,
                    dotColor = effectiveDot,
                    glassMode = isBlurEnabled,
                    activeTarget = activeTarget,
                    onSelectTarget = onSelectTarget,
                )

                9 -> RunrunPreview(
                    w = w,
                    h = h,
                    h1 = h1,
                    h2 = h2,
                    m1 = m1,
                    m2 = m2,
                    calendar = calendar,
                    hourColor = effectiveHour,
                    minuteColor = effectiveMinute,
                    dayColor = effectiveDay,
                    glassMode = isBlurEnabled,
                    activeTarget = activeTarget,
                    onSelectTarget = onSelectTarget,
                )

                10 -> ClassicTextPreview(
                    h = h,
                    h1 = h1,
                    h2 = h2,
                    m1 = m1,
                    m2 = m2,
                    dateText = localizedDate,
                    hourColor = effectiveHour,
                    minuteColor = effectiveMinute,
                    dayColor = effectiveDay,
                    dotColor = effectiveDot,
                    activeTarget = activeTarget,
                    onSelectTarget = onSelectTarget,
                )

                in 11..16 -> GuoguoApplePreview(
                    styleId = currentStyleId,
                    w = w,
                    h = h,
                    h1 = h1,
                    h2 = h2,
                    m1 = m1,
                    m2 = m2,
                    dateText = localizedDate,
                    hourColor = effectiveHour,
                    minuteColor = effectiveMinute,
                    dayColor = effectiveDay,
                    dotColor = effectiveDot,
                    glassMode = isBlurEnabled,
                    activeTarget = activeTarget,
                    onSelectTarget = onSelectTarget,
                )

                18 -> MediaBlurPreview(
                    w = w,
                    h = h,
                    h1 = h1,
                    h2 = h2,
                    m1 = m1,
                    m2 = m2,
                    dateText = localizedDate,
                    hourColor = effectiveHour,
                    minuteColor = effectiveMinute,
                    dayColor = effectiveDay,
                    dotColor = effectiveDot,
                    activeTarget = activeTarget,
                    onSelectTarget = onSelectTarget,
                )

                else -> ClassicTextPreview(
                    h = h,
                    h1 = h1,
                    h2 = h2,
                    m1 = m1,
                    m2 = m2,
                    dateText = localizedDate,
                    hourColor = effectiveHour,
                    minuteColor = effectiveMinute,
                    dayColor = effectiveDay,
                    dotColor = effectiveDot,
                    activeTarget = activeTarget,
                    onSelectTarget = onSelectTarget,
                )
            }
        }
    }
}

@Composable
private fun StyleDigit(
    bitmap: ImageBitmap?,
    fallbackChar: String,
    tint: Color,
    height: Dp,
    width: Dp? = null,
    stretchY: Float = 1f,
    glassMode: Boolean = false,
    fontWeight: FontWeight = FontWeight.Black,
) {
    if (bitmap != null) {
        val ratio = if (bitmap.height > 0) bitmap.width.toFloat() / bitmap.height.toFloat() else 0.65f
        val sizeMod = if (width != null) {
            Modifier.width(width).height(height)
        } else {
            Modifier.height(height).aspectRatio(ratio)
        }
        if (glassMode) {
            Box(modifier = sizeMod, contentAlignment = Alignment.Center) {
                // Soft depth shadow behind frosted digit
                Image(
                    bitmap = bitmap,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    colorFilter = ColorFilter.tint(Color.Black.copy(alpha = 0.22f), BlendMode.SrcIn),
                    modifier = Modifier.fillMaxSize().offset(x = 1.5.dp, y = 2.5.dp),
                )
                // Subtle top-left specular glass sheen
                Image(
                    bitmap = bitmap,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    colorFilter = ColorFilter.tint(Color.White.copy(alpha = 0.42f), BlendMode.SrcIn),
                    modifier = Modifier.fillMaxSize().offset(x = (-1).dp, y = (-1).dp),
                )
                // Translucent frosted body
                Image(
                    bitmap = bitmap,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    colorFilter = ColorFilter.tint(tint, BlendMode.SrcIn),
                    modifier = Modifier.fillMaxSize(),
                )
            }
        } else {
            Image(
                bitmap = bitmap,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                colorFilter = ColorFilter.tint(tint, BlendMode.SrcIn),
                modifier = sizeMod,
            )
        }
    } else {
        Box(
            modifier = if (width != null) Modifier.width(width).height(height) else Modifier.height(height),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = fallbackChar,
                color = tint,
                fontSize = (height.value * 0.72f / stretchY).coerceIn(28f, 120f).sp,
                fontWeight = fontWeight,
                modifier = Modifier.graphicsLayer { scaleY = stretchY },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TappablePreviewPart(
    highlighted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val scale by animateFloatAsState(
        targetValue = if (highlighted) 1.03f else 1f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "previewPartScale",
    )
    val bgColor by animateColorAsState(
        targetValue = if (highlighted) Color.White.copy(alpha = 0.14f) else Color.Transparent,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "previewPartBg",
    )
    val borderColor by animateColorAsState(
        targetValue = if (highlighted) Color.White.copy(alpha = 0.65f) else Color.Transparent,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "previewPartBorder",
    )

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(18.dp))
            .background(bgColor)
            .border(BorderStroke(1.5.dp, borderColor), RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

// Style 1: BigBoom (圆润何时) — Huge rounded HH near top, date middle, huge rounded MM lower
@Composable
private fun BigBoomPreview(
    w: Dp,
    h: Dp,
    h1: Int,
    h2: Int,
    m1: Int,
    m2: Int,
    dateText: String,
    hourColor: Color,
    minuteColor: Color,
    dayColor: Color,
    activeTarget: ClockColorTarget?,
    onSelectTarget: (ClockColorTarget) -> Unit,
) {
    val assets = rememberAsyncDigitSet(1)
    val scale = (w.value / 390f).coerceIn(0.45f, 1.15f)
    val digitHeight = minOf(h * 0.29f, w * 0.44f).coerceIn(52.dp, 160.dp)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = h * 0.03f, bottom = h * 0.06f),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        TappablePreviewPart(
            highlighted = activeTarget == ClockColorTarget.Hour,
            onClick = { onSelectTarget(ClockColorTarget.Hour) },
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy((10 * scale).dp)) {
                StyleDigit(assets?.digits?.getOrNull(h1), h1.toString(), hourColor, digitHeight)
                StyleDigit(assets?.digits?.getOrNull(h2), h2.toString(), hourColor, digitHeight)
            }
        }

        TappablePreviewPart(
            highlighted = activeTarget == ClockColorTarget.Day,
            onClick = { onSelectTarget(ClockColorTarget.Day) },
        ) {
            Text(
                text = dateText,
                color = dayColor,
                fontSize = (18f * scale).coerceIn(10f, 18f).sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(horizontal = (8 * scale).dp, vertical = 2.dp),
            )
        }

        TappablePreviewPart(
            highlighted = activeTarget == ClockColorTarget.Minute,
            onClick = { onSelectTarget(ClockColorTarget.Minute) },
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy((10 * scale).dp)) {
                StyleDigit(assets?.digits?.getOrNull(m1), m1.toString(), minuteColor, digitHeight)
                StyleDigit(assets?.digits?.getOrNull(m2), m2.toString(), minuteColor, digitHeight)
            }
        }
    }
}

// Style 2: SmallCute (平齐何时) — Date near top, single row HHMM rounded digits in upper third
@Composable
private fun SmallCutePreview(
    w: Dp,
    h: Dp,
    h1: Int,
    h2: Int,
    m1: Int,
    m2: Int,
    dateText: String,
    hourColor: Color,
    minuteColor: Color,
    dayColor: Color,
    glassMode: Boolean,
    activeTarget: ClockColorTarget?,
    onSelectTarget: (ClockColorTarget) -> Unit,
) {
    val assets = rememberAsyncDigitSet(2)
    val scale = (w.value / 390f).coerceIn(0.45f, 1.15f)
    val digitHeight = minOf(h * 0.21f, w * 0.30f).coerceIn(48.dp, 120.dp)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = h * 0.06f),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Top,
    ) {
        TappablePreviewPart(
            highlighted = activeTarget == ClockColorTarget.Day,
            onClick = { onSelectTarget(ClockColorTarget.Day) },
        ) {
            Text(
                text = dateText,
                color = dayColor,
                fontSize = (18f * scale).coerceIn(10f, 18f).sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = (8 * scale).dp, vertical = 2.dp),
            )
        }

        Spacer(modifier = Modifier.height((10 * scale).dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            TappablePreviewPart(
                highlighted = activeTarget == ClockColorTarget.Hour,
                onClick = { onSelectTarget(ClockColorTarget.Hour) },
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(1.dp)) {
                    StyleDigit(assets?.digits?.getOrNull(h1), h1.toString(), hourColor, digitHeight, glassMode = glassMode)
                    StyleDigit(assets?.digits?.getOrNull(h2), h2.toString(), hourColor, digitHeight, glassMode = glassMode)
                }
            }
            TappablePreviewPart(
                highlighted = activeTarget == ClockColorTarget.Minute,
                onClick = { onSelectTarget(ClockColorTarget.Minute) },
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(1.dp)) {
                    StyleDigit(assets?.digits?.getOrNull(m1), m1.toString(), minuteColor, digitHeight, glassMode = glassMode)
                    StyleDigit(assets?.digits?.getOrNull(m2), m2.toString(), minuteColor, digitHeight, glassMode = glassMode)
                }
            }
        }
    }
}

// Style 3: EasternCharacters (竖文何时) — Vertical calligraphy characters + center date
@Composable
private fun EasternCharactersPreview(
    h: Dp,
    calendar: Calendar,
    dateText: String,
    hourColor: Color,
    minuteColor: Color,
    dayColor: Color,
    activeTarget: ClockColorTarget?,
    onSelectTarget: (ClockColorTarget) -> Unit,
) {
    val font = rememberAsyncSystemUiFont("mingchao", FontFamily.Serif)
    val scale = (h.value / 760f).coerceIn(0.45f, 1.15f)

    val hour12 = calendar.get(Calendar.HOUR).let { if (it == 0) 12 else it }
    val minute = calendar.get(Calendar.MINUTE)
    val (hourChars, minuteChars) = remember(hour12, minute) {
        formatEasternChineseTime(hour12, minute)
    }

    val charSize = (h.value * 0.14f).coerceIn(26f, 78f).sp

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = h * 0.03f, bottom = h * 0.05f),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceEvenly,
    ) {
        TappablePreviewPart(
            highlighted = activeTarget == ClockColorTarget.Hour,
            onClick = { onSelectTarget(ClockColorTarget.Hour) },
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                hourChars.filter { it.isNotEmpty() }.forEach { ch ->
                    Text(
                        text = ch,
                        color = hourColor,
                        fontFamily = font,
                        fontSize = charSize,
                        lineHeight = charSize * 1.05f,
                    )
                }
            }
        }

        TappablePreviewPart(
            highlighted = activeTarget == ClockColorTarget.Day,
            onClick = { onSelectTarget(ClockColorTarget.Day) },
        ) {
            Text(
                text = dateText,
                color = dayColor,
                fontSize = (18f * scale).coerceIn(10f, 18f).sp,
                fontWeight = FontWeight.Normal,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            )
        }

        TappablePreviewPart(
            highlighted = activeTarget == ClockColorTarget.Minute,
            onClick = { onSelectTarget(ClockColorTarget.Minute) },
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                minuteChars.filter { it.isNotEmpty() }.forEach { ch ->
                    Text(
                        text = ch,
                        color = minuteColor,
                        fontFamily = font,
                        fontSize = charSize,
                        lineHeight = charSize * 1.05f,
                    )
                }
            }
        }
    }
}

// Style 4: TextTime (文字何时) — Left-aligned prose near top + bottom-right vertical date
@Composable
private fun TextTimePreview(
    w: Dp,
    h: Dp,
    calendar: Calendar,
    hourColor: Color,
    minuteColor: Color,
    dayColor: Color,
    activeTarget: ClockColorTarget?,
    onSelectTarget: (ClockColorTarget) -> Unit,
) {
    val font = rememberAsyncSystemUiFont("fly_flower_song", FontFamily.Serif)
    val scale = (w.value / 390f).coerceIn(0.45f, 1.15f)
    val isChinese = Locale.getDefault().language.startsWith("zh")
    val hour = calendar.get(Calendar.HOUR_OF_DAY)
    val minute = calendar.get(Calendar.MINUTE)
    val month = calendar.get(Calendar.MONTH) + 1
    val day = calendar.get(Calendar.DAY_OF_MONTH)

    val introLine = if (isChinese) "现在是" else "It is"
    val hourLine = if (isChinese) "${toChineseNumber(hour)}时" else toEnglishWord(hour)
    val minuteLine = if (isChinese) {
        "${toChineseNumber(minute)}分"
    } else {
        if (minute == 0) "o'clock" else toEnglishWord(minute)
    }

    val monthCol = remember(month, isChinese) {
        if (isChinese) verticalize("${toChineseNumber(month)}月")
        else verticalize(SimpleDateFormat("MMM", Locale.ENGLISH).format(calendar.time))
    }
    val dayCol = remember(day, isChinese) {
        if (isChinese) verticalize("${toChineseNumber(day)}日") else verticalize(day.toString())
    }
    val weekCol = remember(calendar.timeInMillis) {
        verticalize(SimpleDateFormat("EEEE", Locale.getDefault()).format(calendar.time))
    }

    val proseSize = (minOf(w.value * 0.125f, h.value * 0.08f)).coerceIn(20f, 46f).sp
    val dateColSize = (20f * scale).coerceIn(11f, 20f).sp

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = (22 * scale).dp, vertical = (10 * scale).dp),
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(top = h * 0.09f),
            verticalArrangement = Arrangement.spacedBy((6 * scale).dp),
        ) {
            TappablePreviewPart(
                highlighted = activeTarget == ClockColorTarget.Hour,
                onClick = { onSelectTarget(ClockColorTarget.Hour) },
            ) {
                Column(verticalArrangement = Arrangement.spacedBy((5 * scale).dp)) {
                    Text(
                        text = introLine,
                        color = hourColor,
                        fontFamily = font,
                        fontSize = proseSize,
                    )
                    Text(
                        text = hourLine,
                        color = hourColor,
                        fontFamily = font,
                        fontSize = proseSize,
                    )
                }
            }

            TappablePreviewPart(
                highlighted = activeTarget == ClockColorTarget.Minute,
                onClick = { onSelectTarget(ClockColorTarget.Minute) },
            ) {
                Text(
                    text = minuteLine,
                    color = minuteColor,
                    fontFamily = font,
                    fontSize = proseSize,
                )
            }
        }

        TappablePreviewPart(
            highlighted = activeTarget == ClockColorTarget.Day,
            onClick = { onSelectTarget(ClockColorTarget.Day) },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(bottom = h * 0.05f, end = (4 * scale).dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy((8 * scale).dp),
                verticalAlignment = Alignment.Top,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
            ) {
                Text(
                    text = monthCol,
                    color = dayColor,
                    fontFamily = font,
                    fontSize = dateColSize,
                    lineHeight = dateColSize * 1.2f,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = dayCol,
                    color = dayColor,
                    fontFamily = font,
                    fontSize = dateColSize,
                    lineHeight = dateColSize * 1.2f,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = weekCol,
                    color = dayColor,
                    fontFamily = font,
                    fontSize = dateColSize,
                    lineHeight = dateColSize * 1.2f,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

// Styles 5 (ThinLong 长廊何时) & 6 (MoreMoreThin 更长何时) — Top-anchored stretched digits
@Composable
private fun StretchedTallPreview(
    styleId: Int,
    w: Dp,
    h: Dp,
    h1: Int,
    h2: Int,
    m1: Int,
    m2: Int,
    calendar: Calendar,
    hourColor: Color,
    minuteColor: Color,
    dayColor: Color,
    glassMode: Boolean,
    activeTarget: ClockColorTarget?,
    onSelectTarget: (ClockColorTarget) -> Unit,
) {
    val assets = rememberAsyncDigitSet(styleId)
    val isExtraLong = styleId == 6
    val scale = (w.value / 390f).coerceIn(0.45f, 1.15f)

    // Matches SystemUI verticalBias = 0.13f (anchored near TOP of lockscreen, not centered!)
    val targetHeight = (h * if (isExtraLong) 0.65f else 0.48f).coerceIn(96.dp, 360.dp)
    val aspect = assets?.aspectRatio ?: if (isExtraLong) 0.26f else 0.276f
    val maxDigitWidth = ((w - (24 * scale).dp) / 4f).coerceAtLeast(24.dp)
    val naturalWidth = targetHeight * aspect
    val digitWidth = minOf(naturalWidth, maxDigitWidth)
    val digitHeight = (digitWidth / aspect).coerceAtMost(targetHeight)
    val stretchFallback = if (isExtraLong) 2.9f else 2.2f

    val compactDate = remember(calendar.timeInMillis) {
        SimpleDateFormat("M/d EEE", Locale.getDefault()).format(calendar.time)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = h * 0.04f, start = (4 * scale).dp, end = (4 * scale).dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Top,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TappablePreviewPart(
                highlighted = activeTarget == ClockColorTarget.Hour,
                onClick = { onSelectTarget(ClockColorTarget.Hour) },
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(if (isExtraLong) (-4 * scale).dp else 0.dp)) {
                    StyleDigit(
                        bitmap = assets?.digits?.getOrNull(h1),
                        fallbackChar = h1.toString(),
                        tint = hourColor,
                        height = digitHeight,
                        width = digitWidth,
                        stretchY = stretchFallback,
                        glassMode = glassMode,
                    )
                    StyleDigit(
                        bitmap = assets?.digits?.getOrNull(h2),
                        fallbackChar = h2.toString(),
                        tint = hourColor,
                        height = digitHeight,
                        width = digitWidth,
                        stretchY = stretchFallback,
                        glassMode = glassMode,
                    )
                }
            }

            TappablePreviewPart(
                highlighted = activeTarget == ClockColorTarget.Minute,
                onClick = { onSelectTarget(ClockColorTarget.Minute) },
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(if (isExtraLong) (-4 * scale).dp else 0.dp)) {
                    StyleDigit(
                        bitmap = assets?.digits?.getOrNull(m1),
                        fallbackChar = m1.toString(),
                        tint = minuteColor,
                        height = digitHeight,
                        width = digitWidth,
                        stretchY = stretchFallback,
                        glassMode = glassMode,
                    )
                    StyleDigit(
                        bitmap = assets?.digits?.getOrNull(m2),
                        fallbackChar = m2.toString(),
                        tint = minuteColor,
                        height = digitHeight,
                        width = digitWidth,
                        stretchY = stretchFallback,
                        glassMode = glassMode,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height((6 * scale).dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = (14 * scale).dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            TappablePreviewPart(
                highlighted = activeTarget == ClockColorTarget.Day,
                onClick = { onSelectTarget(ClockColorTarget.Day) },
            ) {
                Text(
                    text = compactDate,
                    color = dayColor.copy(alpha = dayColor.alpha * 0.85f),
                    fontSize = (24f * scale).coerceIn(13f, 24f).sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                )
            }
        }
    }
}

// Style 8: NormalTime (经典何时) — Upper-third date + clean rounded HH : MM with colon
@Composable
private fun NormalTimePreview(
    w: Dp,
    h: Dp,
    h1: Int,
    h2: Int,
    m1: Int,
    m2: Int,
    dateText: String,
    hourColor: Color,
    minuteColor: Color,
    dayColor: Color,
    dotColor: Color,
    glassMode: Boolean,
    activeTarget: ClockColorTarget?,
    onSelectTarget: (ClockColorTarget) -> Unit,
) {
    val assets = rememberAsyncDigitSet(8)
    val scale = (w.value / 390f).coerceIn(0.45f, 1.15f)
    val digitHeight = minOf(h * 0.16f, w * 0.24f).coerceIn(40.dp, 92.dp)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = h * 0.19f),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Top,
    ) {
        TappablePreviewPart(
            highlighted = activeTarget == ClockColorTarget.Day,
            onClick = { onSelectTarget(ClockColorTarget.Day) },
        ) {
            Text(
                text = dateText,
                color = dayColor,
                fontSize = (18f * scale).coerceIn(10f, 18f).sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = (8 * scale).dp, vertical = 2.dp),
            )
        }

        Spacer(modifier = Modifier.height((10 * scale).dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            TappablePreviewPart(
                highlighted = activeTarget == ClockColorTarget.Hour,
                onClick = { onSelectTarget(ClockColorTarget.Hour) },
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy((3 * scale).dp)) {
                    StyleDigit(assets?.digits?.getOrNull(h1), h1.toString(), hourColor, digitHeight, glassMode = glassMode)
                    StyleDigit(assets?.digits?.getOrNull(h2), h2.toString(), hourColor, digitHeight, glassMode = glassMode)
                }
            }
            TappablePreviewPart(
                highlighted = activeTarget == ClockColorTarget.Dot,
                onClick = { onSelectTarget(ClockColorTarget.Dot) },
            ) {
                StyleDigit(
                    bitmap = assets?.colon,
                    fallbackChar = ":",
                    tint = dotColor,
                    height = digitHeight,
                    glassMode = glassMode,
                )
            }
            TappablePreviewPart(
                highlighted = activeTarget == ClockColorTarget.Minute,
                onClick = { onSelectTarget(ClockColorTarget.Minute) },
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy((3 * scale).dp)) {
                    StyleDigit(assets?.digits?.getOrNull(m1), m1.toString(), minuteColor, digitHeight, glassMode = glassMode)
                    StyleDigit(assets?.digits?.getOrNull(m2), m2.toString(), minuteColor, digitHeight, glassMode = glassMode)
                }
            }
        }
    }
}

// Style 9: Runrun (滚滚何时) — Top compact date + playful staggered 2x2 chunky digits
@Composable
private fun RunrunPreview(
    w: Dp,
    h: Dp,
    h1: Int,
    h2: Int,
    m1: Int,
    m2: Int,
    calendar: Calendar,
    hourColor: Color,
    minuteColor: Color,
    dayColor: Color,
    glassMode: Boolean,
    activeTarget: ClockColorTarget?,
    onSelectTarget: (ClockColorTarget) -> Unit,
) {
    val assets = rememberAsyncDigitSet(9)
    val scale = (w.value / 390f).coerceIn(0.45f, 1.15f)
    val digitSize = minOf(h * 0.27f, w * 0.42f).coerceIn(56.dp, 150.dp)
    val shortDate = remember(calendar.timeInMillis) {
        SimpleDateFormat("M/d\nEEE", Locale.getDefault()).format(calendar.time)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = h * 0.08f),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Top,
    ) {
        TappablePreviewPart(
            highlighted = activeTarget == ClockColorTarget.Day,
            onClick = { onSelectTarget(ClockColorTarget.Day) },
        ) {
            Text(
                text = shortDate,
                color = dayColor,
                fontSize = (20f * scale).coerceIn(11f, 20f).sp,
                lineHeight = (24f * scale).coerceIn(13f, 24f).sp,
                textAlign = TextAlign.Center,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }

        Spacer(modifier = Modifier.height((6 * scale).dp))

        TappablePreviewPart(
            highlighted = activeTarget == ClockColorTarget.Hour,
            onClick = { onSelectTarget(ClockColorTarget.Hour) },
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy((3 * scale).dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.offset(y = (-6 * scale).dp)) {
                    StyleDigit(assets?.digits?.getOrNull(h1), h1.toString(), hourColor, digitSize, glassMode = glassMode)
                }
                Box(modifier = Modifier.offset(y = (8 * scale).dp)) {
                    StyleDigit(assets?.digits?.getOrNull(h2), h2.toString(), hourColor, digitSize, glassMode = glassMode)
                }
            }
        }

        TappablePreviewPart(
            highlighted = activeTarget == ClockColorTarget.Minute,
            onClick = { onSelectTarget(ClockColorTarget.Minute) },
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy((3 * scale).dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.offset(y = (-5 * scale).dp)) {
                    StyleDigit(assets?.digits?.getOrNull(m1), m1.toString(), minuteColor, digitSize, glassMode = glassMode)
                }
                Box(modifier = Modifier.offset(y = (9 * scale).dp)) {
                    StyleDigit(assets?.digits?.getOrNull(m2), m2.toString(), minuteColor, digitSize, glassMode = glassMode)
                }
            }
        }
    }
}

// Style 10: Classic (无论何时) — Top-anchored bold sans-serif date + HH:MM
@Composable
private fun ClassicTextPreview(
    h: Dp,
    h1: Int,
    h2: Int,
    m1: Int,
    m2: Int,
    dateText: String,
    hourColor: Color,
    minuteColor: Color,
    dayColor: Color,
    dotColor: Color,
    activeTarget: ClockColorTarget?,
    onSelectTarget: (ClockColorTarget) -> Unit,
) {
    val scale = (h.value / 760f).coerceIn(0.45f, 1.15f)
    val digitSize = (h.value * 0.145f).coerceIn(42f, 88f).sp

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = h * 0.08f),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Top,
    ) {
        TappablePreviewPart(
            highlighted = activeTarget == ClockColorTarget.Day,
            onClick = { onSelectTarget(ClockColorTarget.Day) },
        ) {
            Text(
                text = dateText,
                color = dayColor,
                fontSize = (18f * scale).coerceIn(10f, 18f).sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            )
        }

        Spacer(modifier = Modifier.height((4 * scale).dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            TappablePreviewPart(
                highlighted = activeTarget == ClockColorTarget.Hour,
                onClick = { onSelectTarget(ClockColorTarget.Hour) },
            ) {
                Text(
                    text = "$h1$h2",
                    color = hourColor,
                    fontSize = digitSize,
                    fontWeight = FontWeight.Bold,
                )
            }
            TappablePreviewPart(
                highlighted = activeTarget == ClockColorTarget.Dot,
                onClick = { onSelectTarget(ClockColorTarget.Dot) },
            ) {
                Text(
                    text = ":",
                    color = dotColor,
                    fontSize = digitSize,
                    fontWeight = FontWeight.Bold,
                )
            }
            TappablePreviewPart(
                highlighted = activeTarget == ClockColorTarget.Minute,
                onClick = { onSelectTarget(ClockColorTarget.Minute) },
            ) {
                Text(
                    text = "$m1$m2",
                    color = minuteColor,
                    fontSize = digitSize,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

// Styles 11..16: Apple / Guoguo Clock Styles 1..6 — Upper-third lockscreen placement
@Composable
private fun GuoguoApplePreview(
    styleId: Int,
    w: Dp,
    h: Dp,
    h1: Int,
    h2: Int,
    m1: Int,
    m2: Int,
    dateText: String,
    hourColor: Color,
    minuteColor: Color,
    dayColor: Color,
    dotColor: Color,
    glassMode: Boolean,
    activeTarget: ClockColorTarget?,
    onSelectTarget: (ClockColorTarget) -> Unit,
) {
    val assets = rememberAsyncDigitSet(styleId)
    val scale = (w.value / 390f).coerceIn(0.45f, 1.15f)
    val digitHeight = minOf(h * 0.20f, w * 0.28f).coerceIn(48.dp, 114.dp)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = h * 0.08f),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Top,
    ) {
        TappablePreviewPart(
            highlighted = activeTarget == ClockColorTarget.Day,
            onClick = { onSelectTarget(ClockColorTarget.Day) },
        ) {
            Text(
                text = dateText,
                color = dayColor,
                fontSize = (19f * scale).coerceIn(11f, 19f).sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = (8 * scale).dp, vertical = 2.dp),
            )
        }

        Spacer(modifier = Modifier.height((4 * scale).dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            TappablePreviewPart(
                highlighted = activeTarget == ClockColorTarget.Hour,
                onClick = { onSelectTarget(ClockColorTarget.Hour) },
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy((1.5f * scale).dp)) {
                    StyleDigit(assets?.digits?.getOrNull(h1), h1.toString(), hourColor, digitHeight, glassMode = glassMode)
                    StyleDigit(assets?.digits?.getOrNull(h2), h2.toString(), hourColor, digitHeight, glassMode = glassMode)
                }
            }
            TappablePreviewPart(
                highlighted = activeTarget == ClockColorTarget.Dot,
                onClick = { onSelectTarget(ClockColorTarget.Dot) },
            ) {
                StyleDigit(
                    bitmap = assets?.colon,
                    fallbackChar = ":",
                    tint = dotColor,
                    height = digitHeight,
                    glassMode = glassMode,
                )
            }
            TappablePreviewPart(
                highlighted = activeTarget == ClockColorTarget.Minute,
                onClick = { onSelectTarget(ClockColorTarget.Minute) },
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy((1.5f * scale).dp)) {
                    StyleDigit(assets?.digits?.getOrNull(m1), m1.toString(), minuteColor, digitHeight, glassMode = glassMode)
                    StyleDigit(assets?.digits?.getOrNull(m2), m2.toString(), minuteColor, digitHeight, glassMode = glassMode)
                }
            }
        }
    }
}

// Style 18: MediaBlur (独乐何时) — Top-left date & time + centered frosted album art & media controls
@Composable
private fun MediaBlurPreview(
    w: Dp,
    h: Dp,
    h1: Int,
    h2: Int,
    m1: Int,
    m2: Int,
    dateText: String,
    hourColor: Color,
    minuteColor: Color,
    dayColor: Color,
    dotColor: Color,
    activeTarget: ClockColorTarget?,
    onSelectTarget: (ClockColorTarget) -> Unit,
) {
    val albumArt = rememberAsyncSystemUiBitmap("default_album_art", maxSidePx = 420)
    val scale = (w.value / 390f).coerceIn(0.45f, 1.15f)
    val artSize = minOf(w * 0.62f, h * 0.34f).coerceIn(92.dp, 200.dp)
    val timeFontSize = (46f * scale).coerceIn(24f, 48f).sp

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(
                start = (20 * scale).dp,
                end = (20 * scale).dp,
                top = h * 0.05f,
                bottom = h * 0.05f,
            ),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(horizontalAlignment = Alignment.Start) {
            TappablePreviewPart(
                highlighted = activeTarget == ClockColorTarget.Day,
                onClick = { onSelectTarget(ClockColorTarget.Day) },
            ) {
                Text(
                    text = dateText,
                    color = dayColor,
                    fontSize = (18f * scale).coerceIn(10f, 18f).sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                TappablePreviewPart(
                    highlighted = activeTarget == ClockColorTarget.Hour,
                    onClick = { onSelectTarget(ClockColorTarget.Hour) },
                ) {
                    Text(
                        text = "$h1$h2",
                        color = hourColor,
                        fontSize = timeFontSize,
                        fontWeight = FontWeight.Bold,
                    )
                }
                TappablePreviewPart(
                    highlighted = activeTarget == ClockColorTarget.Dot,
                    onClick = { onSelectTarget(ClockColorTarget.Dot) },
                ) {
                    Text(
                        text = ":",
                        color = dotColor,
                        fontSize = timeFontSize,
                        fontWeight = FontWeight.Bold,
                    )
                }
                TappablePreviewPart(
                    highlighted = activeTarget == ClockColorTarget.Minute,
                    onClick = { onSelectTarget(ClockColorTarget.Minute) },
                ) {
                    Text(
                        text = "$m1$m2",
                        color = minuteColor,
                        fontSize = timeFontSize,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy((8 * scale).dp),
        ) {
            Surface(
                shape = RoundedCornerShape((20 * scale).dp),
                color = Color.White.copy(alpha = 0.18f),
                shadowElevation = 6.dp,
                modifier = Modifier.size(artSize),
            ) {
                if (albumArt != null) {
                    Image(
                        bitmap = albumArt,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size((42 * scale).dp),
                        )
                    }
                }
            }

            Text(
                text = stringResource(id = R.string.lockscreen_style_music),
                color = Color.White,
                fontSize = (18f * scale).coerceIn(11f, 18f).sp,
                fontWeight = FontWeight.SemiBold,
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy((20 * scale).dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipPrevious,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.9f),
                    modifier = Modifier.size((24 * scale).dp),
                )
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size((32 * scale).dp),
                )
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.9f),
                    modifier = Modifier.size((24 * scale).dp),
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth(0.82f)
                    .height(3.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.25f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.45f)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(Color.White),
                )
            }
        }
    }
}

private val CHINESE_DIGITS = arrayOf("零", "一", "二", "三", "四", "五", "六", "七", "八", "九", "十")
private val ENGLISH_UNDER_20 = arrayOf(
    "Zero", "One", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine",
    "Ten", "Eleven", "Twelve", "Thirteen", "Fourteen", "Fifteen", "Sixteen",
    "Seventeen", "Eighteen", "Nineteen",
)
private val ENGLISH_TENS = arrayOf("", "", "Twenty", "Thirty", "Forty", "Fifty")

private fun formatEasternChineseTime(hour12: Int, minute: Int): Pair<List<String>, List<String>> {
    val hourText = when {
        hour12 in 1..10 -> CHINESE_DIGITS[hour12]
        hour12 == 11 -> "十一"
        else -> "十二"
    }
    if (minute == 0) {
        return listOf(hourText) to listOf("時")
    }
    val hourChars = if (hourText.length == 1) {
        listOf(hourText, "時")
    } else {
        listOf(hourText[0].toString(), hourText[1].toString())
    }
    val minuteChars = when {
        minute < 10 -> listOf(CHINESE_DIGITS[minute])
        minute == 10 -> listOf("十", "分")
        minute < 20 -> listOf("十", CHINESE_DIGITS[minute % 10])
        else -> {
            val tens = CHINESE_DIGITS[minute / 10]
            val ones = minute % 10
            if (ones == 0) listOf(tens, "十") else listOf(tens, CHINESE_DIGITS[ones])
        }
    }
    return hourChars to minuteChars
}

private fun toChineseNumber(n: Int): String = when {
    n == 0 -> CHINESE_DIGITS[0]
    n <= 10 -> CHINESE_DIGITS[n]
    n < 20 -> "十${CHINESE_DIGITS[n % 10]}"
    else -> {
        val tens = "${CHINESE_DIGITS[n / 10]}十"
        val ones = if (n % 10 == 0) "" else CHINESE_DIGITS[n % 10]
        tens + ones
    }
}

private fun toEnglishWord(n: Int): String = when {
    n == 0 -> "Midnight"
    n < 20 -> ENGLISH_UNDER_20[n]
    else -> {
        val t = ENGLISH_TENS.getOrElse(n / 10) { "" }
        val o = n % 10
        if (o == 0) t else "$t ${ENGLISH_UNDER_20[o]}"
    }
}

private fun verticalize(s: String): String =
    s.toCharArray().joinToString(separator = "\n")
