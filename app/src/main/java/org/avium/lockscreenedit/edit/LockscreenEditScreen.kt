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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.FormatColorFill
import androidx.compose.material.icons.rounded.Height
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Opacity
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.TonalToggleButton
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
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
    // Full-bleed lockscreen wallpaper background uses light system bar icons
    SystemBarsAppearanceEffect(darkIcons = false)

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
    var hourColor by remember(styleId) { mutableStateOf(Color(initialAppearance.hour)) }
    var minuteColor by remember(styleId) { mutableStateOf(Color(initialAppearance.minute)) }
    var dayColor by remember(styleId) { mutableStateOf(Color(initialAppearance.day)) }
    var dotColor by remember(styleId) { mutableStateOf(Color(initialAppearance.dot)) }
    var isBlurEnabled by remember(styleId) { mutableStateOf(initialAppearance.blur) }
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

    Box(modifier = Modifier.fillMaxSize()) {
        // Real user lockscreen wallpaper with automatic fallback to bundled setting_bg
        val backdropModifier = Modifier
            .fillMaxSize()
            .then(
                if (LockscreenStyleMeta.usesBlurredWallpaper(activeStyleId)) {
                    Modifier.blur(20.dp)
                } else {
                    Modifier
                }
            )
        if (userWallpaper != null) {
            Image(
                bitmap = userWallpaper,
                contentDescription = null,
                modifier = backdropModifier,
                contentScale = ContentScale.Crop,
            )
        } else {
            Image(
                painter = painterResource(id = R.drawable.setting_bg),
                contentDescription = null,
                modifier = backdropModifier,
                contentScale = ContentScale.Crop,
            )
        }

        // Subtle protective top & bottom gradient scrims
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Black.copy(alpha = 0.48f), Color.Transparent),
                    )
                ),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.56f)),
                    )
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .displayCutoutPadding(),
        ) {
            // Expressive Floating Top Bar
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
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = Color.Black.copy(alpha = 0.42f),
                        contentColor = Color.White,
                    ),
                )

                if (style != null) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.38f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                    ) {
                        Text(
                            text = stringResource(id = style.nameResId),
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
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
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    LiveLockscreenStylePreview(
                        styleId = activeStyleId,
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
                            .weight(1.1f)
                            .fillMaxHeight(),
                    )

                    Column(
                        modifier = Modifier
                            .weight(0.9f)
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        EditorContextualBar(
                            variantIds = variantFamily,
                            selectedStyleId = activeStyleId,
                            supportsBlur = supportsBlur,
                            isBlurEnabled = effectiveBlur,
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
                        )
                        EqualWidthColorDock(
                            hourColor = hourColor,
                            minuteColor = minuteColor,
                            dayColor = dayColor,
                            dotColor = dotColor,
                            supportsColon = supportsColon,
                            isBlurEnabled = effectiveBlur,
                            activeTarget = activeTarget,
                            onSelectTarget = { target ->
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                activeTarget = target
                            },
                        )
                    }
                }
            } else {
                // Portrait: generous full-proportion live preview + minimal floating dock
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 8.dp),
                ) {
                    LiveLockscreenStylePreview(
                        styleId = activeStyleId,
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
                    Icon(
                        imageVector = Icons.Rounded.LockOpen,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.65f),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 10.dp)
                            .size(22.dp),
                    )
                }

                // Slim two-tier floating bottom controls — zero hidden scroll, zero obstruction
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    EditorContextualBar(
                        variantIds = variantFamily,
                        selectedStyleId = activeStyleId,
                        supportsBlur = supportsBlur,
                        isBlurEnabled = effectiveBlur,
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
                    )

                    EqualWidthColorDock(
                        hourColor = hourColor,
                        minuteColor = minuteColor,
                        dayColor = dayColor,
                        dotColor = dotColor,
                        supportsColon = supportsColon,
                        isBlurEnabled = effectiveBlur,
                        activeTarget = activeTarget,
                        onSelectTarget = { target ->
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            activeTarget = target
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                    )
                }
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
                when (currentTarget) {
                    ClockColorTarget.Hour -> {
                        hourColor = selected
                        isBlurEnabled = false
                    }
                    ClockColorTarget.Minute -> {
                        minuteColor = selected
                        isBlurEnabled = false
                    }
                    ClockColorTarget.Day -> dayColor = selected
                    ClockColorTarget.Dot -> {
                        dotColor = selected
                        isBlurEnabled = false
                    }
                }
                activeTarget = null
            },
            onApplyToAll = { selected ->
                hourColor = selected
                minuteColor = selected
                dayColor = selected
                dotColor = selected
                isBlurEnabled = false
                activeTarget = null
            },
            onDismiss = { activeTarget = null },
        )
    }
}

