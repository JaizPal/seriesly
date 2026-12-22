package es.jpe.seriesly.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.NoteAdd
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import es.jpe.seriesly.domain.model.MediaFilter
import es.jpe.seriesly.domain.model.MediaItem
import es.jpe.seriesly.domain.model.MediaType
import es.jpe.seriesly.domain.model.NoteType
import es.jpe.seriesly.domain.model.SideNote
import es.jpe.seriesly.domain.model.WatchStatus
import es.jpe.seriesly.ui.components.FeaturedCarousel
import es.jpe.seriesly.ui.components.FilterBarRow
import es.jpe.seriesly.ui.components.MediaItemCard
import es.jpe.seriesly.ui.components.ScrollProgressTopBar
import es.jpe.seriesly.ui.components.SingleClearTextField
import es.jpe.seriesly.ui.theme.SerieslyThemeDefaults
import es.jpe.seriesly.ui.theme.SerieslyTypography
import es.jpe.seriesly.ui.viewmodel.MainViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyListScreen(
    viewModel: MainViewModel,
    onItemClick: (MediaItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val allItems by viewModel.mediaItems.collectAsState()
    val filteredItems by viewModel.filteredMyList.collectAsState()
    val sideNotes by viewModel.sideNotes.collectAsState()
    val searchQuery by viewModel.myListSearchQuery.collectAsState()
    val filter by viewModel.myListFilter.collectAsState()
    val sortOption by viewModel.myListSortOption.collectAsState()
    val selectedCounter by viewModel.selectedCounterStatus.collectAsState()

    var showAddDialog by remember { mutableStateOf(false) }
    var showAddNoteDialog by remember { mutableStateOf(false) }
    var editingNote by remember { mutableStateOf<SideNote?>(null) }
    var sideNotesExpanded by remember { mutableStateOf(true) }

    val lazyListState = rememberLazyListState()
    val colorScheme = MaterialTheme.colorScheme
    val extended = SerieslyThemeDefaults.extendedColors

    // Contadores de estado
    val countPendientes = allItems.count { it.status == WatchStatus.PENDIENTE }
    val countViendo = allItems.count { it.status == WatchStatus.VIENDO }
    val countVistas = allItems.count { it.status == WatchStatus.VISTA }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = colorScheme.primary,
                contentColor = colorScheme.onPrimary,
                shape = CircleShape
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(imageVector = Icons.Default.Add, contentDescription = "Añadir obra")
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Añadir",
                        style = SerieslyTypography.labelLarge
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
            LazyColumn(
                state = lazyListState,
                contentPadding = PaddingValues(bottom = 88.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                // 1. Buscador por título
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        SingleClearTextField(
                            value = searchQuery,
                            onValueChange = { viewModel.myListSearchQuery.value = it },
                            placeholder = "Buscar en mi lista por título..."
                        )
                    }
                }

                // 2. Contadores interactivos de estado (tocar filtra por ese estado)
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CounterBadge(
                            label = "Pendientes",
                            count = countPendientes,
                            isSelected = selectedCounter == WatchStatus.PENDIENTE,
                            bgColor = extended.statusPendienteBg,
                            fgColor = extended.statusPendienteFg,
                            onClick = {
                                viewModel.selectedCounterStatus.value =
                                    if (selectedCounter == WatchStatus.PENDIENTE) null else WatchStatus.PENDIENTE
                            },
                            modifier = Modifier.weight(1f)
                        )

                        CounterBadge(
                            label = "Viendo",
                            count = countViendo,
                            isSelected = selectedCounter == WatchStatus.VIENDO,
                            bgColor = extended.statusViendoBg,
                            fgColor = extended.statusViendoFg,
                            onClick = {
                                viewModel.selectedCounterStatus.value =
                                    if (selectedCounter == WatchStatus.VIENDO) null else WatchStatus.VIENDO
                            },
                            modifier = Modifier.weight(1f)
                        )

                        CounterBadge(
                            label = "Vistas",
                            count = countVistas,
                            isSelected = selectedCounter == WatchStatus.VISTA,
                            bgColor = extended.statusVistaBg,
                            fgColor = extended.statusVistaFg,
                            onClick = {
                                viewModel.selectedCounterStatus.value =
                                    if (selectedCounter == WatchStatus.VISTA) null else WatchStatus.VISTA
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // 3. Carrusel destacado superior ("Sigues viendo" o "Imprescindibles")
                item {
                    FeaturedCarousel(
                        items = allItems,
                        onStatusSelected = { item, newStatus -> viewModel.updateStatus(item, newStatus) },
                        onItemClick = onItemClick
                    )
                }

                // 4. Barra de Filtros y Ordenación
                item {
                    FilterBarRow(
                        filter = filter,
                        sortOption = sortOption,
                        onFilterChange = { viewModel.myListFilter.value = it },
                        onSortChange = { viewModel.myListSortOption.value = it },
                        showStatusFilter = true,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }

                // 5. Lista de tarjetas de títulos
                if (filteredItems.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "No se encontraron obras",
                                    style = SerieslyTypography.titleMedium,
                                    color = colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "No hay títulos que coincidan con la búsqueda o filtros activos.",
                                    style = SerieslyTypography.bodyMedium,
                                    color = colorScheme.onSurfaceVariant
                                )
                                if (filter.hasAnyFilter || searchQuery.isNotEmpty() || selectedCounter != null) {
                                    Spacer(modifier = Modifier.height(14.dp))
                                    OutlinedButton(
                                        onClick = {
                                            viewModel.myListSearchQuery.value = ""
                                            viewModel.myListFilter.value = MediaFilter()
                                            viewModel.selectedCounterStatus.value = null
                                        }
                                    ) {
                                        Text("Limpiar filtros")
                                    }
                                }
                            }
                        }
                    }
                } else {
                    items(filteredItems, key = { it.id }) { item ->
                        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                            MediaItemCard(
                                item = item,
                                onStatusSelected = { newStatus -> viewModel.updateStatus(item, newStatus) },
                                onClick = { onItemClick(item) }
                            )
                        }
                    }
                }

                // 6. Sección separada "Apuntes aparte"
                item {
                    Spacer(modifier = Modifier.height(16.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .clip(MaterialTheme.shapes.large)
                            .background(colorScheme.surfaceContainerLow)
                            .border(
                                width = 1.dp,
                                color = colorScheme.outlineVariant.copy(alpha = 0.3f),
                                shape = MaterialTheme.shapes.large
                            )
                            .padding(16.dp)
                    ) {
                        Column {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { sideNotesExpanded = !sideNotesExpanded },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Book,
                                        contentDescription = null,
                                        tint = colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Apuntes aparte",
                                        style = SerieslyTypography.titleLarge,
                                        color = colorScheme.onSurface
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "(${sideNotes.size})",
                                        style = SerieslyTypography.labelMedium,
                                        color = colorScheme.onSurfaceVariant
                                    )
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(onClick = { showAddNoteDialog = true }) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.NoteAdd,
                                            contentDescription = "Añadir apunte",
                                            tint = colorScheme.primary
                                        )
                                    }
                                    Icon(
                                        imageVector = if (sideNotesExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                        contentDescription = null,
                                        tint = colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            AnimatedVisibility(
                                visible = sideNotesExpanded,
                                enter = expandVertically(),
                                exit = shrinkVertically()
                            ) {
                                Column(
                                    modifier = Modifier.padding(top = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (sideNotes.isEmpty()) {
                                        Text(
                                            text = "No tienes apuntes guardados. ¡Añade ideas de libros, temas u otros recordatorios!",
                                            style = SerieslyTypography.bodyMedium,
                                            color = colorScheme.onSurfaceVariant
                                        )
                                    } else {
                                        sideNotes.forEach { note ->
                                            SideNoteCard(
                                                note = note,
                                                onEdit = { editingNote = note },
                                                onDelete = { viewModel.deleteSideNote(note.id) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Barra superior fina de progreso de scroll
            ScrollProgressTopBar(
                lazyListState = lazyListState,
                modifier = Modifier.align(Alignment.TopCenter)
            )
        }
    }

    if (showAddDialog) {
        AddMediaDialog(
            onDismiss = { showAddDialog = false },
            onAdd = { newItem ->
                viewModel.addMediaItem(newItem)
                showAddDialog = false
            }
        )
    }

    if (showAddNoteDialog) {
        AddEditSideNoteDialog(
            note = null,
            onDismiss = { showAddNoteDialog = false },
            onSave = { newNote ->
                viewModel.addSideNote(newNote)
                showAddNoteDialog = false
            }
        )
    }

    editingNote?.let { noteToEdit ->
        AddEditSideNoteDialog(
            note = noteToEdit,
            onDismiss = { editingNote = null },
            onSave = { updated ->
                viewModel.updateSideNote(updated)
                editingNote = null
            }
        )
    }
}

@Composable
private fun CounterBadge(
    label: String,
    count: Int,
    isSelected: Boolean,
    bgColor: androidx.compose.ui.graphics.Color,
    fgColor: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme

    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(if (isSelected) bgColor else colorScheme.surfaceContainerHigh.copy(alpha = 0.7f))
            .border(
                width = if (isSelected) 1.5.dp else 1.dp,
                color = if (isSelected) fgColor else colorScheme.outlineVariant.copy(alpha = 0.3f),
                shape = CircleShape
            )
            .clickable { onClick() }
            .padding(vertical = 8.dp, horizontal = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = label,
                style = SerieslyTypography.labelMedium,
                color = if (isSelected) fgColor else colorScheme.onSurface,
                maxLines = 1
            )
            Spacer(modifier = Modifier.width(5.dp))
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (isSelected) fgColor else colorScheme.surfaceContainerHighest)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = count.toString(),
                    style = SerieslyTypography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (isSelected) bgColor else colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SideNoteCard(
    note: SideNote,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = colorScheme.surfaceContainerHigh.copy(alpha = 0.7f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = when (note.type) {
                    NoteType.LIBRO -> Icons.Default.Book
                    NoteType.TEMA -> Icons.Default.Tag
                    NoteType.OTRO -> Icons.Default.Movie
                },
                contentDescription = note.type.label,
                tint = colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )

            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = note.title,
                    style = SerieslyTypography.titleMedium,
                    color = colorScheme.onSurface
                )
                if (note.detail.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = note.detail,
                        style = SerieslyTypography.bodyMedium,
                        color = colorScheme.onSurfaceVariant
                    )
                }
            }

            IconButton(onClick = onEdit) {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = "Editar apunte",
                    tint = colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }

            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "Borrar apunte",
                    tint = colorScheme.error,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddMediaDialog(
    onDismiss: () -> Unit,
    onAdd: (MediaItem) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var yearText by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf(MediaType.MOVIE) }
    var selectedStatus by remember { mutableStateOf(WatchStatus.PENDIENTE) }
    var imdbRatingText by remember { mutableStateOf("") }
    var durationText by remember { mutableStateOf("") }
    var synopsis by remember { mutableStateOf("") }
    var posterUrl by remember { mutableStateOf("") }
    var genresText by remember { mutableStateOf("") }

    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = "Añadir nueva obra", style = SerieslyTypography.titleLarge) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (errorMsg != null) {
                    Text(
                        text = errorMsg!!,
                        style = SerieslyTypography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Título (obligatorio)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    MediaType.entries.forEachIndexed { index, type ->
                        SegmentedButton(
                            selected = selectedType == type,
                            onClick = { selectedType = type },
                            shape = SegmentedButtonDefaults.itemShape(index = index, count = MediaType.entries.size)
                        ) {
                            Text(type.label)
                        }
                    }
                }

                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    WatchStatus.entries.forEachIndexed { index, status ->
                        SegmentedButton(
                            selected = selectedStatus == status,
                            onClick = { selectedStatus = status },
                            shape = SegmentedButtonDefaults.itemShape(index = index, count = WatchStatus.entries.size)
                        ) {
                            Text(status.label)
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = yearText,
                        onValueChange = { yearText = it },
                        label = { Text("Año") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = imdbRatingText,
                        onValueChange = { imdbRatingText = it },
                        label = { Text("Nota IMDb") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = durationText,
                    onValueChange = { durationText = it },
                    label = { Text("Duración (min)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = genresText,
                    onValueChange = { genresText = it },
                    label = { Text("Géneros (separados por comas)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = synopsis,
                    onValueChange = { synopsis = it },
                    label = { Text("Sinopsis") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = posterUrl,
                    onValueChange = { posterUrl = it },
                    label = { Text("URL de póster (opcional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isBlank()) {
                        errorMsg = "Debes escribir el título de la obra."
                        return@Button
                    }
                    val yr = yearText.trim().toIntOrNull()
                    val rating = imdbRatingText.trim().replace(',', '.').toDoubleOrNull()
                    val duration = durationText.trim().toIntOrNull()
                    val genres = if (genresText.isBlank()) emptyList() else genresText.split(",").map { it.trim() }.filter { it.isNotEmpty() }

                    val item = MediaItem(
                        title = title.trim(),
                        year = yr,
                        type = selectedType,
                        status = selectedStatus,
                        imdbRating = rating,
                        genres = genres,
                        durationMinutes = duration,
                        synopsis = synopsis.trim(),
                        posterUrl = posterUrl.trim().ifBlank { null }
                    )
                    onAdd(item)
                }
            ) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
private fun AddEditSideNoteDialog(
    note: SideNote?,
    onDismiss: () -> Unit,
    onSave: (SideNote) -> Unit
) {
    var title by remember { mutableStateOf(note?.title ?: "") }
    var detail by remember { mutableStateOf(note?.detail ?: "") }
    var selectedType by remember { mutableStateOf(note?.type ?: NoteType.LIBRO) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (note == null) "Añadir apunte aparte" else "Editar apunte aparte",
                style = SerieslyTypography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (errorMsg != null) {
                    Text(
                        text = errorMsg!!,
                        style = SerieslyTypography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    NoteType.entries.forEachIndexed { index, type ->
                        SegmentedButton(
                            selected = selectedType == type,
                            onClick = { selectedType = type },
                            shape = SegmentedButtonDefaults.itemShape(index = index, count = NoteType.entries.size)
                        ) {
                            Text(type.label)
                        }
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Título del apunte") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = detail,
                    onValueChange = { detail = it },
                    label = { Text("Detalle o autor (opcional)") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isBlank()) {
                        errorMsg = "Escribe un título para el apunte."
                        return@Button
                    }
                    val newOrUpdated = (note ?: SideNote(title = title.trim())).copy(
                        type = selectedType,
                        title = title.trim(),
                        detail = detail.trim(),
                        updatedAt = System.currentTimeMillis()
                    )
                    onSave(newOrUpdated)
                }
            ) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}
