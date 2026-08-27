package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.SomadhanBorder
import com.example.ui.theme.SomadhanTextSecondary
import kotlinx.coroutines.launch
import kotlin.math.abs

enum class MapSheetStateValue {
    COLLAPSED,  // Minimized sticky mini-bar (~68-72dp)
    DEFAULT,    // Standard half-card height (~40-44% of screen)
    EXPANDED    // Max up to 75% screen height
}

/**
 * Phase Q: Reusable Google Maps-style 3-state draggable bottom sheet.
 * Fluidly draggable between Collapsed (sticky bar), Default (~40%), and Expanded (75% max of map screen).
 * Always keeps the top of the map visible and provides a permanent sticky status bar.
 */
@Composable
fun DraggableMapSheet(
    modifier: Modifier = Modifier,
    initialState: MapSheetStateValue = MapSheetStateValue.DEFAULT,
    collapsedBarHeight: Dp = 72.dp,
    maxHeightFraction: Float = 0.75f,
    defaultHeightFraction: Float = 0.44f,
    collapsedBar: @Composable (sheetState: MapSheetStateValue, onExpandClick: () -> Unit) -> Unit,
    expandedContent: @Composable (sheetState: MapSheetStateValue) -> Unit
) {
    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val totalHeightPx = with(density) { maxHeight.toPx() }
        val collapsedPx = with(density) { collapsedBarHeight.toPx() }
        val expandedPx = totalHeightPx * maxHeightFraction
        val defaultPx = (totalHeightPx * defaultHeightFraction).coerceIn(
            with(density) { 260.dp.toPx() },
            expandedPx
        )

        val initialHeightPx = when (initialState) {
            MapSheetStateValue.COLLAPSED -> collapsedPx
            MapSheetStateValue.DEFAULT -> defaultPx
            MapSheetStateValue.EXPANDED -> expandedPx
        }

        val heightAnim = remember { Animatable(initialHeightPx) }
        var currentSheetState by remember { mutableStateOf(initialState) }

        // Keep currentSheetState synced with anim target or position
        val updateStateFromPosition = { targetPos: Float ->
            val distToCollapsed = abs(targetPos - collapsedPx)
            val distToDefault = abs(targetPos - defaultPx)
            val distToExpanded = abs(targetPos - expandedPx)
            if (distToCollapsed <= distToDefault && distToCollapsed <= distToExpanded) {
                MapSheetStateValue.COLLAPSED
            } else if (distToExpanded <= distToDefault && distToExpanded <= distToCollapsed) {
                MapSheetStateValue.EXPANDED
            } else {
                MapSheetStateValue.DEFAULT
            }
        }

        val snapToState: (MapSheetStateValue) -> Unit = { targetState ->
            currentSheetState = targetState
            val targetPx = when (targetState) {
                MapSheetStateValue.COLLAPSED -> collapsedPx
                MapSheetStateValue.DEFAULT -> defaultPx
                MapSheetStateValue.EXPANDED -> expandedPx
            }
            coroutineScope.launch {
                heightAnim.animateTo(
                    targetValue = targetPx,
                    animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing)
                )
            }
        }

        val draggableState = rememberDraggableState { delta ->
            // In Compose draggable, upward drag produces negative delta
            val newHeight = (heightAnim.value - delta).coerceIn(collapsedPx, expandedPx)
            coroutineScope.launch {
                heightAnim.snapTo(newHeight)
            }
        }

        val onDragStopped: suspend (velocity: Float) -> Unit = { velocity ->
            // velocity > 0 means fling downward (shrink sheet), velocity < 0 means fling upward (expand sheet)
            val targetState = if (velocity < -600f) {
                if (heightAnim.value < defaultPx) MapSheetStateValue.DEFAULT else MapSheetStateValue.EXPANDED
            } else if (velocity > 600f) {
                if (heightAnim.value > defaultPx) MapSheetStateValue.DEFAULT else MapSheetStateValue.COLLAPSED
            } else {
                updateStateFromPosition(heightAnim.value)
            }
            snapToState(targetState)
        }

        val isCollapsed = heightAnim.value <= collapsedPx + with(density) { 16.dp.toPx() }

        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(with(density) { heightAnim.value.toDp() })
                .shadow(
                    elevation = 16.dp,
                    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
                )
                .testTag("draggable_map_sheet"),
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            color = Color.White
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
            ) {
                // 1. DRAG HANDLE & STICKY HEADER (Always draggable & touchable)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .draggable(
                            state = draggableState,
                            orientation = Orientation.Vertical,
                            onDragStopped = { v -> onDragStopped(v) }
                        )
                        .padding(top = 8.dp)
                ) {
                    // Grabber pill
                    Box(
                        modifier = Modifier
                            .size(width = 40.dp, height = 4.5.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(SomadhanBorder)
                            .align(Alignment.CenterHorizontally)
                            .clickable {
                                val next = when (currentSheetState) {
                                    MapSheetStateValue.COLLAPSED -> MapSheetStateValue.DEFAULT
                                    MapSheetStateValue.DEFAULT -> MapSheetStateValue.EXPANDED
                                    MapSheetStateValue.EXPANDED -> MapSheetStateValue.DEFAULT
                                }
                                snapToState(next)
                            }
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    // Sticky Bar Row
                    collapsedBar(currentSheetState) {
                        val next = if (currentSheetState == MapSheetStateValue.COLLAPSED) {
                            MapSheetStateValue.DEFAULT
                        } else if (currentSheetState == MapSheetStateValue.DEFAULT) {
                            MapSheetStateValue.EXPANDED
                        } else {
                            MapSheetStateValue.COLLAPSED
                        }
                        snapToState(next)
                    }
                }

                // 2. EXPANDED CONTENT (Scrollable/rich body when not purely collapsed)
                if (!isCollapsed) {
                    HorizontalDivider(
                        modifier = Modifier.fillMaxWidth(),
                        thickness = 1.dp,
                        color = SomadhanBorder.copy(alpha = 0.5f)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        expandedContent(currentSheetState)
                    }
                }
            }
        }
    }
}
