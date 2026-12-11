package com.ggchat.android.ui.chat

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * 对话列表的浮动滚动条。
 *
 * - 平时隐藏：只有手指拖动 / 惯性滚动时淡入，停下来约 0.9 秒后淡出；
 * - 可手动拉动：按住右侧细条上下拖，按「可见项索引比例」跳到对应位置；
 * - 隐藏时不参与手势，不会挡住消息。
 *
 * thumb 高度/位置按 **可见项数量占比 / 首项索引比例** 计算（而不是估算像素总高），
 * 这样项高差异再大（例如 100 回合超长对话）也能得到稳定的短 thumb。
 */
@Composable
fun ChatScrollbar(
    listState: LazyListState,
    thumbColor: Color,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    var trackHeightPx by remember { mutableStateOf(0) }
    var dragging by remember { mutableStateOf(false) }
    var visible by remember { mutableStateOf(false) }

    val metrics by remember(listState) {
        derivedStateOf {
            val info = listState.layoutInfo
            val vis = info.visibleItemsInfo
            val total = info.totalItemsCount
            val viewport = info.viewportEndOffset - info.viewportStartOffset
            if (total <= 0 || vis.isEmpty() || viewport <= 0) {
                ScrollMetrics()
            } else {
                val firstIndex = vis.first().index
                val lastIndex = vis.last().index
                val visibleCount = (lastIndex - firstIndex + 1).coerceIn(1, total)
                val canScroll = total > visibleCount
                val maxFirst = (total - visibleCount).coerceAtLeast(1)
                val progress = (firstIndex.toFloat() / maxFirst).coerceIn(0f, 1f)
                ScrollMetrics(
                    canScroll = canScroll,
                    sizeRatio = visibleCount.toFloat() / total,
                    progress = progress,
                    maxFirst = maxFirst,
                )
            }
        }
    }

    val scrolling = listState.isScrollInProgress
    LaunchedEffect(scrolling, dragging) {
        if (scrolling || dragging) {
            visible = true
        } else {
            // 停止后稍等再淡出，避免一闪而过
            delay(900)
            visible = false
        }
    }
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = 200),
        label = "chatScrollbarAlpha",
    )

    Box(
        modifier = modifier
            .width(14.dp)
            .fillMaxHeight()
            // 这层必须始终存在：尺寸要靠它测量
            .onSizeChanged { trackHeightPx = it.height }
            .alpha(alpha),
    ) {
        if (metrics.canScroll && trackHeightPx > 0) {
            val track = trackHeightPx.toFloat()
            val minThumbPx = with(density) { 40.dp.toPx() }.coerceAtMost(track)
            val thumbHeight = (track * metrics.sizeRatio).coerceIn(minThumbPx, track)
            val maxThumbTop = (track - thumbHeight).coerceAtLeast(0f)
            val thumbTop = metrics.progress * maxThumbTop

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(with(density) { thumbHeight.toDp() })
                    .offset { IntOffset(0, thumbTop.roundToInt()) }
                    .pointerInput(visible) {
                        if (!visible) return@pointerInput
                        var startTop = 0f
                        var delta = 0f
                        var maxTopNow = maxThumbTop
                        var maxFirstNow = metrics.maxFirst
                        detectVerticalDragGestures(
                            onDragStart = {
                                dragging = true
                                startTop = thumbTop
                                delta = 0f
                                maxTopNow = maxThumbTop
                                maxFirstNow = metrics.maxFirst
                            },
                            onDragEnd = { dragging = false },
                            onDragCancel = { dragging = false },
                            onVerticalDrag = { change, dy ->
                                change.consume()
                                delta += dy
                                if (maxTopNow > 0f) {
                                    val p = ((startTop + delta).coerceIn(0f, maxTopNow) / maxTopNow)
                                    val targetIndex = (p * maxFirstNow)
                                        .roundToInt()
                                        .coerceIn(0, listState.layoutInfo.totalItemsCount - 1)
                                    scope.launch { listState.scrollToItem(targetIndex) }
                                }
                            },
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(50))
                        .background(thumbColor),
                )
            }
        }
    }
}

private data class ScrollMetrics(
    val canScroll: Boolean = false,
    val sizeRatio: Float = 0f,
    val progress: Float = 0f,
    val maxFirst: Int = 1,
)