package com.antoninofaro.welcometool.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@Composable
fun VerticalScrollbar(
    listState: LazyListState,
    modifier: Modifier = Modifier,
    thumbWidth: Dp = 6.dp,
    trackColor: Color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
    thumbColor: Color = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f)
) {
    val scope = rememberCoroutineScope()

    val totalItemsCount by remember {
        derivedStateOf { listState.layoutInfo.totalItemsCount }
    }

    if (totalItemsCount <= 0) return

    // Utilizziamo un calcolo basato su percentuali assolute
    // senza fare affidamento sulle dimensioni dell'elemento in cima
    // che possono causare sfarfallii se gli elementi hanno altezze dinamiche
    val progress by remember {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val totalItems = layoutInfo.totalItemsCount

            if (totalItems == 0) {
                0f
            } else {
                val firstVisibleItemIndex = listState.firstVisibleItemIndex
                val firstVisibleItemScrollOffset = listState.firstVisibleItemScrollOffset
                val viewportHeight = layoutInfo.viewportEndOffset - layoutInfo.viewportStartOffset

                // Stima l'altezza media degli elementi basandosi sugli elementi visibili
                val visibleItems = layoutInfo.visibleItemsInfo
                val estimatedItemHeight = if (visibleItems.isNotEmpty()) {
                    visibleItems.map { it.size }.average().toFloat()
                } else {
                    1f
                }

                // Calcola lo scroll totale stimato in pixel
                val estimatedTotalScroll = (totalItems * estimatedItemHeight) - viewportHeight

                if (estimatedTotalScroll <= 0) {
                    0f
                } else {
                    // Calcola la posizione di scroll corrente in pixel
                    val currentScrollPosition =
                        (firstVisibleItemIndex * estimatedItemHeight) + firstVisibleItemScrollOffset

                    // Ritorna la percentuale di completamento dello scroll
                    (currentScrollPosition / estimatedTotalScroll).coerceIn(0f, 1f)
                }
            }
        }
    }

    val visibleFraction by remember {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val totalItems = layoutInfo.totalItemsCount
            val visibleItems = layoutInfo.visibleItemsInfo

            if (totalItems == 0 || visibleItems.isEmpty()) {
                1f
            } else {
                val viewportHeight = (layoutInfo.viewportEndOffset - layoutInfo.viewportStartOffset).toFloat()
                val estimatedItemHeight = visibleItems.map { it.size }.average().toFloat()
                val estimatedTotalHeight = totalItems * estimatedItemHeight

                if (estimatedTotalHeight <=
                    0f
                ) {
                    1f
                } else {
                    (viewportHeight / estimatedTotalHeight).coerceIn(
                        0f,
                        1f
                    )
                }
            }
        }
    }

    Box(
        modifier = modifier
            .width(20.dp)
            .fillMaxHeight()
            .pointerInput(totalItemsCount) {
                detectTapGestures { offset ->
                    val fraction = (offset.y / size.height).coerceIn(0f, 1f)
                    val targetIndex = (fraction * (totalItemsCount - 1)).toInt().coerceIn(
                        0,
                        totalItemsCount - 1
                    )
                    scope.launch {
                        listState.scrollToItem(targetIndex)
                    }
                }
            }
            .pointerInput(totalItemsCount) {
                detectDragGestures { change, _ ->
                    val fraction = (change.position.y / size.height).coerceIn(0f, 1f)
                    val targetIndex = (fraction * (totalItemsCount - 1)).toInt().coerceIn(
                        0,
                        totalItemsCount - 1
                    )
                    scope.launch {
                        listState.scrollToItem(targetIndex)
                    }
                }
            }
    ) {
        // Track background
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .width(thumbWidth)
                .fillMaxHeight()
                .padding(vertical = 4.dp)
                .background(trackColor, RoundedCornerShape(thumbWidth / 2))
        )

        // Thumb
        BoxWithConstraints(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .width(thumbWidth)
                .fillMaxHeight()
                .padding(vertical = 4.dp)
        ) {
            val trackHeight = maxHeight
            val thumbHeight = (trackHeight * visibleFraction).coerceAtLeast(32.dp)
            val availableSpace = trackHeight - thumbHeight
            val scrollOffset = if (availableSpace > 0.dp) availableSpace * progress else 0.dp

            Box(
                modifier = Modifier
                    .size(width = thumbWidth, height = thumbHeight)
                    .offset(y = scrollOffset)
                    .background(thumbColor, RoundedCornerShape(thumbWidth / 2))
            )
        }
    }
}
