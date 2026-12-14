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

package org.avium.lockscreenedit.ui.components

import android.app.Activity
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Configures edge-to-edge system bar icon appearance cleanly without deprecated accompanist APIs.
 * [darkIcons] = true requests dark status/navigation bar icons (for light surfaces).
 */
@Composable
fun SystemBarsAppearanceEffect(darkIcons: Boolean) {
    val view = LocalView.current
    DisposableEffect(view, darkIcons) {
        var ctx = view.context
        while (ctx is ContextWrapper && ctx !is Activity) {
            ctx = ctx.baseContext
        }
        val window = (ctx as? Activity)?.window
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = darkIcons
            controller.isAppearanceLightNavigationBars = darkIcons
        }
        onDispose {}
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveTonalIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    colors: IconButtonColors = IconButtonDefaults.filledTonalIconButtonColors(
        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    ),
) {
    val view = LocalView.current
    FilledTonalIconButton(
        onClick = {
            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            onClick()
        },
        shapes = IconButtonDefaults.shapes(
            shape = IconButtonDefaults.smallRoundShape,
            pressedShape = IconButtonDefaults.smallPressedShape,
        ),
        colors = colors,
        modifier = modifier,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            modifier = Modifier.size(20.dp),
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val view = LocalView.current
    val fastSpatial = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    val fastEffects = MaterialTheme.motionScheme.fastEffectsSpec<Float>()

    Switch(
        checked = checked,
        onCheckedChange = if (onCheckedChange != null) {
            { next ->
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                onCheckedChange(next)
            }
        } else {
            null
        },
        enabled = enabled,
        modifier = modifier,
        thumbContent = {
            AnimatedContent(
                targetState = checked,
                transitionSpec = {
                    (fadeIn(fastEffects) + scaleIn(initialScale = 0.6f, animationSpec = fastSpatial)) togetherWith
                        (fadeOut(fastEffects) + scaleOut(targetScale = 0.6f, animationSpec = fastSpatial))
                },
                label = "expressiveSwitchThumb",
            ) { isChecked ->
                Icon(
                    imageVector = if (isChecked) Icons.Rounded.Check else Icons.Rounded.Close,
                    contentDescription = null,
                    modifier = Modifier.size(SwitchDefaults.IconSize),
                )
            }
        },
    )
}

/**
 * Compact sliding MD3E page indicator that gracefully handles large style counts (e.g. 17 styles)
 * by showing a centered window of dots with smooth spatial spring sizing.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressivePagerIndicator(
    pageCount: Int,
    currentPage: Int,
    onPageSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    maxVisibleDots: Int = 7,
) {
    if (pageCount <= 1) return

    val windowSize = minOf(pageCount, maxVisibleDots)
    val halfWindow = windowSize / 2
    val startIndex = when {
        pageCount <= maxVisibleDots -> 0
        currentPage <= halfWindow -> 0
        currentPage >= pageCount - halfWindow - 1 -> pageCount - windowSize
        else -> currentPage - halfWindow
    }
    val endIndex = (startIndex + windowSize).coerceAtMost(pageCount)

    val spatialSpec = MaterialTheme.motionScheme.fastSpatialSpec<Dp>()
    val effectsSpec = MaterialTheme.motionScheme.fastEffectsSpec<Color>()
    val view = LocalView.current

    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            for (index in startIndex until endIndex) {
                val isSelected = index == currentPage
                val distance = abs(index - currentPage)
                val isEdgeClipped =
                    (index == startIndex && startIndex > 0) ||
                        (index == endIndex - 1 && endIndex < pageCount)

                val targetWidth = when {
                    isSelected -> 22.dp
                    isEdgeClipped -> 5.dp
                    distance == 1 -> 8.dp
                    else -> 6.dp
                }
                val targetHeight = if (isEdgeClipped) 5.dp else 8.dp

                val width by animateDpAsState(
                    targetValue = targetWidth,
                    animationSpec = spatialSpec,
                    label = "indicatorWidth",
                )
                val height by animateDpAsState(
                    targetValue = targetHeight,
                    animationSpec = spatialSpec,
                    label = "indicatorHeight",
                )
                val color by animateColorAsState(
                    targetValue = when {
                        isSelected -> MaterialTheme.colorScheme.primary
                        distance == 1 -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.24f)
                    },
                    animationSpec = effectsSpec,
                    label = "indicatorColor",
                )

                Box(
                    modifier = Modifier
                        .height(height)
                        .width(width)
                        .clip(CircleShape)
                        .background(color)
                        .clickable {
                            if (!isSelected) {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                onPageSelected(index)
                            }
                        },
                )
            }
        }
    }
}

/**
 * Circular color swatch with checkerboard underlay for transparent/translucent colors and
 * adaptive contrast border so white or black colors remain clearly visible on any surface.
 */
@Composable
fun ColorSwatchCircle(
    color: Color,
    modifier: Modifier = Modifier,
    size: Dp = 28.dp,
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant,
    borderWidth: Dp = 1.5.dp,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .border(BorderStroke(borderWidth, borderColor), CircleShape),
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val cellSize = 4.dp.toPx()
            val cols = (this.size.width / cellSize).toInt() + 1
            val rows = (this.size.height / cellSize).toInt() + 1
            for (r in 0 until rows) {
                for (c in 0 until cols) {
                    val isLight = (r + c) % 2 == 0
                    drawRect(
                        color = if (isLight) Color(0xFFE6E6E6) else Color(0xFFBDBDBD),
                        topLeft = Offset(c * cellSize, r * cellSize),
                        size = Size(cellSize, cellSize),
                    )
                }
            }
            drawRect(color = color)
        }
    }
}