/**
 * Tier 1 contextual bar: pairs semantic variant controls (e.g. Tall vs Extra Tall stretch height,
 * Stacked vs Aligned layout, or Apple 1..6 font styles) with an always-visible Glass/Blur pill.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun EditorContextualBar(
    variantIds: List<Int>,
    selectedStyleId: Int,
    supportsBlur: Boolean,
    isBlurEnabled: Boolean,
    onSelectVariant: (Int) -> Unit,
    onToggleBlur: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (variantIds.isEmpty() && !supportsBlur) return

    val isStretchPair = selectedStyleId == 5 || selectedStyleId == 6
    val isCompactPair = variantIds.size == 2

    if (isCompactPair) {
        // Fit both semantic variant pills + Glass/Blur pill cleanly in one centered row
        Row(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.42f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
            ) {
                Row(
                    modifier = Modifier.padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (isStretchPair) {
                        Icon(
                            imageVector = Icons.Rounded.Height,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.75f),
                            modifier = Modifier.padding(start = 6.dp).size(16.dp),
                        )
                    }
                    variantIds.forEach { variantId ->
                        val labelRes = LockscreenStyleMeta.variantLabelRes(variantId)
                            ?: StyleConfig.getStyleById(variantId)?.nameResId
                            ?: return@forEach
                        val isSelected = variantId == selectedStyleId
                        TonalToggleButton(
                            checked = isSelected,
                            onCheckedChange = { if (!isSelected) onSelectVariant(variantId) },
                            shapes = ToggleButtonDefaults.shapes(),
                            colors = ToggleButtonDefaults.tonalToggleButtonColors(
                                containerColor = Color.Transparent,
                                contentColor = Color.White.copy(alpha = 0.85f),
                                checkedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                checkedContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier.height(32.dp),
                        ) {
                            Text(
                                text = stringResource(id = labelRes),
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            if (supportsBlur) {
                Spacer(modifier = Modifier.width(8.dp))
                BlurTogglePill(
                    isBlurEnabled = isBlurEnabled,
                    onToggleBlur = onToggleBlur,
                )
            }
        }
    } else {
        Column(
            modifier = modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (supportsBlur) {
                BlurTogglePill(
                    isBlurEnabled = isBlurEnabled,
                    onToggleBlur = onToggleBlur,
                )
            }
            if (variantIds.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    items(variantIds, key = { it }) { variantId ->
                        val variantStyle = StyleConfig.getStyleById(variantId) ?: return@items
                        val isSelected = variantId == selectedStyleId
                        TonalToggleButton(
                            checked = isSelected,
                            onCheckedChange = { if (!isSelected) onSelectVariant(variantId) },
                            shapes = ToggleButtonDefaults.shapes(),
                            colors = ToggleButtonDefaults.tonalToggleButtonColors(
                                containerColor = Color.Black.copy(alpha = 0.42f),
                                contentColor = Color.White.copy(alpha = 0.88f),
                                checkedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                checkedContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                            modifier = Modifier.height(34.dp),
                        ) {
                            Text(
                                text = stringResource(id = variantStyle.nameResId),
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BlurTogglePill(
    isBlurEnabled: Boolean,
    onToggleBlur: (Boolean) -> Unit,
) {
    TonalToggleButton(
        checked = isBlurEnabled,
        onCheckedChange = onToggleBlur,
        shapes = ToggleButtonDefaults.shapes(),
        colors = ToggleButtonDefaults.tonalToggleButtonColors(
            containerColor = Color.Black.copy(alpha = 0.46f),
            contentColor = Color.White,
            checkedContainerColor = MaterialTheme.colorScheme.primary,
            checkedContentColor = MaterialTheme.colorScheme.onPrimary,
        ),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
        modifier = Modifier.height(38.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.BlurOn,
            contentDescription = null,
            modifier = Modifier.size(17.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = stringResource(id = R.string.blur_clock),
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
        )
    }
}

/**
 * Tier 2 full-width equal-weight color capsule: displays ONLY the color channels supported by the
 * active lockscreen style so every button fits on screen with zero hidden horizontal scroll.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun EqualWidthColorDock(
    hourColor: Color,
    minuteColor: Color,
    dayColor: Color,
    dotColor: Color,
    supportsColon: Boolean,
    isBlurEnabled: Boolean,
    activeTarget: ClockColorTarget?,
    onSelectTarget: (ClockColorTarget) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f),
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
        ),
        tonalElevation = 6.dp,
        shadowElevation = 8.dp,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DockColorTile(
                label = stringResource(id = R.string.hour_color_short),
                color = hourColor,
                selected = activeTarget == ClockColorTarget.Hour,
                dimmed = isBlurEnabled,
                onClick = { onSelectTarget(ClockColorTarget.Hour) },
                modifier = Modifier.weight(1f),
            )

            DockColorTile(
                label = stringResource(id = R.string.minute_color_short),
                color = minuteColor,
                selected = activeTarget == ClockColorTarget.Minute,
                dimmed = isBlurEnabled,
                onClick = { onSelectTarget(ClockColorTarget.Minute) },
                modifier = Modifier.weight(1f),
            )

            if (supportsColon) {
                DockColorTile(
                    label = stringResource(id = R.string.dot_color_short),
                    color = dotColor,
                    selected = activeTarget == ClockColorTarget.Dot,
                    dimmed = isBlurEnabled,
                    onClick = { onSelectTarget(ClockColorTarget.Dot) },
                    modifier = Modifier.weight(1f),
                )
            }

            DockColorTile(
                label = stringResource(id = R.string.day_color_short),
                color = dayColor,
                selected = activeTarget == ClockColorTarget.Day,
                dimmed = false,
                onClick = { onSelectTarget(ClockColorTarget.Day) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DockColorTile(
    label: String,
    color: Color,
    selected: Boolean,
    dimmed: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "dockChipScale",
    )
    val containerColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceBright
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "dockChipBg",
    )

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = containerColor,
        border = if (selected) {
            BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
        } else {
            BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.30f))
        },
        modifier = modifier
            .height(48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (dimmed) 0.55f else 1f
            }
            .clip(RoundedCornerShape(18.dp))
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
            ColorSwatchCircle(color = color, size = 20.dp)
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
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
    fun handleTouch(offset: Offset, width: Float, height: Float) {
        val center = Offset(width / 2f, height / 2f)
        val radius = min(width, height) / 2f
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
