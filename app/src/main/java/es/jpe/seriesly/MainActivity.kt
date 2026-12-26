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
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import es.jpe.seriesly.domain.model.AppearanceMode
import es.jpe.seriesly.domain.model.ThemePaletteId
import es.jpe.seriesly.ui.components.AuroraBackground
import es.jpe.seriesly.ui.components.ExpressiveToolbar
import es.jpe.seriesly.ui.components.SplashScreen
import es.jpe.seriesly.ui.screens.DiscoverScreen
import es.jpe.seriesly.ui.screens.MediaDetailSheet
import es.jpe.seriesly.ui.screens.MyListScreen
import es.jpe.seriesly.ui.screens.RecommendScreen
import es.jpe.seriesly.ui.screens.SettingsScreen
import es.jpe.seriesly.ui.theme.SerieslyTheme
import es.jpe.seriesly.ui.viewmodel.MainViewModel

enum class NavTab(
    val title: String,
    val icon: ImageVector
) {
    MY_LIST("Mi Lista", Icons.Default.Bookmark),
    DISCOVER("Catálogo", Icons.Default.Search),
    RECOMMEND("Recomendaciones", Icons.Default.AutoAwesome)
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SerieslyMainApp(viewModel: MainViewModel) {
    var isSplashVisible by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(1400)
        isSplashVisible = false
    }

    AnimatedContent(
        targetState = isSplashVisible,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "splashTransition"
    ) { splash ->
        if (splash) {
            SplashScreen()
        } else {
            var selectedTabItem by remember { mutableIntStateOf(0) }
            var showSettingsSheet by remember { mutableStateOf(false) }
            val detailItem by viewModel.detailItem.collectAsState()

            val tabs = NavTab.entries
            val colorScheme = MaterialTheme.colorScheme

            AuroraBackground {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = Color.Transparent
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        // Contenido principal de la pantalla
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
                            }
                        }

                        // Botón de Ajustes en la esquina superior derecha del encabezado de la app
                        IconButton(
                            onClick = { showSettingsSheet = true },
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(end = 12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = "Ajustes",
                                tint = colorScheme.onSurface,
                                modifier = Modifier.size(24.dp)
                            )
                        }

                        // Material 3 Expressive Toolbar flotante en la parte inferior con botón + flotante independiente
                        ExpressiveToolbar(
                            tabs = tabs,
                            selectedTabIndex = selectedTabItem,
                            onTabSelected = { selectedTabItem = it },
                            onAddClick = if (selectedTabItem == 0) {
                                { viewModel.showAddMediaDialog.value = true }
                            } else null,
                            modifier = Modifier.align(Alignment.BottomCenter)
                        )
                    }

                    // Hoja modal de Ajustes
                    if (showSettingsSheet) {
                        ModalBottomSheet(
                            onDismissRequest = { showSettingsSheet = false },
                            containerColor = colorScheme.surface
                        ) {
                            SettingsScreen(
                                viewModel = viewModel,
                                onDismiss = { showSettingsSheet = false }
                            )
                        }
                    }

                    val isRefreshingPlatforms by viewModel.isRefreshingPlatforms.collectAsState()

                    // Ficha de detalle modal
                    detailItem?.let { item ->
                        MediaDetailSheet(
                            item = item,
                            onStatusChange = { newStatus ->
                                if (item.id == 0L) {
                                    viewModel.addMediaItem(item.copy(status = newStatus))
                                } else {
                                    viewModel.updateStatus(item, newStatus)
                                }
                            },
                            onUpdateItem = { updated ->
                                if (item.id == 0L) {
                                    viewModel.addMediaItem(updated)
                                } else {
                                    viewModel.updateMediaItem(updated)
                                }
                            },
                            onDeleteItem = { id -> viewModel.deleteMediaItem(id) },
                            onDismiss = { viewModel.detailItem.value = null },
                            onRefreshPlatforms = { viewModel.refreshPlatformsForMediaItem(item) },
                            isRefreshingPlatforms = isRefreshingPlatforms
                        )
                    }
                }
            }
        }
    }
}