private object PreviewImageLruCache {
    // Cache up to 8 downsampled preview bitmaps (~6–8 MB total instead of ~100 MB raw RGBA)
    private val cache = LruCache<String, ImageBitmap>(8)

    fun get(key: String): ImageBitmap? = synchronized(cache) { cache.get(key) }

    fun put(key: String, bitmap: ImageBitmap) = synchronized(cache) { cache.put(key, bitmap) }
}

/**
 * Decodes large PNG/JPG preview resources asynchronously on [Dispatchers.IO] with power-of-two
 * downsampling tailored to the card's target pixel size, preventing UI-thread jank while swiping.
 */
@Composable
fun rememberAsyncPreviewBitmap(
    resId: Int,
    targetWidthPx: Int,
    targetHeightPx: Int,
): ImageBitmap? {
    if (resId == 0) return null
    val context = LocalContext.current
    val safeW = targetWidthPx.coerceAtLeast(240)
    val safeH = targetHeightPx.coerceAtLeast(240)
    val cacheKey = "$resId:${safeW}x${safeH}"

    val cached = remember(cacheKey) { PreviewImageLruCache.get(cacheKey) }
    val state by produceState(initialValue = cached, key1 = cacheKey) {
        if (value == null) {
            value = withContext(Dispatchers.IO) {
                runCatching {
                    val res = context.resources
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeResource(res, resId, bounds)
                    var sample = 1
                    if (bounds.outWidth > 0 && bounds.outHeight > 0) {
                        while ((bounds.outHeight / (sample * 2)) >= safeH &&
                            (bounds.outWidth / (sample * 2)) >= safeW
                        ) {
                            sample *= 2
                        }
                    }
                    val opts = BitmapFactory.Options().apply {
                        inSampleSize = sample
                        inPreferredConfig = Bitmap.Config.RGB_565
                    }
                    BitmapFactory.decodeResource(res, resId, opts)?.asImageBitmap()?.also { bmp ->
                        PreviewImageLruCache.put(cacheKey, bmp)
                    }
                }.getOrNull()
            }
        }
    }
    return state
}
