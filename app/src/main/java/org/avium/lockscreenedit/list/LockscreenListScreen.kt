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

package org.avium.lockscreenedit.list

import android.content.res.Configuration
import android.view.HapticFeedbackConstants
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.TonalToggleButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import kotlin.math.absoluteValue
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import org.avium.lockscreenedit.R
import org.avium.lockscreenedit.config.StyleConfig
import org.avium.lockscreenedit.ui.components.ExpressivePagerIndicator
import org.avium.lockscreenedit.ui.components.ExpressiveTonalIconButton
import org.avium.lockscreenedit.ui.components.SystemBarsAppearanceEffect
import org.avium.lockscreenedit.ui.components.rememberAsyncPreviewBitmap
import org.avium.lockscreenedit.utils.SystemSettingsManager
import org.avium.lockscreenedit.viewmodel.LockscreenViewModel

private const val CUSTOM_ZIP_STYLE_ID = 99
private const val SAVED_CUSTOM_ZIP_TYPE = 19

private data class StyleCategory(
    val id: String,
    val labelResId: Int,
    val styleIds: Set<Int>,
    val jumpTargetStyleId: Int,
)

private val STYLE_CATEGORIES = listOf(
    StyleCategory("art", R.string.category_art, setOf(1, 2, 3, 4), 1),
    StyleCategory("tall", R.string.category_tall, setOf(5, 6), 5),
    StyleCategory("classic", R.string.category_classic, setOf(8, 9, 10), 8),
    StyleCategory("apple", R.string.category_apple, setOf(11, 12, 13, 14, 15, 16), 11),
    StyleCategory("music", R.string.category_music, setOf(18), 18),
    StyleCategory("custom", R.string.category_custom, setOf(99), 99),
)

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LockscreenListScreen(
    navController: NavController,
    viewModel: LockscreenViewModel = viewModel(),
    activity: ComponentActivity,
) {
    val isDark = isSystemInDarkTheme()
    SystemBarsAppearanceEffect(darkIcons = !isDark)

    val context = LocalContext.current
    val view = LocalView.current
    val density = LocalDensity.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val isImporting by viewModel.isImporting.collectAsState()

    var activeStyleId by remember { mutableIntStateOf(SystemSettingsManager.getCurrentStyleId(context)) }
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                activeStyleId = SystemSettingsManager.getCurrentStyleId(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val initialPage = remember {
        val index = StyleConfig.availableStyles.indexOfFirst {
            it.id == activeStyleId ||
                (activeStyleId == SAVED_CUSTOM_ZIP_TYPE && it.id == CUSTOM_ZIP_STYLE_ID)
        }
        if (index >= 0) index else 0
    }

    val pagerState = rememberPagerState(
        initialPage = initialPage,
        pageCount = { StyleConfig.getStyleCount() },
    )

    var lastSettledPage by remember { mutableIntStateOf(initialPage) }
    LaunchedEffect(pagerState.settledPage) {
        if (pagerState.settledPage != lastSettledPage) {
            lastSettledPage = pagerState.settledPage
            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        }
    }

    val filePickerLauncher =
        rememberLauncherForActivityResult(contract = ActivityResultContracts.OpenDocument()) { uri ->
            uri?.let {
                viewModel.importAndApplyCustomZipAsync(context, it) { applied ->
                    if (applied) activity.finish()
                }
            }
        }

    val selectedStyle = viewModel.clockStyles[pagerState.currentPage]

    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    val fastSpatialFloat = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    val fastSpatialIntOffset = MaterialTheme.motionScheme.fastSpatialSpec<IntOffset>()
    val fastEffectsFloat = MaterialTheme.motionScheme.fastEffectsSpec<Float>()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        contentWindowInsets = WindowInsets.safeDrawing,
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Expressive Top Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            horizontal = 16.dp,
                            vertical = if (isLandscape) 6.dp else 12.dp,
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    ExpressiveTonalIconButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = stringResource(id = R.string.exit),
                        onClick = { activity.finish() },
                    )

                    // Center style title + active badge / description
                    AnimatedContent(
                        targetState = selectedStyle,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 12.dp),
                        transitionSpec = {
                            (fadeIn(fastEffectsFloat) +
                                slideInVertically(
                                    initialOffsetY = { it / 3 },
                                    animationSpec = fastSpatialIntOffset,
                                )) togetherWith
                                (fadeOut(fastEffectsFloat) +
                                    slideOutVertically(
                                        targetOffsetY = { -it / 3 },
                                        animationSpec = fastSpatialIntOffset,
                                    ))
                        },
                        label = "styleHeaderTitle",
                    ) { style ->
                        val description =
                            StyleConfig.getStyleDescription(context, style.id).trim()
                        val isCurrent =
                            style.id == activeStyleId ||
                                (activeStyleId == SAVED_CUSTOM_ZIP_TYPE &&
                                    style.id == CUSTOM_ZIP_STYLE_ID)

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = stringResource(id = style.nameResId),
                                    style = if (isLandscape) {
                                        MaterialTheme.typography.titleLarge
                                    } else {
                                        MaterialTheme.typography.headlineSmall
                                    },
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                if (isCurrent) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(
                                                horizontal = 8.dp,
                                                vertical = 3.dp,
                                            ),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.size(12.dp),
                                            )
                                            Text(
                                                text = stringResource(id = R.string.current_style),
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontWeight = FontWeight.Bold,
                                                ),
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            )
                                        }
                                    }
                                }
                            }
                            if (description.isNotEmpty() && !isLandscape) {
                                Text(
                                    text = description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    // Page count pill for spatial orientation & symmetry
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    ) {
                        Text(
                            text = "${pagerState.currentPage + 1}/${viewModel.clockStyles.size}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                }

                // Synchronized MD3E Category Quick-Jump Strip
                if (!isLandscape) {
                    val categoryListState = rememberLazyListState()
                    val activeCategoryIndex = remember(selectedStyle.id) {
                        STYLE_CATEGORIES.indexOfFirst { selectedStyle.id in it.styleIds }
                            .coerceAtLeast(0)
                    }
                    LaunchedEffect(activeCategoryIndex) {
                        categoryListState.animateScrollToItem(activeCategoryIndex)
                    }
                    LazyRow(
                        state = categoryListState,
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp),
                    ) {
                        items(STYLE_CATEGORIES, key = { it.id }) { category ->
                            val isActiveCategory = selectedStyle.id in category.styleIds
                            TonalToggleButton(
                                checked = isActiveCategory,
                                onCheckedChange = {
                                    val targetIndex = viewModel.clockStyles.indexOfFirst {
                                        it.id == category.jumpTargetStyleId
                                    }
                                    if (targetIndex >= 0 && targetIndex != pagerState.currentPage) {
                                        view.performHapticFeedback(
                                            HapticFeedbackConstants.CLOCK_TICK
                                        )
                                        scope.launch { pagerState.animateScrollToPage(targetIndex) }
                                    }
                                },
                                shapes = ToggleButtonDefaults.shapes(),
                                colors = ToggleButtonDefaults.tonalToggleButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    checkedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    checkedContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                ),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                modifier = Modifier.height(34.dp),
                            ) {
                                Text(
                                    text = stringResource(id = category.labelResId),
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }

                // Hero Preview Carousel — fits cleanly inside available space in both orientations
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    val aspectRatio = if (isLandscape) 19f / 9f else 9f / 19f
                    val verticalMargin = if (isLandscape) 8.dp else 16.dp
                    val availableHeight = (maxHeight - verticalMargin * 2).coerceAtLeast(160.dp)
                    val maxCardWidth = (maxWidth - if (isLandscape) 120.dp else 72.dp)
                        .coerceAtLeast(140.dp)

                    val cardWidth: Dp
                    val cardHeight: Dp
                    if (availableHeight * aspectRatio <= maxCardWidth) {
                        cardHeight = availableHeight
                        cardWidth = availableHeight * aspectRatio
                    } else {
                        cardWidth = maxCardWidth
                        cardHeight = maxCardWidth / aspectRatio
                    }

                    val horizontalContentPadding =
                        ((maxWidth - cardWidth) / 2f).coerceAtLeast(16.dp)

                    HorizontalPager(
                        state = pagerState,
                        contentPadding = PaddingValues(horizontal = horizontalContentPadding),
                        pageSpacing = 14.dp,
                        beyondViewportPageCount = 1,
                        userScrollEnabled = !isImporting,
                        modifier = Modifier.fillMaxSize(),
                    ) { page ->
                        val style = viewModel.clockStyles[page]
                        val isCentered = pagerState.currentPage == page
                        val isCurrentApplied =
                            style.id == activeStyleId ||
                                (activeStyleId == SAVED_CUSTOM_ZIP_TYPE &&
                                    style.id == CUSTOM_ZIP_STYLE_ID)

                        val previewResId =
                            if (isLandscape && style.id != CUSTOM_ZIP_STYLE_ID) {
                                getPadPreviewResource(style.previewResId)
                            } else {
                                style.previewResId
                            }

                        val borderColor by animateColorAsState(
                            targetValue = when {
                                isCentered && isCurrentApplied ->
                                    MaterialTheme.colorScheme.primary
                                isCentered ->
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                                else ->
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                            },
                            animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                            label = "cardBorderColor",
                        )
                        val borderWidth by animateDpAsState(
                            targetValue = if (isCentered) 2.5.dp else 1.dp,
                            animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                            label = "cardBorderWidth",
                        )
                        val shadowElevation by animateDpAsState(
                            targetValue = if (isCentered) 12.dp else 2.dp,
                            animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                            label = "cardElevation",
                        )

                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Surface(
                                shape = RoundedCornerShape(if (isLandscape) 26.dp else 32.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(borderWidth, borderColor),
                                shadowElevation = shadowElevation,
                                modifier = Modifier
                                    .width(cardWidth)
                                    .height(cardHeight)
                                    .graphicsLayer {
                                        val pageOffset =
                                            ((pagerState.currentPage - page) +
                                                    pagerState.currentPageOffsetFraction)
                                                .absoluteValue
                                        val clamped = pageOffset.coerceIn(0f, 1f)

                                        val scale = lerp(
                                            start = 0.87f,
                                            stop = 1f,
                                            fraction = 1f - clamped,
                                        )
                                        scaleX = scale
                                        scaleY = scale
                                        alpha = lerp(
                                            start = 0.52f,
                                            stop = 1f,
                                            fraction = 1f - clamped,
                                        )
                                        translationY = lerp(
                                            start = 12.dp.toPx(),
                                            stop = 0f,
                                            fraction = 1f - clamped,
                                        )
                                    }
                                    .clickable {
                                        if (!isCentered) {
                                            scope.launch { pagerState.animateScrollToPage(page) }
                                        } else if (style.id == CUSTOM_ZIP_STYLE_ID && !isImporting) {
                                            view.performHapticFeedback(
                                                HapticFeedbackConstants.CLOCK_TICK
                                            )
                                            filePickerLauncher.launch(arrayOf("application/zip"))
                                        }
                                    },
                            ) {
                                if (style.id == CUSTOM_ZIP_STYLE_ID) {
                                    CustomZipPreview(
                                        isLandscape = isLandscape,
                                        isImporting = isImporting,
                                    )
                                } else {
                                    val targetW = with(density) { cardWidth.toPx().roundToInt() }
                                    val targetH = with(density) { cardHeight.toPx().roundToInt() }
                                    val previewBitmap = rememberAsyncPreviewBitmap(
                                        resId = previewResId,
                                        targetWidthPx = targetW,
                                        targetHeightPx = targetH,
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (previewBitmap != null) {
                                            Image(
                                                bitmap = previewBitmap,
                                                contentDescription = stringResource(id = style.nameResId),
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        }
                                        // Subtle inner vignette at bottom for depth
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(64.dp)
                                                .align(Alignment.BottomCenter)
                                                .background(
                                                    Brush.verticalGradient(
                                                        colors = listOf(
                                                            Color.Transparent,
                                                            Color.Black.copy(alpha = 0.25f),
                                                        ),
                                                    )
                                                ),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Sliding Expressive Pager Indicator
                ExpressivePagerIndicator(
                    pageCount = viewModel.clockStyles.size,
                    currentPage = pagerState.currentPage,
                    onPageSelected = { target ->
                        scope.launch { pagerState.animateScrollToPage(target) }
                    },
                    modifier = Modifier.padding(top = 4.dp, bottom = if (isLandscape) 8.dp else 14.dp),
                )

                // MD3E Floating Action Toolbar
                HorizontalFloatingToolbar(
                    expanded = true,
                    colors = FloatingToolbarDefaults.standardFloatingToolbarColors(
                        toolbarContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    ),
                    modifier = Modifier.padding(
                        bottom = if (isLandscape) 8.dp else 16.dp,
                        start = 16.dp,
                        end = 16.dp,
                    ),
                ) {
                    AnimatedContent(
                        targetState = selectedStyle.id == CUSTOM_ZIP_STYLE_ID,
                        transitionSpec = {
                            (fadeIn(fastEffectsFloat) +
                                scaleIn(initialScale = 0.92f, animationSpec = fastSpatialFloat)) togetherWith
                                (fadeOut(fastEffectsFloat) +
                                    scaleOut(targetScale = 0.92f, animationSpec = fastSpatialFloat))
                        },
                        label = "toolbarActions",
                    ) { isCustomZip ->
                        if (isCustomZip) {
                            Button(
                                onClick = {
                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    filePickerLauncher.launch(arrayOf("application/zip"))
                                },
                                enabled = !isImporting,
                                shapes = ButtonDefaults.shapes(),
                                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FileOpen,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(id = R.string.custom_zip_import),
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }
                        } else {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                FilledTonalButton(
                                    onClick = {
                                        view.performHapticFeedback(
                                            HapticFeedbackConstants.CLOCK_TICK
                                        )
                                        navController.navigate("edit/${selectedStyle.id}")
                                    },
                                    shapes = ButtonDefaults.shapes(),
                                    colors = ButtonDefaults.filledTonalButtonColors(
                                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                    ),
                                    contentPadding = PaddingValues(
                                        horizontal = 20.dp,
                                        vertical = 12.dp,
                                    ),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Palette,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = stringResource(id = R.string.customize),
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                }

                                Button(
                                    onClick = {
                                        view.performHapticFeedback(
                                            HapticFeedbackConstants.CONFIRM
                                        )
                                        if (viewModel.onApply(context, selectedStyle.id)) {
                                            activity.finish()
                                        }
                                    },
                                    shapes = ButtonDefaults.shapes(),
                                    contentPadding = PaddingValues(
                                        horizontal = 24.dp,
                                        vertical = 12.dp,
                                    ),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = stringResource(id = R.string.apply),
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Full-screen importing scrim with MD3E morphing LoadingIndicator
            AnimatedVisibility(
                visible = isImporting,
                enter = fadeIn(fastEffectsFloat),
                exit = fadeOut(fastEffectsFloat),
                modifier = Modifier.fillMaxSize(),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.45f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        shape = RoundedCornerShape(28.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        tonalElevation = 6.dp,
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 32.dp, vertical = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            LoadingIndicator(modifier = Modifier.size(48.dp))
                            Text(
                                text = stringResource(id = R.string.importing_theme),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun getPadPreviewResource(phonePreviewResId: Int): Int {
    return when (phonePreviewResId) {
        R.drawable.preview_style_1 -> R.drawable.preview_style_pad_1
        R.drawable.preview_style_2 -> R.drawable.preview_style_pad_2
        R.drawable.preview_style_3 -> R.drawable.preview_style_pad_3
        R.drawable.preview_style_4 -> R.drawable.preview_style_pad_4
        R.drawable.preview_style_5 -> R.drawable.preview_style_pad_5
        R.drawable.preview_style_6 -> R.drawable.preview_style_pad_6
        R.drawable.preview_style_8 -> R.drawable.preview_style_pad_8
        R.drawable.preview_style_9 -> R.drawable.preview_style_pad_9
        R.drawable.preview_style_10 -> R.drawable.preview_style_pad_10
        R.drawable.preview_style_11 -> R.drawable.preview_style_pad_11
        R.drawable.preview_style_12 -> R.drawable.preview_style_pad_12
        R.drawable.preview_style_13 -> R.drawable.preview_style_pad_13
        R.drawable.preview_style_14 -> R.drawable.preview_style_pad_14
        R.drawable.preview_style_15 -> R.drawable.preview_style_pad_15
        R.drawable.preview_style_16 -> R.drawable.preview_style_pad_16
        R.drawable.preview_style_17 -> R.drawable.preview_style_pad_17
        else -> phonePreviewResId
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CustomZipPreview(
    isLandscape: Boolean = false,
    isImporting: Boolean = false,
) {
    val badgeShape = MaterialShapes.Cookie9Sided.toShape()
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.surfaceContainerHigh,
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                        MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.28f),
                    ),
                )
            )
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (isLandscape) 10.dp else 16.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(if (isLandscape) 72.dp else 96.dp)
                    .clip(badgeShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                if (isImporting) {
                    LoadingIndicator(
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(44.dp),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.FolderZip,
                        contentDescription = stringResource(id = R.string.custom_zip_import),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(if (isLandscape) 34.dp else 44.dp),
                    )
                }
            }

            Text(
                text = stringResource(id = R.string.lockscreen_style_custom_zip),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )

            Text(
                text = stringResource(id = R.string.custom_zip_tap_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}
