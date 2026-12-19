package app.librum.reader.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.librum.reader.ui.theme.LocalBrandColors

/**
 * A pill filter shared by the library and the notebook: a filled primary chip when active,
 * a quiet outline when not. Height is 36dp.
 */
@Composable
fun LibrumChip(label: String, active: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val brand = LocalBrandColors.current
    val colors = MaterialTheme.colorScheme
    Row(
        modifier
            .height(36.dp)
            .clip(CircleShape)
            .background(if (active) colors.primary else Color.Transparent)
            .border(1.dp, if (active) Color.Transparent else brand.chipOutline, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp, letterSpacing = 0.sp),
            color = if (active) colors.onPrimary else brand.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
