package es.jpe.seriesly.ui.components

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
fun ScrollProgressTopBar(
    lazyListState: LazyListState? = null,
    scrollState: ScrollState? = null,
    staggeredGridState: LazyStaggeredGridState? = null,
    modifier: Modifier = Modifier
) {
    // No-op: barra superior de scroll desactivada
}
