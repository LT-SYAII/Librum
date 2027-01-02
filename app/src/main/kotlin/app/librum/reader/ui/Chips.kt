package app.librum.reader.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.librum.reader.ui.theme.LocalBrandColors

@Composable
fun LibrumChip(label: String, active: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val brand = LocalBrandColors.current
    val scheme = MaterialTheme.colorScheme
    FilterChip(
        selected = active,
        onClick = onClick,
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        shape = RoundedCornerShape(12.dp),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = brand.cardSurface,
            labelColor = brand.muted,
            selectedContainerColor = scheme.primary,
            selectedLabelColor = scheme.onPrimary,
        ),
        modifier = modifier,
    )
}
