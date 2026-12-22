package es.jpe.seriesly.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import es.jpe.seriesly.domain.model.WatchStatus
import es.jpe.seriesly.ui.theme.SerieslyThemeDefaults
import es.jpe.seriesly.ui.theme.SerieslyTypography

@Composable
fun StatusButtonGroup(
    currentStatus: WatchStatus,
    onStatusSelected: (WatchStatus) -> Unit,
    modifier: Modifier = Modifier
) {
    val extended = SerieslyThemeDefaults.extendedColors
    val colorScheme = MaterialTheme.colorScheme

    // Carril translúcido esmerilado
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(CircleShape)
            .background(colorScheme.surfaceContainerHigh.copy(alpha = 0.65f))
            .border(
                width = 1.dp,
                color = colorScheme.outlineVariant.copy(alpha = 0.35f),
                shape = CircleShape
            )
            .padding(3.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            WatchStatus.entries.forEach { status ->
                val isSelected = (status == currentStatus)

                // Peso animado: 1f sin seleccionar, 1.36f seleccionado
                val weight by animateFloatAsState(
                    targetValue = if (isSelected) 1.36f else 1.0f,
                    animationSpec = tween(durationMillis = 220),
                    label = "weight_$status"
                )

                val (targetBg, targetFg, targetGlow) = when (status) {
                    WatchStatus.PENDIENTE -> Triple(extended.statusPendienteBg, extended.statusPendienteFg, extended.glowPendiente)
                    WatchStatus.VIENDO -> Triple(extended.statusViendoBg, extended.statusViendoFg, extended.glowViendo)
                    WatchStatus.VISTA -> Triple(extended.statusVistaBg, extended.statusVistaFg, extended.glowVista)
                }

                val animatedBg by animateColorAsState(
                    targetValue = if (isSelected) targetBg else Color.Transparent,
                    animationSpec = tween(220),
                    label = "bg_$status"
                )
                val animatedFg by animateColorAsState(
                    targetValue = if (isSelected) targetFg else colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                    animationSpec = tween(220),
                    label = "fg_$status"
                )

                // Brillo exterior (glow) suave
                val shadowModifier = if (isSelected) {
                    Modifier.shadow(
                        elevation = 4.dp,
                        shape = CircleShape,
                        spotColor = targetGlow,
                        ambientColor = targetGlow
                    )
                } else Modifier

                Box(
                    modifier = Modifier
                        .weight(weight)
                        .fillMaxHeight()
                        .then(shadowModifier)
                        .clip(CircleShape)
                        .background(
                            brush = if (isSelected) {
                                Brush.verticalGradient(
                                    colors = listOf(
                                        animatedBg.copy(alpha = 0.95f),
                                        animatedBg
                                    )
                                )
                            } else {
                                SolidColor(Color.Transparent)
                            }
                        )
                        .border(
                            width = if (isSelected) 1.dp else 0.dp,
                            color = if (isSelected) animatedFg.copy(alpha = 0.35f) else Color.Transparent,
                            shape = CircleShape
                        )
                        .clickable(
                            role = Role.Button,
                            onClickLabel = "Marcar como ${status.label}"
                        ) {
                            if (!isSelected) {
                                onStatusSelected(status)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                tint = animatedFg,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                        }
                        Text(
                            text = status.label,
                            style = SerieslyTypography.labelMedium,
                            color = animatedFg,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
