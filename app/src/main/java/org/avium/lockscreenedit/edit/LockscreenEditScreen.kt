/*
 * Copyright (C) 2025-2026 The AviumUI Project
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

import android.content.res.Configuration
import android.graphics.Color as AndroidColor
import android.view.HapticFeedbackConstants
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.FormatColorFill
import androidx.compose.material.icons.rounded.Opacity
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import java.util.Calendar
import java.util.Locale
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlinx.coroutines.delay
import org.avium.lockscreenedit.R
import org.avium.lockscreenedit.config.StyleConfig
import org.avium.lockscreenedit.ui.components.ColorSwatchCircle
import org.avium.lockscreenedit.ui.components.ExpressiveSwitch
import org.avium.lockscreenedit.ui.components.ExpressiveTonalIconButton
import org.avium.lockscreenedit.ui.components.SystemBarsAppearanceEffect
import org.avium.lockscreenedit.utils.SystemSettingsManager
import org.avium.lockscreenedit.viewmodel.LockscreenViewModel

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LockscreenEditScreen(
    navController: NavController,
    styleId: Int,
    onApplied: () -> Unit,
    viewModel: LockscreenViewModel = viewModel(),
) {
    val isDark = isSystemInDarkTheme()
    SystemBarsAppearanceEffect(darkIcons = !isDark)

    val context = LocalContext.current
    val view = LocalView.current
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    // Allows seamless switching between sibling variants (e.g. stretched height 5<->6, Apple 11..16)
    var activeStyleId by rememberSaveable(styleId) { mutableIntStateOf(styleId) }
    val style = remember(activeStyleId) { StyleConfig.getStyleById(activeStyleId) }
    val supportsBlur = remember(activeStyleId) { SystemSettingsManager.supportsBlur(activeStyleId) }
    val supportsColon = remember(activeStyleId) { LockscreenStyleMeta.supportsColon(activeStyleId) }
    val variantFamily = remember(activeStyleId) { LockscreenStyleMeta.variantFamily(activeStyleId) }

    val initialAppearance = remember(styleId) {
        SystemSettingsManager.getAppearance(context, styleId)
    }
    var hourColorArgb by rememberSaveable(styleId) { mutableIntStateOf(initialAppearance.hour) }
    var minuteColorArgb by rememberSaveable(styleId) { mutableIntStateOf(initialAppearance.minute) }
    var dayColorArgb by rememberSaveable(styleId) { mutableIntStateOf(initialAppearance.day) }
    var dotColorArgb by rememberSaveable(styleId) { mutableIntStateOf(initialAppearance.dot) }
    val hourColor = Color(hourColorArgb)
    val minuteColor = Color(minuteColorArgb)
    val dayColor = Color(dayColorArgb)
    val dotColor = Color(dotColorArgb)
    var isBlurEnabled by rememberSaveable(styleId) { mutableStateOf(initialAppearance.blur) }
    var activeTarget by remember { mutableStateOf<ClockColorTarget?>(null) }

    // Live updating clock preview
    var clockTick by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(15_000L)
            clockTick = System.currentTimeMillis()
        }
    }
    val calendar = remember(clockTick) { Calendar.getInstance() }
    val dateText = rememberLocalizedDate(calendar)
    val userWallpaper = rememberLockscreenWallpaperBitmap()

    val effectiveBlur = supportsBlur && isBlurEnabled

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { _ ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .displayCutoutPadding(),
        ) {
            // Clean MD3E Top Bar on surfaceContainer (uncluttered by wallpaper)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = if (isLandscape) 6.dp else 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ExpressiveTonalIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(id = R.string.cancel),
                    onClick = { navController.popBackStack() },
                )

                if (style != null) {
                    Text(
                        text = stringResource(id = style.nameResId),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 12.dp),
                    )
                }

                Button(
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                        val applied = viewModel.onApplyWithColors(
                            context = context,
                            styleId = activeStyleId,
                            hourColor = hourColor,
                            minuteColor = minuteColor,
                            dayColor = dayColor,
                            dotColor = dotColor,
                            isBlurEnabled = effectiveBlur,
                        )
                        if (applied) onApplied()
                    },
                    shapes = ButtonDefaults.shapes(),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(id = R.string.apply),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }

            if (isLandscape) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.Center,
                    ) {
                        LockscreenPhonePreviewFrame(
                            styleId = activeStyleId,
                            userWallpaper = userWallpaper,
                            calendar = calendar,
                            localizedDate = dateText,
                            hourColor = hourColor,
                            minuteColor = minuteColor,
                            dayColor = dayColor,
                            dotColor = dotColor,
                            isBlurEnabled = effectiveBlur,
                            activeTarget = activeTarget,
                            onSelectTarget = { target ->
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                activeTarget = target
                            },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        contentAlignment = Alignment.Center,
                    ) {
                        UnifiedEditorStudioCard(
                            variantIds = variantFamily,
                            selectedStyleId = activeStyleId,
                            hourColor = hourColor,
                            minuteColor = minuteColor,
                            dayColor = dayColor,
                            dotColor = dotColor,
                            supportsColon = supportsColon,
                            supportsBlur = supportsBlur,
                            isBlurEnabled = effectiveBlur,
                            activeTarget = activeTarget,
                            onSelectVariant = { nextId ->
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                activeStyleId = nextId
                                if (!SystemSettingsManager.supportsBlur(nextId)) {
                                    isBlurEnabled = false
                                }
                            },
                            onToggleBlur = { next ->
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                isBlurEnabled = next
                            },
                            onSelectTarget = { target ->
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                activeTarget = target
                            },
                        )
                    }
                }
            } else {
                // Portrait: Framed non-fullscreen 9:19.5 phone lockscreen preview + bottom MD3E card
                LockscreenPhonePreviewFrame(
                    styleId = activeStyleId,
                    userWallpaper = userWallpaper,
                    calendar = calendar,
                    localizedDate = dateText,
                    hourColor = hourColor,
                    minuteColor = minuteColor,
                    dayColor = dayColor,
                    dotColor = dotColor,
                    isBlurEnabled = effectiveBlur,
                    activeTarget = activeTarget,
                    onSelectTarget = { target ->
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        activeTarget = target
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 24.dp, vertical = 8.dp),
                )

                UnifiedEditorStudioCard(
                    variantIds = variantFamily,
                    selectedStyleId = activeStyleId,
                    hourColor = hourColor,
                    minuteColor = minuteColor,
                    dayColor = dayColor,
                    dotColor = dotColor,
                    supportsColon = supportsColon,
                    supportsBlur = supportsBlur,
                    isBlurEnabled = effectiveBlur,
                    activeTarget = activeTarget,
                    onSelectVariant = { nextId ->
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        activeStyleId = nextId
                        if (!SystemSettingsManager.supportsBlur(nextId)) {
                            isBlurEnabled = false
                        }
                    },
                    onToggleBlur = { next ->
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        isBlurEnabled = next
                    },
                    onSelectTarget = { target ->
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        activeTarget = target
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(top = 4.dp, bottom = 12.dp),
                )
            }
        }
    }

    // MD3E Color Picker ModalBottomSheet
    val currentTarget = activeTarget
    if (currentTarget != null) {
        val (targetTitleRes, initialColor) = when (currentTarget) {
            ClockColorTarget.Hour -> R.string.hour_color to hourColor
            ClockColorTarget.Minute -> R.string.minute_color to minuteColor
            ClockColorTarget.Day -> R.string.day_color to dayColor
            ClockColorTarget.Dot -> R.string.dot_color to dotColor
        }
        ColorPickerBottomSheet(
            targetLabel = stringResource(id = targetTitleRes),
            initialColor = initialColor,
            defaultColor = Color.White,
            onColorSelected = { selected ->
                val selectedArgb = selected.toArgb()
                when (currentTarget) {
                    ClockColorTarget.Hour -> {
                        hourColorArgb = selectedArgb
                        isBlurEnabled = false
                    }
                    ClockColorTarget.Minute -> {
                        minuteColorArgb = selectedArgb
                        isBlurEnabled = false
                    }
                    ClockColorTarget.Day -> dayColorArgb = selectedArgb
                    ClockColorTarget.Dot -> {
                        dotColorArgb = selectedArgb
                        isBlurEnabled = false
                    }
                }
                activeTarget = null
            },
            onApplyToAll = { selected ->
                val selectedArgb = selected.toArgb()
                hourColorArgb = selectedArgb
                minuteColorArgb = selectedArgb
                dayColorArgb = selectedArgb
                dotColorArgb = selectedArgb
                isBlurEnabled = false
                activeTarget = null
            },
            onDismiss = { activeTarget = null },
        )
    }
}

/**
 * Clean, non-fullscreen phone-ratio lockscreen preview card showing only the wallpaper and
 * the live top-weighted clock style without distracting fake device chrome.
 */
