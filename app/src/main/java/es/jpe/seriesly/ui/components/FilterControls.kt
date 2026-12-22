package es.jpe.seriesly.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import es.jpe.seriesly.domain.model.KNOWN_GENRES_ES
import es.jpe.seriesly.domain.model.KNOWN_PLATFORMS_ES
import es.jpe.seriesly.domain.model.MediaFilter
import es.jpe.seriesly.domain.model.MediaType
import es.jpe.seriesly.domain.model.SortOption
import es.jpe.seriesly.domain.model.WatchStatus
import es.jpe.seriesly.ui.theme.SerieslyTypography

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilterBarRow(
    filter: MediaFilter,
    sortOption: SortOption,
    onFilterChange: (MediaFilter) -> Unit,
    onSortChange: (SortOption) -> Unit,
    showStatusFilter: Boolean = true,
    modifier: Modifier = Modifier
) {
    var showBottomSheet by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }

    val colorScheme = MaterialTheme.colorScheme

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
    ) {
        // Botón de filtro con indicador de filtros activos
        BadgedBox(
            badge = {
                if (filter.activeCount > 0) {
                    Badge(
                        containerColor = colorScheme.primary,
                        contentColor = colorScheme.onPrimary
                    ) {
                        Text(text = filter.activeCount.toString())
                    }
                }
            }
        ) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(
                        if (filter.hasAnyFilter) colorScheme.primaryContainer
                        else colorScheme.surfaceContainerHigh
                    )
                    .clickable { showBottomSheet = true }
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.FilterList,
                        contentDescription = "Filtros",
                        tint = if (filter.hasAnyFilter) colorScheme.onPrimaryContainer else colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Filtros",
                        style = SerieslyTypography.labelLarge,
                        color = if (filter.hasAnyFilter) colorScheme.onPrimaryContainer else colorScheme.onSurface
                    )
                }
            }
        }

        // Botón de ordenación
        Box {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(colorScheme.surfaceContainerHigh)
                    .clickable { showSortMenu = true }
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Sort,
                        contentDescription = "Ordenar",
                        tint = colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = sortOption.label,
                        style = SerieslyTypography.labelLarge,
                        color = colorScheme.onSurface
                    )
                }
            }

            DropdownMenu(
                expanded = showSortMenu,
                onDismissRequest = { showSortMenu = false }
            ) {
                SortOption.entries.forEach { option ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = option.label,
                                style = SerieslyTypography.bodyMedium,
                                fontWeight = if (option == sortOption) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        trailingIcon = if (option == sortOption) {
                            {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        } else null,
                        onClick = {
                            onSortChange(option)
                            showSortMenu = false
                        }
                    )
                }
            }
        }

        // Si hay algún filtro activo, botón para limpiar rápidamente
        if (filter.hasAnyFilter) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(colorScheme.errorContainer.copy(alpha = 0.5f))
                    .clickable { onFilterChange(MediaFilter()) }
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Limpiar filtros",
                        tint = colorScheme.onErrorContainer,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Limpiar",
                        style = SerieslyTypography.labelMedium,
                        color = colorScheme.onErrorContainer
                    )
                }
            }
        }
    }

    if (showBottomSheet) {
        FilterBottomSheet(
            filter = filter,
            showStatusFilter = showStatusFilter,
            onFilterChange = onFilterChange,
            onDismiss = { showBottomSheet = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FilterBottomSheet(
    filter: MediaFilter,
    showStatusFilter: Boolean,
    onFilterChange: (MediaFilter) -> Unit,
    onDismiss: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Filtros combinables",
                    style = SerieslyTypography.titleLarge,
                    color = colorScheme.onSurface
                )
                if (filter.hasAnyFilter) {
                    OutlinedButton(
                        onClick = { onFilterChange(MediaFilter()) }
                    ) {
                        Text(text = "Limpiar filtros")
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 1. Estado (si corresponde)
            if (showStatusFilter) {
                Text(
                    text = "Estado en tu lista",
                    style = SerieslyTypography.titleSmall,
                    color = colorScheme.primary
                )
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = filter.status == null,
                        onClick = { onFilterChange(filter.copy(status = null)) },
                        label = { Text("Todos") }
                    )
                    WatchStatus.entries.forEach { status ->
                        FilterChip(
                            selected = filter.status == status,
                            onClick = { onFilterChange(filter.copy(status = if (filter.status == status) null else status)) },
                            label = { Text(status.label) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }

            // 2. Tipo
            Text(
                text = "Tipo de obra",
                style = SerieslyTypography.titleSmall,
                color = colorScheme.primary
            )
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = filter.type == null,
                    onClick = { onFilterChange(filter.copy(type = null)) },
                    label = { Text("Todas") }
                )
                MediaType.entries.forEach { type ->
                    FilterChip(
                        selected = filter.type == type,
                        onClick = { onFilterChange(filter.copy(type = if (filter.type == type) null else type)) },
                        label = { Text(type.label) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 3. Nota IMDb mínima
            Text(
                text = "Nota IMDb mínima",
                style = SerieslyTypography.titleSmall,
                color = colorScheme.primary
            )
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(null to "Cualquiera", 7.0 to "≥ 7,0", 7.5 to "≥ 7,5", 8.0 to "≥ 8,0", 8.5 to "≥ 8,5").forEach { (valRating, label) ->
                    FilterChip(
                        selected = filter.minRating == valRating,
                        onClick = { onFilterChange(filter.copy(minRating = valRating)) },
                        label = { Text(label) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 4. Género
            Text(
                text = "Género",
                style = SerieslyTypography.titleSmall,
                color = colorScheme.primary
            )
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = filter.genre == null,
                    onClick = { onFilterChange(filter.copy(genre = null)) },
                    label = { Text("Todos") }
                )
                KNOWN_GENRES_ES.forEach { genre ->
                    FilterChip(
                        selected = filter.genre == genre,
                        onClick = { onFilterChange(filter.copy(genre = if (filter.genre == genre) null else genre)) },
                        label = { Text(genre) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 5. Plataforma en España
            Text(
                text = "Plataforma disponible en España",
                style = SerieslyTypography.titleSmall,
                color = colorScheme.primary
            )
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = filter.platform == null && !filter.freeOnly,
                    onClick = { onFilterChange(filter.copy(platform = null, freeOnly = false)) },
                    label = { Text("Todas") }
                )
                FilterChip(
                    selected = filter.freeOnly,
                    onClick = { onFilterChange(filter.copy(freeOnly = !filter.freeOnly, platform = null)) },
                    label = { Text("Gratis (RTVE Play, etc.)") }
                )
                KNOWN_PLATFORMS_ES.forEach { platform ->
                    FilterChip(
                        selected = filter.platform == platform,
                        onClick = { onFilterChange(filter.copy(platform = if (filter.platform == platform) null else platform, freeOnly = false)) },
                        label = { Text(platform) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Button(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(text = "Ver resultados (${filter.activeCount} filtros activos)")
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
