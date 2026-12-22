package es.jpe.seriesly.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import es.jpe.seriesly.NavTab
import es.jpe.seriesly.ui.theme.SerieslyTypography

@Composable
fun ExpressiveToolbar(
    tabs: List<NavTab>,
    selectedTabIndex: Int,
    onTabSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    onAddClick: (() -> Unit)? = null
) {
    val colorScheme = MaterialTheme.colorScheme

    Row(
        modifier = modifier
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Píldora del Expressive Toolbar flotante con las pestañas de navegación
        Surface(
            modifier = Modifier
                .shadow(
                    elevation = 14.dp,
                    shape = CircleShape,
                    spotColor = colorScheme.primary.copy(alpha = 0.35f)
                )
                .clip(CircleShape)
                .background(colorScheme.surfaceContainerHighest.copy(alpha = 0.95f))
                .border(
                    width = 1.dp,
                    color = colorScheme.outlineVariant.copy(alpha = 0.45f),
                    shape = CircleShape
                ),
            color = Color.Transparent
        ) {
            Row(
                modifier = Modifier
                    .height(56.dp)
                    .padding(horizontal = 6.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEachIndexed { index, tab ->
                    val isSelected = (index == selectedTabIndex)

                    val animatedBg by animateColorAsState(
                        targetValue = if (isSelected) colorScheme.primaryContainer else Color.Transparent,
                        animationSpec = tween(durationMillis = 240),
                        label = "toolbar_bg_$index"
                    )

                    val animatedFg by animateColorAsState(
                        targetValue = if (isSelected) colorScheme.onPrimaryContainer else colorScheme.onSurfaceVariant,
                        animationSpec = tween(durationMillis = 240),
                        label = "toolbar_fg_$index"
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(animatedBg)
                            .clickable(
                                role = Role.Tab,
                                onClickLabel = "Navegar a ${tab.title}"
                            ) { onTabSelected(index) }
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.title,
                                tint = animatedFg,
                                modifier = Modifier.size(20.dp)
                            )

                            AnimatedVisibility(
                                visible = isSelected,
                                enter = fadeIn(tween(200)) + expandHorizontally(tween(200)),
                                exit = fadeOut(tween(160)) + shrinkHorizontally(tween(160))
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = tab.title,
                                        style = SerieslyTypography.labelLarge.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.5.sp
                                        ),
                                        color = animatedFg,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        // Botón FAB independiente de Añadir (+) a la izquierda de la barra (solo en "Mi lista")
        AnimatedVisibility(
            visible = onAddClick != null,
            enter = fadeIn(tween(240)) + expandHorizontally(tween(240)),
            exit = fadeOut(tween(180)) + shrinkHorizontally(tween(180))
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Spacer(modifier = Modifier.width(10.dp))

                Surface(
                    onClick = { onAddClick?.invoke() },
                    modifier = Modifier
                        .size(56.dp)
                        .shadow(
                            elevation = 14.dp,
                            shape = RoundedCornerShape(22.dp),
                            spotColor = colorScheme.primary.copy(alpha = 0.35f)
                        ),
                    shape = RoundedCornerShape(22.dp),
                    color = colorScheme.tertiaryContainer,
                    contentColor = colorScheme.onTertiaryContainer
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Añadir obra",
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }
        }
    }
}