@Composable
private fun LockscreenPhonePreviewFrame(
    styleId: Int,
    userWallpaper: ImageBitmap?,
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
    val configuration = LocalConfiguration.current
    val phoneAspect = remember(configuration.screenWidthDp, configuration.screenHeightDp) {
        val shortSide = min(configuration.screenWidthDp, configuration.screenHeightDp).toFloat()
        val longSide = maxOf(configuration.screenWidthDp, configuration.screenHeightDp).toFloat()
        if (longSide > 0f) (shortSide / longSide).coerceIn(0.44f, 0.52f) else 9f / 19.5f
    }

    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        val availW = maxWidth
        val availH = maxHeight
        val frameW: Dp
        val frameH: Dp
        if (availH * phoneAspect <= availW) {
            frameH = availH
            frameW = availH * phoneAspect
        } else {
            frameW = availW
            frameH = availW / phoneAspect
        }

        val frameScale = (frameW.value / 240f).coerceIn(0.65f, 1.2f)
        val cornerRadius = (28f * frameScale).coerceIn(20f, 32f).dp

        Surface(
            shape = RoundedCornerShape(cornerRadius),
            color = Color.Black,
            border = BorderStroke(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
            ),
            shadowElevation = 10.dp,
            modifier = Modifier
                .width(frameW)
                .height(frameH),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                val wallpaperModifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (LockscreenStyleMeta.usesBlurredWallpaper(styleId)) {
                            Modifier.blur(18.dp)
                        } else {
                            Modifier
                        }
                    )
                if (userWallpaper != null) {
                    Image(
                        bitmap = userWallpaper,
                        contentDescription = null,
                        modifier = wallpaperModifier,
                        contentScale = ContentScale.Crop,
                    )
                } else {
                    Image(
                        painter = painterResource(id = R.drawable.setting_bg),
                        contentDescription = null,
                        modifier = wallpaperModifier,
                        contentScale = ContentScale.Crop,
                    )
                }

                // Clean top-weighted live per-style clock preview
                LiveLockscreenStylePreview(
                    styleId = styleId,
                    calendar = calendar,
                    localizedDate = localizedDate,
                    hourColor = hourColor,
                    minuteColor = minuteColor,
                    dayColor = dayColor,
                    dotColor = dotColor,
                    isBlurEnabled = isBlurEnabled,
                    activeTarget = activeTarget,
                    onSelectTarget = onSelectTarget,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(vertical = (12 * frameScale).dp),
                )
            }
        }
    }
}

