package es.jpe.seriesly.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import es.jpe.seriesly.domain.model.MediaItem
import es.jpe.seriesly.domain.model.MediaType
import es.jpe.seriesly.domain.model.PlatformCategory
import es.jpe.seriesly.domain.model.PlatformEntry
import es.jpe.seriesly.domain.model.WatchStatus
import es.jpe.seriesly.ui.components.BlurredPosterCard
import es.jpe.seriesly.ui.components.PosterImage
import es.jpe.seriesly.ui.components.StatusButtonGroup
import es.jpe.seriesly.ui.theme.SerieslyThemeDefaults
import es.jpe.seriesly.ui.theme.SerieslyTypography
import es.jpe.seriesly.util.formatDurationLong
import es.jpe.seriesly.util.formatRating
import es.jpe.seriesly.util.formatSpanishDate

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MediaDetailSheet(
    item: MediaItem,
    onStatusChange: (WatchStatus) -> Unit,
    onUpdateItem: (MediaItem) -> Unit,
    onDeleteItem: (Long) -> Unit,
    onDismiss: () -> Unit,
    onRefreshPlatforms: (() -> Unit)? = null,
    isRefreshingPlatforms: Boolean = false
) {
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showEditDetailsDialog by remember { mutableStateOf(false) }
    var showEditPlatformsDialog by remember { mutableStateOf(false) }

    var personalNotesText by remember { mutableStateOf(item.personalNotes) }
    var selectedPersonalRating by remember { mutableStateOf(item.personalRating) }

    val colorScheme = MaterialTheme.colorScheme
    val extended = SerieslyThemeDefaults.extendedColors
    val isSaved = (item.id != 0L)
    val activeStatus = if (isSaved) item.status else null

    LaunchedEffect(item.id, item.title) {
        if (item.platforms.isEmpty() && onRefreshPlatforms != null && !isRefreshingPlatforms) {
            onRefreshPlatforms()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
        ) {
            // Cabecera Hero con carátula y fondo difuminado
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(230.dp)
            ) {
                BlurredPosterCard(
                    posterUrl = item.posterUrl,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(230.dp),
                    shape = androidx.compose.ui.graphics.RectangleShape,
                    veilAlpha = 0.70f
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(110.dp)
                                .height(160.dp)
                                .clip(MaterialTheme.shapes.medium)
                        ) {
                            PosterImage(
                                posterUrl = item.posterUrl,
                                title = item.title,
                                year = item.year,
                                type = item.type,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(160.dp)
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                style = SerieslyTypography.headlineMedium,
                                color = colorScheme.onSurface,
                                maxLines = 2
                            )

                            Spacer(modifier = Modifier.height(4.dp))

                            Text(
                                text = "${item.type.label} · ${item.year ?: "Sin año"}",
                                style = SerieslyTypography.titleSmall,
                                color = colorScheme.primary
                            )

                            Spacer(modifier = Modifier.height(4.dp))

                            Text(
                                text = formatDurationLong(item.durationMinutes),
                                style = SerieslyTypography.bodyMedium,
                                color = colorScheme.onSurfaceVariant
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Star,
                                    contentDescription = "Nota IMDb",
                                    tint = extended.ratingAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "${formatRating(item.imdbRating)} IMDb",
                                    style = SerieslyTypography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                // Acciones de cabecera (Editar y Eliminar si ya pertenece a la lista)
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                ) {
                    IconButton(onClick = { showEditDetailsDialog = true }) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Editar detalles",
                            tint = colorScheme.onSurface
                        )
                    }
                    if (isSaved) {
                        IconButton(onClick = { showDeleteConfirm = true }) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Eliminar de mi lista",
                                tint = colorScheme.error
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // Grupos de botones conectados Pendiente / Viendo / Vista (Desmarcado si id == 0L)
                StatusButtonGroup(
                    currentStatus = activeStatus,
                    onStatusSelected = { newStatus -> onStatusChange(newStatus) }
                )

                if (!isSaved) {
                    Button(
                        onClick = { onStatusChange(WatchStatus.PENDIENTE) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(imageVector = Icons.Default.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Añadir a mi lista (como Pendiente)")
                    }
                }

                // Sinopsis en español
                if (item.synopsis.isNotBlank()) {
                    Column {
                        Text(
                            text = "Sinopsis",
                            style = SerieslyTypography.titleMedium,
                            color = colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = item.synopsis,
                            style = SerieslyTypography.bodyLarge,
                            color = colorScheme.onSurface
                        )
                    }
                }

                // Géneros
                if (item.genres.isNotEmpty()) {
                    Column {
                        Text(
                            text = "Géneros",
                            style = SerieslyTypography.titleMedium,
                            color = colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            item.genres.forEach { genre ->
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(colorScheme.primaryContainer)
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = genre,
                                        style = SerieslyTypography.labelMedium,
                                        color = colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }
                    }
                }

                // Mi nota personal (1 a 10)
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Mi puntuación personal",
                            style = SerieslyTypography.titleMedium,
                            color = colorScheme.primary
                        )
                        if (selectedPersonalRating != null) {
                            TextButton(
                                onClick = {
                                    selectedPersonalRating = null
                                    onUpdateItem(item.copy(personalRating = null))
                                }
                            ) {
                                Text("Borrar nota")
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        (1..10).forEach { ratingVal ->
                            val isSelected = (selectedPersonalRating == ratingVal)
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isSelected) colorScheme.primary else colorScheme.surfaceContainerHigh
                                    )
                                    .clickable {
                                        selectedPersonalRating = ratingVal
                                        onUpdateItem(item.copy(personalRating = ratingVal))
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = ratingVal.toString(),
                                    style = SerieslyTypography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = if (isSelected) colorScheme.onPrimary else colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                // Notas personales editables
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Mis notas personales",
                            style = SerieslyTypography.titleMedium,
                            color = colorScheme.primary
                        )
                        if (personalNotesText != item.personalNotes) {
                            TextButton(
                                onClick = {
                                    onUpdateItem(item.copy(personalNotes = personalNotesText))
                                }
                            ) {
                                Text("Guardar notas")
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    OutlinedTextField(
                        value = personalNotesText,
                        onValueChange = {
                            personalNotesText = it
                            onUpdateItem(item.copy(personalNotes = it))
                        },
                        placeholder = { Text("Escribe tus impresiones o comentarios sobre esta obra...") },
                        modifier = Modifier.fillMaxWidth(),
                        maxLines = 4
                    )
                }

                // Plataformas en España agrupadas en 4 categorías
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Plataformas en España",
                                style = SerieslyTypography.titleMedium,
                                color = colorScheme.primary
                            )
                            Text(
                                text = "Comprobado el ${formatSpanishDate(item.platformsCheckedDate)}",
                                style = SerieslyTypography.bodySmall,
                                color = colorScheme.onSurfaceVariant
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (onRefreshPlatforms != null) {
                                if (isRefreshingPlatforms) {
                                    CircularProgressIndicator(
                                        modifier = Modifier
                                            .padding(horizontal = 8.dp)
                                            .size(20.dp),
                                        strokeWidth = 2.dp,
                                        color = colorScheme.primary
                                    )
                                } else {
                                    IconButton(onClick = onRefreshPlatforms) {
                                        Icon(
                                            imageVector = Icons.Default.Refresh,
                                            contentDescription = "Buscar o actualizar plataformas",
                                            tint = colorScheme.primary
                                        )
                                    }
                                }
                            }

                            IconButton(onClick = { showEditPlatformsDialog = true }) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = "Editar plataformas",
                                    tint = colorScheme.primary
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    if (item.platforms.isEmpty()) {
                        Text(
                            text = "Sin datos de plataformas actualmente.",
                            style = SerieslyTypography.bodyMedium,
                            color = colorScheme.onSurfaceVariant
                        )
                    } else {
                        PlatformCategory.entries.forEach { category ->
                            val categoryPlatforms = item.platforms.filter { it.category == category }
                            if (categoryPlatforms.isNotEmpty()) {
                                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                                    Text(
                                        text = category.label,
                                        style = SerieslyTypography.labelLarge,
                                        color = colorScheme.secondary
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        categoryPlatforms.forEach { p ->
                                            Box(
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .background(colorScheme.secondaryContainer)
                                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                                            ) {
                                                Text(
                                                    text = p.name,
                                                    style = SerieslyTypography.labelMedium,
                                                    color = colorScheme.onSecondaryContainer
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (isSaved) {
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { showDeleteConfirm = true },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = colorScheme.error),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(imageVector = Icons.Default.Delete, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Eliminar de mi lista")
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }

    // Confirmación en línea de eliminación
    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("¿Eliminar de tu lista?") },
            text = { Text("Se eliminará «${item.title}» y todos sus datos guardados localmente.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteItem(item.id)
                        showDeleteConfirm = false
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colorScheme.error)
                ) {
                    Text("Eliminar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    if (showEditDetailsDialog) {
        EditDetailsDialog(
            item = item,
            onDismiss = { showEditDetailsDialog = false },
            onSave = { updated ->
                onUpdateItem(updated)
                showEditDetailsDialog = false
            }
        )
    }

    if (showEditPlatformsDialog) {
        EditPlatformsDialog(
            item = item,
            onDismiss = { showEditPlatformsDialog = false },
            onSave = { updated ->
                onUpdateItem(updated)
                showEditPlatformsDialog = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditDetailsDialog(
    item: MediaItem,
    onDismiss: () -> Unit,
    onSave: (MediaItem) -> Unit
) {
    var title by remember { mutableStateOf(item.title) }
    var yearText by remember { mutableStateOf(item.year?.toString() ?: "") }
    var selectedType by remember { mutableStateOf(item.type) }
    var imdbRatingText by remember { mutableStateOf(item.imdbRating?.toString() ?: "") }
    var durationText by remember { mutableStateOf(item.durationMinutes?.toString() ?: "") }
    var synopsis by remember { mutableStateOf(item.synopsis) }
    var posterUrl by remember { mutableStateOf(item.posterUrl ?: "") }
    var genresText by remember { mutableStateOf(item.genres.joinToString(", ")) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Editar datos de la obra") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Título") },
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
                    label = { Text("Géneros") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = synopsis,
                    onValueChange = { synopsis = it },
                    label = { Text("Sinopsis") },
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = posterUrl,
                    onValueChange = { posterUrl = it },
                    label = { Text("URL de carátula / póster") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val yr = yearText.trim().toIntOrNull()
                    val rating = imdbRatingText.trim().replace(',', '.').toDoubleOrNull()
                    val duration = durationText.trim().toIntOrNull()
                    val genres = if (genresText.isBlank()) emptyList() else genresText.split(",").map { it.trim() }.filter { it.isNotEmpty() }

                    val updated = item.copy(
                        title = title.trim(),
                        year = yr,
                        type = selectedType,
                        imdbRating = rating,
                        durationMinutes = duration,
                        genres = genres,
                        synopsis = synopsis.trim(),
                        posterUrl = posterUrl.trim().ifBlank { null }
                    )
                    onSave(updated)
                }
            ) {
                Text("Guardar cambios")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun EditPlatformsDialog(
    item: MediaItem,
    onDismiss: () -> Unit,
    onSave: (MediaItem) -> Unit
) {
    var platformList by remember { mutableStateOf(item.platforms.toMutableList()) }
    var newPlatformName by remember { mutableStateOf("") }
    var newCategory by remember { mutableStateOf(PlatformCategory.SUSCRIPCION) }
    var checkedDate by remember { mutableStateOf(item.platformsCheckedDate) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Editar plataformas en España") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = checkedDate,
                    onValueChange = { checkedDate = it },
                    label = { Text("Fecha de comprobación (AAAA-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Añadir plataforma",
                    style = SerieslyTypography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )

                OutlinedTextField(
                    value = newPlatformName,
                    onValueChange = { newPlatformName = it },
                    label = { Text("Nombre de la plataforma (ej. Netflix, HBO Max)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    PlatformCategory.entries.forEachIndexed { index, cat ->
                        SegmentedButton(
                            selected = newCategory == cat,
                            onClick = { newCategory = cat },
                            shape = SegmentedButtonDefaults.itemShape(index = index, count = PlatformCategory.entries.size)
                        ) {
                            Text(cat.label)
                        }
                    }
                }

                Button(
                    onClick = {
                        if (newPlatformName.isNotBlank()) {
                            platformList.add(PlatformEntry(newPlatformName.trim(), newCategory))
                            newPlatformName = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(imageVector = Icons.Default.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Añadir a la lista")
                }

                Text(
                    text = "Plataformas guardadas",
                    style = SerieslyTypography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )

                if (platformList.isEmpty()) {
                    Text(
                        text = "Sin plataformas agregadas.",
                        style = SerieslyTypography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    platformList.forEachIndexed { index, entry ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${entry.name} (${entry.category.label})",
                                style = SerieslyTypography.bodyMedium
                            )
                            IconButton(onClick = { platformList.removeAt(index) }) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "Borrar",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        item.copy(
                            platforms = platformList.toList(),
                            platformsCheckedDate = checkedDate.trim().ifBlank { MediaItem.DEFAULT_PLATFORMS_CHECKED_DATE }
                        )
                    )
                }
            ) {
                Text("Guardar plataformas")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}
