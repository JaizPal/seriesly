package es.jpe.seriesly

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.viewmodel.compose.viewModel
import es.jpe.seriesly.domain.model.AppearanceMode
import es.jpe.seriesly.domain.model.ThemePaletteId
import es.jpe.seriesly.ui.components.AuroraBackground
import es.jpe.seriesly.ui.screens.DiscoverScreen
import es.jpe.seriesly.ui.screens.MediaDetailSheet
import es.jpe.seriesly.ui.screens.MyListScreen
import es.jpe.seriesly.ui.screens.RecommendScreen
import es.jpe.seriesly.ui.screens.SettingsScreen
import es.jpe.seriesly.ui.theme.SerieslyTheme
import es.jpe.seriesly.ui.theme.SerieslyTypography
import es.jpe.seriesly.ui.viewmodel.MainViewModel

enum class NavTab(
    val title: String,
    val icon: ImageVector
) {
    MY_LIST("Mi lista", Icons.Default.Bookmark),
    DISCOVER("Descubrir", Icons.Default.Search),
    RECOMMEND("Recomiéndame", Icons.Default.AutoAwesome),
    SETTINGS("Ajustes", Icons.Default.Settings)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as SerieslyApp

        setContent {
            val viewModel: MainViewModel = viewModel(
                factory = MainViewModel.Factory(app.mediaRepository)
            )

            val paletteId by viewModel.paletteId.collectAsState(initial = ThemePaletteId.ORIGINAL)
            val appearanceMode by viewModel.appearanceMode.collectAsState(initial = AppearanceMode.SYSTEM)

            SerieslyTheme(
                paletteId = paletteId,
                appearanceMode = appearanceMode
            ) {
                SerieslyMainApp(viewModel = viewModel)
            }
        }
    }
}

@Composable
fun SerieslyMainApp(viewModel: MainViewModel) {
    var selectedTabItem by remember { mutableIntStateOf(0) }
    val detailItem by viewModel.detailItem.collectAsState()

    val tabs = NavTab.entries
    val colorScheme = MaterialTheme.colorScheme

    AuroraBackground {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            bottomBar = {
                NavigationBar(
                    containerColor = colorScheme.surfaceContainer.copy(alpha = 0.92f),
                    contentColor = colorScheme.onSurface
                ) {
                    tabs.forEachIndexed { index, tab ->
                        val isSelected = (selectedTabItem == index)
                        NavigationBarItem(
                            selected = isSelected,
                            onClick = { selectedTabItem = index },
                            icon = {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = tab.title
                                )
                            },
                            label = {
                                Text(
                                    text = tab.title,
                                    style = SerieslyTypography.labelMedium,
                                    maxLines = 1
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                indicatorColor = colorScheme.primaryContainer,
                                selectedIconColor = colorScheme.onPrimaryContainer,
                                selectedTextColor = colorScheme.primary,
                                unselectedIconColor = colorScheme.onSurfaceVariant,
                                unselectedTextColor = colorScheme.onSurfaceVariant
                            )
                        )
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                AnimatedContent(
                    targetState = selectedTabItem,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "tabTransition"
                ) { targetTab ->
                    when (tabs[targetTab]) {
                        NavTab.MY_LIST -> MyListScreen(
                            viewModel = viewModel,
                            onItemClick = { item -> viewModel.detailItem.value = item }
                        )
                        NavTab.DISCOVER -> DiscoverScreen(
                            viewModel = viewModel,
                            onItemClick = { item -> viewModel.detailItem.value = item }
                        )
                        NavTab.RECOMMEND -> RecommendScreen(
                            viewModel = viewModel,
                            onItemClick = { item -> viewModel.detailItem.value = item }
                        )
                        NavTab.SETTINGS -> SettingsScreen(
                            viewModel = viewModel
                        )
                    }
                }
            }

            // Ficha de detalle modal
            detailItem?.let { item ->
                MediaDetailSheet(
                    item = item,
                    onStatusChange = { newStatus -> viewModel.updateStatus(item, newStatus) },
                    onUpdateItem = { updated -> viewModel.updateMediaItem(updated) },
                    onDeleteItem = { id -> viewModel.deleteMediaItem(id) },
                    onDismiss = { viewModel.detailItem.value = null }
                )
            }
        }
    }
}
