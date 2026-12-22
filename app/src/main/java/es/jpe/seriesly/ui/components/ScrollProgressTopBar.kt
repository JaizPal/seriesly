package es.jpe.seriesly.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp

@Composable
fun ScrollProgressTopBar(
    lazyListState: LazyListState? = null,
    scrollState: ScrollState? = null,
    staggeredGridState: LazyStaggeredGridState? = null,
    modifier: Modifier = Modifier
) {
    val progress: Float = when {
        lazyListState != null -> {
            val total = lazyListState.layoutInfo.totalItemsCount
            val first = lazyListState.firstVisibleItemIndex
            if (total > 1) (first.toFloat() / (total - 1)).coerceIn(0f, 1f) else 0f
        }
        scrollState != null -> {
            val max = scrollState.maxValue
            if (max > 0) (scrollState.value.toFloat() / max).coerceIn(0f, 1f) else 0f
        }
        staggeredGridState != null -> {
            val total = staggeredGridState.layoutInfo.totalItemsCount
            val first = staggeredGridState.firstVisibleItemIndex
            if (total > 1) (first.toFloat() / (total - 1)).coerceIn(0f, 1f) else 0f
        }
        else -> 0f
    }

    AnimatedVisibility(
        visible = progress > 0.02f,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.2f),
            strokeCap = StrokeCap.Round
        )
    }
}
