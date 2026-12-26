package es.jpe.seriesly.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import es.jpe.seriesly.domain.model.AppearanceMode
import es.jpe.seriesly.domain.model.ThemePaletteId
import es.jpe.seriesly.ui.theme.ALL_PALETTES
import es.jpe.seriesly.ui.theme.SerieslyTypography
import es.jpe.seriesly.ui.viewmodel.MainViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier,
    onDismiss: (() -> Unit)? = null
) {
    val activePaletteId by viewModel.paletteId.collectAsState()
    val activeAppearance by viewModel.appearanceMode.collectAsState()
    val backupMessage by viewModel.backupStatusMessage.collectAsState()

    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val lazyListState = rememberLazyListState()
    val colorScheme = MaterialTheme.colorScheme

    // SAF launchers para exportar e importar copia de seguridad en JSON
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            viewModel.exportBackupToUri(context, uri)
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importBackupFromUri(context, uri)
        }
    }

    LaunchedEffect(backupMessage) {
        backupMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBackupStatusMessage()
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LazyColumn(
                state = lazyListState,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                // Cabecera si es un ModalSheet
                if (onDismiss != null) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Ajustes y personalización",
                                style = SerieslyTypography.headlineMedium,
                                color = colorScheme.onSurface
                            )
                            IconButton(onClick = onDismiss) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Cerrar",
                                    tint = colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                // 1. Selector de Paleta Visual (9 Paletas)
                item {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Palette,
                                contentDescription = null,
                                tint = colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Paleta de colores",
                                style = SerieslyTypography.titleLarge,
                                color = colorScheme.onSurface
                            )
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = "Selecciona la paleta de colores de la interfaz. La gama de colores se aplicará a todos los componentes.",
                            style = SerieslyTypography.bodyMedium,
                            color = colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            ThemePaletteId.entries.forEach { paletteId ->
                                val palette = ALL_PALETTES.getValue(paletteId)
                                val isSelected = (paletteId == activePaletteId)

                                Card(
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (isSelected) colorScheme.primaryContainer.copy(alpha = 0.5f)
                                        else colorScheme.surfaceContainerLow
                                    ),
                                    shape = MaterialTheme.shapes.medium,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(MaterialTheme.shapes.medium)
                                        .border(
                                            width = if (isSelected) 2.dp else 1.dp,
                                            color = if (isSelected) colorScheme.primary else colorScheme.outlineVariant.copy(
                                                alpha = 0.3f
                                            ),
                                            shape = MaterialTheme.shapes.medium
                                        )
                                        .clickable { viewModel.setPaletteId(paletteId) }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    text = paletteId.displayName,
                                                    style = SerieslyTypography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                    color = colorScheme.onSurface
                                                )
                                                if (isSelected) {
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Icon(
                                                        imageVector = Icons.Default.Check,
                                                        contentDescription = "Seleccionada",
                                                        tint = colorScheme.primary,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }

                                            Spacer(modifier = Modifier.height(2.dp))

                                            Text(
                                                text = paletteId.description,
                                                style = SerieslyTypography.bodySmall,
                                                color = colorScheme.onSurfaceVariant
                                            )

                                            Spacer(modifier = Modifier.height(8.dp))

                                            // Muestra visual de estados derivados (Pendiente / Viendo / Vista)
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                val ext = palette.darkExtended
                                                Box(
                                                    modifier = Modifier
                                                        .clip(CircleShape)
                                                        .background(ext.statusPendienteBg)
                                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                                ) {
                                                    Text(text = "Pendiente", style = SerieslyTypography.labelSmall, color = ext.statusPendienteFg)
                                                }

                                                Box(
                                                    modifier = Modifier
                                                        .clip(CircleShape)
                                                        .background(ext.statusViendoBg)
                                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                                ) {
                                                    Text(text = "Viendo", style = SerieslyTypography.labelSmall, color = ext.statusViendoFg)
                                                }

                                                Box(
                                                    modifier = Modifier
                                                        .clip(CircleShape)
                                                        .background(ext.statusVistaBg)
                                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                                ) {
                                                    Text(text = "Vista", style = SerieslyTypography.labelSmall, color = ext.statusVistaFg)
                                                }
                                            }
                                        }

                                        // Muestra de swatches de color
                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            val scheme = palette.darkScheme
                                            Box(modifier = Modifier
                                                .size(22.dp)
                                                .clip(CircleShape)
                                                .background(scheme.primary))
                                            Box(modifier = Modifier
                                                .size(22.dp)
                                                .clip(CircleShape)
                                                .background(scheme.secondary))
                                            Box(modifier = Modifier
                                                .size(22.dp)
                                                .clip(CircleShape)
                                                .background(scheme.tertiary))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 2. Selector de Apariencia
                item {
                    Column {
                        Text(
                            text = "Modo de apariencia",
                            style = SerieslyTypography.titleLarge,
                            color = colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(6.dp))

                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            AppearanceMode.entries.forEachIndexed { index, mode ->
                                SegmentedButton(
                                    selected = activeAppearance == mode,
                                    onClick = { viewModel.setAppearanceMode(mode) },
                                    shape = SegmentedButtonDefaults.itemShape(index = index, count = AppearanceMode.entries.size)
                                ) {
                                    Text(text = mode.label)
                                }
                            }
                        }
                    }
                }

                // 3. Copia de Seguridad JSON
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = colorScheme.surfaceContainerLow),
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "Copia de seguridad",
                                style = SerieslyTypography.titleLarge,
                                color = colorScheme.onSurface
                            )

                            Spacer(modifier = Modifier.height(4.dp))

                            Text(
                                text = "Exporta o importa tu lista de títulos, notas personales y preferencias en un archivo JSON.",
                                style = SerieslyTypography.bodyMedium,
                                color = colorScheme.onSurfaceVariant
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = { exportLauncher.launch("seriesly_backup.json") },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(imageVector = Icons.Default.Download, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Exportar JSON")
                                }

                                OutlinedButton(
                                    onClick = { importLauncher.launch(arrayOf("application/json")) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(imageVector = Icons.Default.Upload, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Importar JSON")
                                }
                            }
                        }
                    }
                }

                // 4. Información de Privacidad
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = colorScheme.surfaceContainerLow),
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Security,
                                contentDescription = null,
                                tint = colorScheme.primary,
                                modifier = Modifier.size(32.dp)
                            )

                            Spacer(modifier = Modifier.width(14.dp))

                            Column {
                                Text(
                                    text = "Almacenamiento local y privado",
                                    style = SerieslyTypography.titleMedium,
                                    color = colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Tus datos se guardan de forma local y privada en este dispositivo.",
                                    style = SerieslyTypography.bodySmall,
                                    color = colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(30.dp))
                }
            }
        }
    }
}