private data class ColorChannelItem(
    val target: ClockColorTarget,
    val labelRes: Int,
    val color: Color,
    val overriddenByBlur: Boolean,
)

/**
 * Single unified MD3E Expressive Studio Card anchored cleanly at the bottom of the customizer.
 * Uses consistent Material You tonal layering (`surfaceContainerLow` shell -> `surfaceContainerHigh`
 * connected tiles with 20dp outer / 6dp inner corners -> `primaryContainer` / `primary` active pills)
 * so every row aligns with uniform heights, shapes, and contrast in both Light and Dark themes.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun UnifiedEditorStudioCard(
    variantIds: List<Int>,
    selectedStyleId: Int,
    hourColor: Color,
    minuteColor: Color,
    dayColor: Color,
    dotColor: Color,
    supportsColon: Boolean,
    supportsBlur: Boolean,
    isBlurEnabled: Boolean,
    activeTarget: ClockColorTarget?,
    onSelectVariant: (Int) -> Unit,
    onToggleBlur: (Boolean) -> Unit,
    onSelectTarget: (ClockColorTarget) -> Unit,
    modifier: Modifier = Modifier,
) {
    val channels = remember(hourColor, minuteColor, dayColor, dotColor, supportsColon, isBlurEnabled) {
        buildList {
            add(ColorChannelItem(ClockColorTarget.Hour, R.string.hour_color_short, hourColor, isBlurEnabled))
            add(ColorChannelItem(ClockColorTarget.Minute, R.string.minute_color_short, minuteColor, isBlurEnabled))
            if (supportsColon) {
                add(ColorChannelItem(ClockColorTarget.Dot, R.string.dot_color_short, dotColor, isBlurEnabled))
            }
            add(ColorChannelItem(ClockColorTarget.Day, R.string.day_color_short, dayColor, false))
        }
    }

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.96f),
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f),
        ),
        tonalElevation = 4.dp,
        shadowElevation = 12.dp,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Row 1: Style Variant & Blur Controls (unified 44dp height and matched corner geometry)
            when {
                variantIds.size == 2 -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SegmentedVariantBar(
                            variantIds = variantIds,
                            selectedStyleId = selectedStyleId,
                            onSelectVariant = onSelectVariant,
                            modifier = Modifier.weight(if (supportsBlur) 1.45f else 1f),
                        )
                        if (supportsBlur) {
                            UnifiedBlurPill(
                                checked = isBlurEnabled,
                                onCheckedChange = onToggleBlur,
                                modifier = Modifier.weight(0.95f),
                            )
                        }
                    }
                }

                variantIds.size > 2 -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        LazyRow(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            items(variantIds, key = { it }) { variantId ->
                                val variantStyle = StyleConfig.getStyleById(variantId) ?: return@items
                                val isSelected = variantId == selectedStyleId
                                VariantChipItem(
                                    label = stringResource(id = variantStyle.nameResId),
                                    selected = isSelected,
                                    onClick = { if (!isSelected) onSelectVariant(variantId) },
                                )
                            }
                        }
                        if (supportsBlur) {
                            UnifiedBlurPill(
                                checked = isBlurEnabled,
                                onCheckedChange = onToggleBlur,
                            )
                        }
                    }
                }

                supportsBlur -> {
                    // Dedicated full-width MD3E Switch row for styles with Blur but no variant family
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .toggleable(
                                value = isBlurEnabled,
                                role = Role.Switch,
                                onValueChange = onToggleBlur,
                            ),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.BlurOn,
                                    contentDescription = null,
                                    tint = if (isBlurEnabled) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = stringResource(id = R.string.blur_clock),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            ExpressiveSwitch(
                                checked = isBlurEnabled,
                                onCheckedChange = null,
                            )
                        }
                    }
                }
            }

            // Row 2: Connected MD3E Color Swatch Group (outer 20dp, inner 6dp, 3dp gaps)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                channels.forEachIndexed { index, item ->
                    val shape = when {
                        channels.size == 1 -> RoundedCornerShape(20.dp)
                        index == 0 -> RoundedCornerShape(
                            topStart = 20.dp,
                            bottomStart = 20.dp,
                            topEnd = 6.dp,
                            bottomEnd = 6.dp,
                        )
                        index == channels.lastIndex -> RoundedCornerShape(
                            topStart = 6.dp,
                            bottomStart = 6.dp,
                            topEnd = 20.dp,
                            bottomEnd = 20.dp,
                        )
                        else -> RoundedCornerShape(6.dp)
                    }
                    ConnectedColorTile(
                        label = stringResource(id = item.labelRes),
                        color = item.color,
                        selected = activeTarget == item.target,
                        overriddenByBlur = item.overriddenByBlur,
                        shape = shape,
                        onClick = { onSelectTarget(item.target) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SegmentedVariantBar(
    variantIds: List<Int>,
    selectedStyleId: Int,
    onSelectVariant: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier.height(44.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            variantIds.forEach { variantId ->
                val labelRes = LockscreenStyleMeta.variantLabelRes(variantId)
                    ?: StyleConfig.getStyleById(variantId)?.nameResId
                    ?: return@forEach
                val isSelected = variantId == selectedStyleId
                val bgColor by animateColorAsState(
                    targetValue = if (isSelected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        Color.Transparent
                    },
                    animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                    label = "segmentBg",
                )
                val contentColor by animateColorAsState(
                    targetValue = if (isSelected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                    label = "segmentContent",
                )

                Surface(
                    shape = RoundedCornerShape(17.dp),
                    color = bgColor,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(17.dp))
                        .clickable { if (!isSelected) onSelectVariant(variantId) },
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(id = labelRes),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            ),
                            color = contentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun VariantChipItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val bgColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "variantChipBg",
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "variantChipContent",
    )

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = bgColor,
        modifier = Modifier
            .height(44.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                ),
                color = contentColor,
                maxLines = 1,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun UnifiedBlurPill(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.95f else 1f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "blurPillScale",
    )
    val containerColor by animateColorAsState(
        targetValue = if (checked) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "blurPillBg",
    )
    val contentColor by animateColorAsState(
        targetValue = if (checked) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "blurPillContent",
    )

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = containerColor,
        modifier = modifier
            .height(44.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(20.dp))
            .toggleable(
                value = checked,
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.BlurOn,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = stringResource(id = R.string.blur_clock),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (checked) FontWeight.Bold else FontWeight.Medium,
                ),
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ConnectedColorTile(
    label: String,
    color: Color,
    selected: Boolean,
    overriddenByBlur: Boolean,
    shape: RoundedCornerShape,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "connectedTileScale",
    )
    val containerColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "connectedTileBg",
    )
    val labelColor by animateColorAsState(
        targetValue = when {
            selected -> MaterialTheme.colorScheme.onPrimaryContainer
            overriddenByBlur -> MaterialTheme.colorScheme.onSurfaceVariant
            else -> MaterialTheme.colorScheme.onSurface
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "connectedTileLabel",
    )

    Surface(
        shape = shape,
        color = containerColor,
        border = if (selected) {
            BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
        } else {
            null
        },
        modifier = modifier
            .height(52.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onClick,
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (overriddenByBlur) {
                // Clean frosted glass badge instead of muddying the swatch into flat gray
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        .border(
                            BorderStroke(
                                1.5.dp,
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                            ),
                            CircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.BlurOn,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp),
                    )
                }
            } else {
                ColorSwatchCircle(color = color, size = 22.dp)
            }
            Spacer(modifier = Modifier.width(7.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = labelColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun rememberLocalizedDate(calendar: Calendar): String {
    val monthResIds = remember {
        intArrayOf(
            R.string.month_january,
            R.string.month_february,
            R.string.month_march,
            R.string.month_april,
            R.string.month_may,
            R.string.month_june,
            R.string.month_july,
            R.string.month_august,
            R.string.month_september,
            R.string.month_october,
            R.string.month_november,
            R.string.month_december,
        )
    }
    val weekdayResIds = remember {
        intArrayOf(
            R.string.sunday,
            R.string.monday,
            R.string.tuesday,
            R.string.wednesday,
            R.string.thursday,
            R.string.friday,
            R.string.saturday,
        )
    }

    val monthIndex = calendar.get(Calendar.MONTH).coerceIn(0, 11)
    val dayOfMonth = calendar.get(Calendar.DAY_OF_MONTH)
    val weekdayIndex = (calendar.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY).coerceIn(0, 6)

    val monthName = stringResource(id = monthResIds[monthIndex])
    val weekdayName = stringResource(id = weekdayResIds[weekdayIndex])
    return stringResource(id = R.string.date_format, monthName, dayOfMonth, weekdayName)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ColorPickerBottomSheet(
    targetLabel: String,
    initialColor: Color,
    defaultColor: Color = Color.White,
    onColorSelected: (Color) -> Unit,
    onApplyToAll: (Color) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val view = LocalView.current

    val initialHsv = remember(initialColor) { colorToHsv(initialColor) }
    var hue by remember(initialColor) { mutableFloatStateOf(initialHsv[0]) }
    var saturation by remember(initialColor) { mutableFloatStateOf(initialHsv[1]) }
    var brightness by remember(initialColor) { mutableFloatStateOf(initialHsv[2]) }
    var alpha by remember(initialColor) { mutableFloatStateOf(initialColor.alpha) }
    var hexInput by remember(initialColor) { mutableStateOf(formatColorHex(initialColor)) }
    var isHexInvalid by remember(initialColor) { mutableStateOf(false) }

    val selectedColor = remember(hue, saturation, brightness, alpha) {
        Color.hsv(
            hue = hue.coerceIn(0f, 360f) % 360f,
            saturation = saturation.coerceIn(0f, 1f),
            value = brightness.coerceIn(0f, 1f),
            alpha = alpha.coerceIn(0f, 1f),
        )
    }

    val colorScheme = MaterialTheme.colorScheme
    val presetColors = remember(colorScheme) {
        listOf(
            Color.White,
            colorScheme.primary,
            colorScheme.secondary,
            colorScheme.tertiary,
            colorScheme.primaryContainer,
            colorScheme.tertiaryContainer,
            Color(0xFFFFD54F),
            Color(0xFFFF8A65),
            Color(0xFFF06292),
            Color(0xFF4FC3F7),
            Color(0xFF81C784),
            Color(0xFF212121),
        ).distinctBy { it.toArgb() }
    }

    fun applyPickedColor(color: Color) {
        val hsv = colorToHsv(color)
        hue = hsv[0]
        saturation = hsv[1]
        brightness = hsv[2]
        alpha = color.alpha
        hexInput = formatColorHex(color)
        isHexInvalid = false
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Sheet Header with Target Pill & Live Preview
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(id = R.string.select_color),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = targetLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Row(
                        modifier = Modifier.padding(
                            start = 6.dp,
                            end = 12.dp,
                            top = 6.dp,
                            bottom = 6.dp,
                        ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ColorSwatchCircle(color = selectedColor, size = 28.dp)
                        Text(
                            text = "#${formatColorHex(selectedColor)}",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = FontFamily.Monospace,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            // Quick Preset Swatches (including Material You Dynamic accents)
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(id = R.string.preset_colors),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(horizontal = 2.dp),
                ) {
                    items(presetColors) { preset ->
                        val isMatch = preset.toArgb() == selectedColor.toArgb()
                        val ringColor by animateColorAsState(
                            targetValue = if (isMatch) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                Color.Transparent
                            },
                            animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                            label = "presetRing",
                        )
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .border(BorderStroke(2.5.dp, ringColor), CircleShape)
                                .padding(4.dp)
                                .clickable {
                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    applyPickedColor(preset)
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            ColorSwatchCircle(color = preset, size = 32.dp)
                        }
                    }
                }
            }

            // Seamless HSV Color Wheel synced with selected hue/saturation/brightness
            ExpressiveColorWheel(
                hue = hue,
                saturation = saturation,
                brightness = brightness,
                selectedColor = selectedColor,
                modifier = Modifier.size(204.dp),
                onHueSaturationChanged = { newHue, newSat ->
                    hue = newHue
                    saturation = newSat
                    val updated = Color.hsv(
                        hue = newHue.coerceIn(0f, 360f) % 360f,
                        saturation = newSat.coerceIn(0f, 1f),
                        value = brightness.coerceIn(0f, 1f),
                        alpha = alpha.coerceIn(0f, 1f),
                    )
                    hexInput = formatColorHex(updated)
                    isHexInvalid = false
                },
            )

            // Brightness & Opacity Sliders
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WbSunny,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = stringResource(id = R.string.brightness),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            Text(
                                text = "${(brightness * 100f).roundToInt()}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Slider(
                            value = brightness,
                            onValueChange = { newValue ->
                                brightness = newValue
                                val updated = Color.hsv(
                                    hue = hue.coerceIn(0f, 360f) % 360f,
                                    saturation = saturation.coerceIn(0f, 1f),
                                    value = newValue.coerceIn(0f, 1f),
                                    alpha = alpha.coerceIn(0f, 1f),
                                )
                                hexInput = formatColorHex(updated)
                                isHexInvalid = false
                            },
                            valueRange = 0f..1f,
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Opacity,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = stringResource(id = R.string.opacity),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            Text(
                                text = "${(alpha * 100f).roundToInt()}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Slider(
                            value = alpha,
                            onValueChange = { newAlpha ->
                                alpha = newAlpha
                                val updated = Color.hsv(
                                    hue = hue.coerceIn(0f, 360f) % 360f,
                                    saturation = saturation.coerceIn(0f, 1f),
                                    value = brightness.coerceIn(0f, 1f),
                                    alpha = newAlpha.coerceIn(0f, 1f),
                                )
                                hexInput = formatColorHex(updated)
                                isHexInvalid = false
                            },
                            valueRange = 0.1f..1f,
                        )
                    }
                }
            }

            // Hex Input supporting both RRGGBB (6) and AARRGGBB (8)
            OutlinedTextField(
                value = hexInput,
                onValueChange = { rawInput ->
                    val cleaned = rawInput
                        .removePrefix("#")
                        .uppercase(Locale.US)
                        .filter { it in '0'..'9' || it in 'A'..'F' }
                        .take(8)
                    hexInput = cleaned
                    val parsed = parseHexColorOrNull(cleaned)
                    if (parsed != null) {
                        val hsv = colorToHsv(parsed)
                        hue = hsv[0]
                        saturation = hsv[1]
                        brightness = hsv[2]
                        alpha = parsed.alpha
                        isHexInvalid = false
                    } else {
                        isHexInvalid = cleaned.isNotEmpty()
                    }
                },
                label = { Text(stringResource(id = R.string.hex_color_input)) },
                placeholder = { Text(stringResource(id = R.string.hex_color_placeholder)) },
                prefix = {
                    Text(
                        text = "#",
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontFamily = FontFamily.Monospace,
                        ),
                    )
                },
                isError = isHexInvalid,
                shape = RoundedCornerShape(16.dp),
                textStyle = MaterialTheme.typography.bodyLarge.copy(
                    fontFamily = FontFamily.Monospace,
                ),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Characters,
                    keyboardType = KeyboardType.Ascii,
                ),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            // Secondary Quick Actions: Restore Default & Apply to All
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                FilledTonalButton(
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        onColorSelected(defaultColor)
                    },
                    shapes = ButtonDefaults.shapes(),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    ),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RestartAlt,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(id = R.string.reset_default),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                FilledTonalButton(
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                        onApplyToAll(selectedColor)
                    },
                    shapes = ButtonDefaults.shapes(),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    ),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FormatColorFill,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(id = R.string.apply_to_all),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // Primary Cancel / Confirm Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TextButton(
                    onClick = onDismiss,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(text = stringResource(id = R.string.cancel))
                }
                Button(
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                        onColorSelected(selectedColor)
                    },
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = stringResource(id = R.string.confirm))
                }
            }
        }
    }
}

@Composable
private fun ExpressiveColorWheel(
    hue: Float,
    saturation: Float,
    brightness: Float,
    selectedColor: Color,
    modifier: Modifier = Modifier,
    onHueSaturationChanged: (hue: Float, saturation: Float) -> Unit,
) {
    fun Density.handleTouch(offset: Offset, width: Float, height: Float) {
        val center = Offset(width / 2f, height / 2f)
        val radius = min(width, height) / 2f - 6.dp.toPx()
        if (radius <= 0f) return

        val dx = offset.x - center.x
        val dy = offset.y - center.y
        val distance = sqrt(dx.pow(2) + dy.pow(2))
        val clampedDistance = min(distance, radius)
        val newSaturation = (clampedDistance / radius).coerceIn(0f, 1f)
        val angleRad = atan2(dy, dx)
        val newHue = ((angleRad * 180f / PI.toFloat()) + 360f) % 360f

        onHueSaturationChanged(newHue, newSaturation)
    }

    val ringBorderColor = MaterialTheme.colorScheme.outlineVariant

    Canvas(
        modifier = modifier
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { offset ->
                        handleTouch(offset, size.width.toFloat(), size.height.toFloat())
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        handleTouch(change.position, size.width.toFloat(), size.height.toFloat())
                    },
                )
            }
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    handleTouch(offset, size.width.toFloat(), size.height.toFloat())
                }
            },
    ) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = min(size.width, size.height) / 2f - 6.dp.toPx()

        val sweepColors = (0..360 step 30).map { angle ->
            Color.hsv((angle % 360).toFloat(), 1f, 1f)
        }

        drawCircle(
            brush = Brush.sweepGradient(colors = sweepColors, center = center),
            radius = radius,
            center = center,
        )

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = 1f),
                    Color.White.copy(alpha = 0f),
                ),
                center = center,
                radius = radius,
            ),
            radius = radius,
            center = center,
        )

        if (brightness < 1f) {
            drawCircle(
                color = Color.Black.copy(alpha = (1f - brightness).coerceIn(0f, 0.92f)),
                radius = radius,
                center = center,
            )
        }

        drawCircle(
            color = ringBorderColor,
            radius = radius,
            center = center,
            style = Stroke(width = 1.5.dp.toPx()),
        )

        val angleRad = hue * PI.toFloat() / 180f
        val indicatorRadius = saturation.coerceIn(0f, 1f) * radius
        val thumbCenter = Offset(
            x = center.x + cos(angleRad) * indicatorRadius,
            y = center.y + sin(angleRad) * indicatorRadius,
        )

        drawCircle(
            color = Color.Black.copy(alpha = 0.25f),
            radius = 12.dp.toPx(),
            center = thumbCenter,
        )
        drawCircle(
            color = selectedColor.copy(alpha = 1f),
            radius = 9.5.dp.toPx(),
            center = thumbCenter,
        )
        drawCircle(
            color = Color.White,
            radius = 10.dp.toPx(),
            center = thumbCenter,
            style = Stroke(width = 2.5.dp.toPx()),
        )
        drawCircle(
            color = Color.Black.copy(alpha = 0.45f),
            radius = 11.2.dp.toPx(),
            center = thumbCenter,
            style = Stroke(width = 1.dp.toPx()),
        )
    }
}

private fun colorToHsv(color: Color): FloatArray {
    val hsv = FloatArray(3)
    AndroidColor.colorToHSV(color.toArgb(), hsv)
    return hsv
}

private fun formatColorHex(color: Color): String {
    val argb = color.toArgb()
    val alphaByte = (argb ushr 24) and 0xFF
    return if (alphaByte == 0xFF) {
        String.format(Locale.US, "%06X", argb and 0xFFFFFF)
    } else {
        String.format(Locale.US, "%08X", argb)
    }
}

private fun parseHexColorOrNull(hex: String): Color? {
    return when (hex.length) {
        6 -> hex.toLongOrNull(16)?.let { Color(0xFF000000L or it) }
        8 -> hex.toLongOrNull(16)?.let { Color(it) }
        else -> null
    }
}
