package com.photoflow.organizer.presentation.organize

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Size
import com.photoflow.organizer.domain.model.Photo
import com.photoflow.organizer.presentation.theme.PhotoFlowThemeExtras
import kotlinx.coroutines.launch
import kotlin.math.abs

enum class VerticalSwipeAction {
    UP_TRASH,
    DOWN_FAVORITE
}

/**
 * Photo card designed to live inside a HorizontalPager:
 * - Horizontal swiping is handled natively by HorizontalPager with zero animation delay.
 * - Vertical dragging handles Up = Trash and Down = Favorite.
 * - Bounded Coil target size (1600px) + no crossfade ensures instant display from preload cache.
 */
@Composable
fun SwipeablePhotoCard(
    photo: Photo,
    swipeSensitivity: Float,
    swipeAnimationEnabled: Boolean,
    onSwipeUpTrash: () -> Unit,
    onSwipeDownFavorite: () -> Unit,
    onTapFullscreen: () -> Unit,
    onLongPressDetails: () -> Unit,
    onZoomStateChanged: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val semanticColors = PhotoFlowThemeExtras.colors

    val baseThresholdPx = with(density) { 110.dp.toPx() }
    val triggerThresholdPx = (baseThresholdPx / swipeSensitivity.coerceIn(0.5f, 1.5f))

    val verticalOffset = remember(photo.id) { Animatable(0f) }
    var zoomScale by remember(photo.id) { mutableFloatStateOf(1f) }
    var zoomPan by remember(photo.id) { mutableStateOf(Offset.Zero) }

    LaunchedEffect(photo.id) {
        verticalOffset.snapTo(0f)
        zoomScale = 1f
        zoomPan = Offset.Zero
        onZoomStateChanged(false)
    }

    val currentY = verticalOffset.value
    val activeDirection = remember(currentY) {
        when {
            currentY < -20f -> VerticalSwipeAction.UP_TRASH
            currentY > 20f -> VerticalSwipeAction.DOWN_FAVORITE
            else -> null
        }
    }

    val distance = abs(currentY)
    val isThresholdReached = distance >= triggerThresholdPx
    val progressRatio = (distance / triggerThresholdPx).coerceIn(0f, 1f)

    val overlaySpec = when (activeDirection) {
        VerticalSwipeAction.UP_TRASH -> OverlaySpec(
            color = semanticColors.trash,
            icon = Icons.Rounded.DeleteOutline,
            label = if (isThresholdReached) "放開移至垃圾桶" else "上滑移至垃圾桶"
        )
        VerticalSwipeAction.DOWN_FAVORITE -> OverlaySpec(
            color = semanticColors.favorite,
            icon = Icons.Rounded.Favorite,
            label = if (isThresholdReached) "放開加入收藏" else "下滑加入收藏"
        )
        null -> null
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                translationY = currentY
            }
            .pointerInput(photo.id) {
                detectTapGestures(
                    onTap = {
                        if (zoomScale <= 1.02f) {
                            onTapFullscreen()
                        }
                    },
                    onDoubleTap = {
                        if (zoomScale > 1.05f) {
                            zoomScale = 1f
                            zoomPan = Offset.Zero
                            onZoomStateChanged(false)
                        } else {
                            zoomScale = 2.2f
                            onZoomStateChanged(true)
                        }
                    },
                    onLongPress = { onLongPressDetails() }
                )
            }
            .pointerInput(photo.id, swipeSensitivity, swipeAnimationEnabled) {
                val touchSlop = viewConfiguration.touchSlop
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    var lockedVertical = false
                    var totalDx = 0f
                    var totalDy = 0f

                    while (true) {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.isEmpty()) break

                        if (pressed.size >= 2) {
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()
                            val nextScale = (zoomScale * zoomChange).coerceIn(1f, 4f)
                            zoomScale = nextScale
                            val isZoomed = nextScale > 1.02f
                            onZoomStateChanged(isZoomed)
                            zoomPan = if (isZoomed) zoomPan + panChange else Offset.Zero
                            if (verticalOffset.value != 0f) {
                                scope.launch { verticalOffset.snapTo(0f) }
                            }
                            event.changes.forEach { it.consume() }
                        } else {
                            val change = pressed.first()
                            val delta = change.positionChange()
                            if (zoomScale > 1.02f) {
                                zoomPan += delta
                                change.consume()
                            } else {
                                totalDx += delta.x
                                totalDy += delta.y

                                // Only lock vertical gesture when movement is clearly vertical;
                                // horizontal movement passes straight through to HorizontalPager.
                                if (!lockedVertical && abs(totalDy) > touchSlop && abs(totalDy) > abs(totalDx) * 1.2f) {
                                    lockedVertical = true
                                }

                                if (lockedVertical) {
                                    change.consume()
                                    val nextY = verticalOffset.value + delta.y
                                    scope.launch { verticalOffset.snapTo(nextY) }
                                }
                            }
                        }
                    }

                    if (zoomScale <= 1.02f && lockedVertical) {
                        val endY = verticalOffset.value
                        scope.launch {
                            when {
                                endY <= -triggerThresholdPx -> {
                                    if (swipeAnimationEnabled) {
                                        verticalOffset.animateTo(-600f, tween(durationMillis = 120))
                                    }
                                    onSwipeUpTrash()
                                    verticalOffset.snapTo(0f)
                                }
                                endY >= triggerThresholdPx -> {
                                    if (swipeAnimationEnabled) {
                                        verticalOffset.animateTo(600f, tween(durationMillis = 120))
                                    }
                                    onSwipeDownFavorite()
                                    verticalOffset.snapTo(0f)
                                }
                                else -> {
                                    if (swipeAnimationEnabled) {
                                        verticalOffset.animateTo(
                                            0f,
                                            spring(
                                                dampingRatio = Spring.DampingRatioNoBouncy,
                                                stiffness = Spring.StiffnessHigh
                                            )
                                        )
                                    } else {
                                        verticalOffset.snapTo(0f)
                                    }
                                }
                            }
                        }
                    }
                }
            },
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)),
            contentAlignment = Alignment.Center
        ) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(photo.uri)
                    .size(Size(1600, 1600))
                    .crossfade(false)
                    .build(),
                contentDescription = photo.fileName,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = zoomScale
                        scaleY = zoomScale
                        translationX = zoomPan.x
                        translationY = zoomPan.y
                    }
            )

            if (overlaySpec != null && progressRatio > 0.08f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(overlaySpec.color.copy(alpha = 0.28f * progressRatio)),
                    contentAlignment = Alignment.Center
                ) {
                    AnimatedVisibility(
                        visible = true,
                        enter = fadeIn(tween(80)),
                        exit = fadeOut(tween(80))
                    ) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = overlaySpec.color.copy(
                                alpha = if (isThresholdReached) 0.95f else 0.78f
                            ),
                            shadowElevation = 6.dp
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = overlaySpec.icon,
                                    contentDescription = overlaySpec.label,
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = overlaySpec.label,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }

            if (photo.isFavorite && overlaySpec == null) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = semanticColors.favorite.copy(alpha = 0.92f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Favorite,
                        contentDescription = "已收藏",
                        tint = Color.White,
                        modifier = Modifier
                            .padding(8.dp)
                            .size(18.dp)
                    )
                }
            }
        }
    }
}

private data class OverlaySpec(
    val color: Color,
    val icon: ImageVector,
    val label: String
)
