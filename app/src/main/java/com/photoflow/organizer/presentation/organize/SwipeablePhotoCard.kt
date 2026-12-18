package com.photoflow.organizer.presentation.organize

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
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
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.photoflow.organizer.domain.model.Photo
import com.photoflow.organizer.presentation.theme.PhotoFlowThemeExtras
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

enum class SwipeDirection {
    UP,
    DOWN,
    LEFT,
    RIGHT
}

@Composable
fun SwipeablePhotoCard(
    photo: Photo,
    swipeSensitivity: Float,
    swipeAnimationEnabled: Boolean,
    onSwipeUpTrash: () -> Unit,
    onSwipeDownFavorite: () -> Unit,
    onSwipeLeftNext: () -> Unit,
    onSwipeRightPrevious: () -> Unit,
    onTapFullscreen: () -> Unit,
    onLongPressDetails: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val semanticColors = PhotoFlowThemeExtras.colors

    val baseThresholdPx = with(density) { 120.dp.toPx() }
    val triggerThresholdPx = (baseThresholdPx / swipeSensitivity.coerceIn(0.5f, 1.5f))

    val cardOffset = remember(photo.id) { Animatable(Offset.Zero, Offset.VectorConverter) }
    var zoomScale by remember(photo.id) { mutableFloatStateOf(1f) }
    var zoomPan by remember(photo.id) { mutableStateOf(Offset.Zero) }

    LaunchedEffect(photo.id) {
        cardOffset.snapTo(Offset.Zero)
        zoomScale = 1f
        zoomPan = Offset.Zero
    }

    val currentOffset = cardOffset.value
    val activeDirection = remember(currentOffset, triggerThresholdPx) {
        when {
            abs(currentOffset.y) > abs(currentOffset.x) && currentOffset.y < -24f -> SwipeDirection.UP
            abs(currentOffset.y) > abs(currentOffset.x) && currentOffset.y > 24f -> SwipeDirection.DOWN
            abs(currentOffset.x) > abs(currentOffset.y) && currentOffset.x < -24f -> SwipeDirection.LEFT
            abs(currentOffset.x) > abs(currentOffset.y) && currentOffset.x > 24f -> SwipeDirection.RIGHT
            else -> null
        }
    }

    val dominantDistance = when (activeDirection) {
        SwipeDirection.UP, SwipeDirection.DOWN -> abs(currentOffset.y)
        SwipeDirection.LEFT, SwipeDirection.RIGHT -> abs(currentOffset.x)
        null -> 0f
    }
    val isThresholdReached = dominantDistance >= triggerThresholdPx
    val progressRatio = (dominantDistance / triggerThresholdPx).coerceIn(0f, 1f)

    val overlaySpec = when (activeDirection) {
        SwipeDirection.UP -> OverlaySpec(
            color = semanticColors.trash,
            icon = Icons.Rounded.DeleteOutline,
            label = if (isThresholdReached) "放開移至垃圾桶" else "上滑移至垃圾桶"
        )
        SwipeDirection.DOWN -> OverlaySpec(
            color = semanticColors.favorite,
            icon = Icons.Rounded.Favorite,
            label = if (isThresholdReached) "放開加入收藏" else "下滑加入收藏"
        )
        SwipeDirection.LEFT -> OverlaySpec(
            color = MaterialTheme.colorScheme.primary,
            icon = Icons.AutoMirrored.Rounded.ArrowForward,
            label = if (isThresholdReached) "放開切換下一張" else "左滑下一張"
        )
        SwipeDirection.RIGHT -> OverlaySpec(
            color = MaterialTheme.colorScheme.secondary,
            icon = Icons.AutoMirrored.Rounded.ArrowBack,
            label = if (isThresholdReached) "放開返回上一張" else "右滑上一張"
        )
        null -> null
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                translationX = currentOffset.x
                translationY = currentOffset.y
                rotationZ = (currentOffset.x / 35f).coerceIn(-12f, 12f)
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
                        } else {
                            zoomScale = 2.2f
                        }
                    },
                    onLongPress = { onLongPressDetails() }
                )
            }
            .pointerInput(photo.id, swipeSensitivity, swipeAnimationEnabled) {
                val touchSlop = viewConfiguration.touchSlop
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var isDraggingCard = false
                    var totalMove = 0f

                    while (true) {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.isEmpty()) break

                        if (pressed.size >= 2) {
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()
                            val nextScale = (zoomScale * zoomChange).coerceIn(1f, 4f)
                            zoomScale = nextScale
                            zoomPan = if (nextScale > 1.02f) zoomPan + panChange else Offset.Zero
                            if (cardOffset.value != Offset.Zero) {
                                scope.launch { cardOffset.snapTo(Offset.Zero) }
                            }
                            event.changes.forEach { it.consume() }
                        } else {
                            val change = pressed.first()
                            val delta = change.positionChange()
                            if (zoomScale > 1.02f) {
                                zoomPan += delta
                                change.consume()
                            } else {
                                totalMove += delta.getDistance()
                                if (isDraggingCard || totalMove > touchSlop) {
                                    isDraggingCard = true
                                    change.consume()
                                    val target = cardOffset.value + delta
                                    scope.launch { cardOffset.snapTo(target) }
                                }
                            }
                        }
                    }

                    if (zoomScale <= 1.02f && isDraggingCard) {
                        val endOffset = cardOffset.value
                        val absX = abs(endOffset.x)
                        val absY = abs(endOffset.y)
                        val springSpec = spring<Offset>(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )

                        scope.launch {
                            when {
                                absY >= absX && endOffset.y <= -triggerThresholdPx -> {
                                    if (swipeAnimationEnabled) {
                                        cardOffset.animateTo(Offset(0f, -900f), springSpec)
                                    }
                                    onSwipeUpTrash()
                                    cardOffset.snapTo(Offset.Zero)
                                }
                                absY >= absX && endOffset.y >= triggerThresholdPx -> {
                                    if (swipeAnimationEnabled) {
                                        cardOffset.animateTo(Offset(0f, 900f), springSpec)
                                    }
                                    onSwipeDownFavorite()
                                    cardOffset.snapTo(Offset.Zero)
                                }
                                absX > absY && endOffset.x <= -triggerThresholdPx -> {
                                    if (swipeAnimationEnabled) {
                                        cardOffset.animateTo(Offset(-900f, 0f), springSpec)
                                    }
                                    onSwipeLeftNext()
                                    cardOffset.snapTo(Offset.Zero)
                                }
                                absX > absY && endOffset.x >= triggerThresholdPx -> {
                                    if (swipeAnimationEnabled) {
                                        cardOffset.animateTo(Offset(900f, 0f), springSpec)
                                    }
                                    onSwipeRightPrevious()
                                    cardOffset.snapTo(Offset.Zero)
                                }
                                else -> {
                                    if (swipeAnimationEnabled) {
                                        cardOffset.animateTo(Offset.Zero, springSpec)
                                    } else {
                                        cardOffset.snapTo(Offset.Zero)
                                    }
                                }
                            }
                        }
                    } else if (down.pressed && zoomScale <= 1.02f && cardOffset.value != Offset.Zero) {
                        scope.launch { cardOffset.snapTo(Offset.Zero) }
                    }
                }
            },
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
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
                    .crossfade(true)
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
                    androidx.compose.animation.AnimatedVisibility(
                        visible = true,
                        enter = fadeIn(),
                        exit = fadeOut()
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
