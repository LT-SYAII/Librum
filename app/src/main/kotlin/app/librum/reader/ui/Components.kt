package app.librum.reader.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.librum.reader.ui.theme.LibrumMotion
import app.librum.reader.ui.theme.LocalBrandColors
import app.librum.reader.ui.theme.LocalReducedMotion
import app.librum.reader.ui.theme.Literata

/** Animation length that collapses to zero when the system asks for reduced motion. */
@Composable
fun motionMillis(duration: Int): Int = if (LocalReducedMotion.current) 0 else duration

@Composable
fun SectionHeading(
    title: String,
    modifier: Modifier = Modifier,
    meta: String? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val brand = LocalBrandColors.current
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            title,
            style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp, lineHeight = 25.sp),
            color = brand.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (meta != null) {
            Text(
                meta,
                style = MaterialTheme.typography.bodySmall,
                color = brand.muted,
                maxLines = 1,
                modifier = Modifier.padding(start = 8.dp),
            )
        }
        trailing?.invoke()
    }
}

@Composable
fun SoftCard(
    modifier: Modifier = Modifier,
    color: Color = LocalBrandColors.current.cardSurface,
    shape: Shape = MaterialTheme.shapes.large,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(modifier = modifier, shape = shape, color = color) {
        Column(content = content)
    }
}

/** A rounded, animated reading or goal progress line drawn with calm brand colours. */
@Composable
fun ProgressLine(
    progress: Float,
    modifier: Modifier = Modifier,
    height: Dp = 5.dp,
    color: Color = LocalBrandColors.current.progressFill,
    track: Color = LocalBrandColors.current.progressTrack,
) {
    val shown by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(motionMillis(LibrumMotion.Standard)),
        label = "progress line",
    )
    Canvas(modifier.fillMaxWidth().height(height)) {
        val radius = size.height / 2f
        drawRoundRect(color = track, cornerRadius = CornerRadius(radius, radius))
        if (shown > 0f) {
            val width = (size.width * shown).coerceAtLeast(size.height)
            drawRoundRect(color = color, size = Size(width.coerceAtMost(size.width), size.height), cornerRadius = CornerRadius(radius, radius))
        }
    }
}

@Composable
fun PillTag(
    text: String,
    modifier: Modifier = Modifier,
    background: Color = LocalBrandColors.current.accentSoft,
    content: Color = LocalBrandColors.current.onAccentSoft,
) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.2.sp, fontWeight = FontWeight.SemiBold),
        color = content,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .clip(CircleShape)
            .background(background)
            .padding(horizontal = 9.dp, vertical = 4.dp),
    )
}

@Composable
fun LibrumIconButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color = LocalBrandColors.current.ink,
    container: Color = Color.Transparent,
) {
    Box(
        modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(container)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = description,
            tint = if (enabled) tint else tint.copy(alpha = 0.35f),
            modifier = Modifier.size(22.dp),
        )
    }
}

@Composable
fun LibrumSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    onSearch: () -> Unit = {},
) {
    val brand = LocalBrandColors.current
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        placeholder = { Text(placeholder, style = MaterialTheme.typography.bodyMedium) },
        singleLine = true,
        shape = MaterialTheme.shapes.large,
        leadingIcon = { Icon(LibrumIcons.Search, contentDescription = null, modifier = Modifier.size(20.dp)) },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSearch() }),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = brand.cardSurface,
            unfocusedContainerColor = brand.cardSurface,
            focusedBorderColor = Color.Transparent,
            unfocusedBorderColor = Color.Transparent,
            focusedPlaceholderColor = brand.muted,
            unfocusedPlaceholderColor = brand.muted,
        ),
    )
}

/** A small illustrated still life for empty states, drawn from the active palette. */
@Composable
fun EmptyArtwork(kind: String, modifier: Modifier = Modifier) {
    val brand = LocalBrandColors.current
    val scheme = MaterialTheme.colorScheme
    Canvas(modifier.size(width = 190.dp, height = 140.dp)) {
        val w = size.width
        val h = size.height
        drawCircle(brand.accentSoft, radius = h * 0.46f, center = Offset(w * 0.5f, h * 0.5f))
        when (kind) {
            "journal" -> {
                drawRoundRect(brand.cardSurface, Offset(w * 0.33f, h * 0.18f), Size(w * 0.36f, h * 0.64f), CornerRadius(14f, 14f))
                drawRoundRect(brand.moon, Offset(w * 0.37f, h * 0.22f), Size(w * 0.3f, h * 0.56f), CornerRadius(10f, 10f))
                drawRoundRect(scheme.primary, Offset(w * 0.37f, h * 0.22f), Size(w * 0.035f, h * 0.56f), CornerRadius(4f, 4f))
                drawRoundRect(brand.terracotta, Offset(w * 0.44f, h * 0.32f), Size(w * 0.17f, h * 0.035f), CornerRadius(4f, 4f))
                drawRoundRect(brand.terracotta.copy(alpha = 0.55f), Offset(w * 0.44f, h * 0.4f), Size(w * 0.13f, h * 0.03f), CornerRadius(4f, 4f))
                drawRoundRect(brand.terracotta.copy(alpha = 0.4f), Offset(w * 0.44f, h * 0.47f), Size(w * 0.15f, h * 0.03f), CornerRadius(4f, 4f))
                val pen = androidx.compose.ui.graphics.Path().apply {
                    moveTo(w * 0.7f, h * 0.3f)
                    lineTo(w * 0.82f, h * 0.58f)
                    lineTo(w * 0.76f, h * 0.62f)
                    lineTo(w * 0.64f, h * 0.34f)
                    close()
                }
                drawPath(pen, brand.terracotta)
                drawLine(brand.terracotta, Offset(w * 0.64f, h * 0.34f), Offset(w * 0.7f, h * 0.3f), strokeWidth = 4f, cap = StrokeCap.Round)
            }
            "clock" -> {
                val center = Offset(w * 0.5f, h * 0.48f)
                drawCircle(scheme.surface, radius = h * 0.3f, center = center)
                drawCircle(scheme.primary, radius = h * 0.3f, center = center, style = Stroke(width = h * 0.035f))
                drawLine(scheme.primary, center, Offset(center.x, center.y - h * 0.17f), strokeWidth = h * 0.03f, cap = StrokeCap.Round)
                drawLine(scheme.primary, center, Offset(center.x + w * 0.11f, center.y + h * 0.05f), strokeWidth = h * 0.03f, cap = StrokeCap.Round)
                drawCircle(brand.terracotta, radius = h * 0.035f, center = center)
                repeat(4) { index ->
                    val x = w * (0.2f + index * 0.09f)
                    val bar = h * (0.1f + (index % 3) * 0.05f)
                    drawRoundRect(
                        if (index == 3) scheme.primary else brand.weekBar,
                        Offset(x, h * 0.86f - bar),
                        Size(w * 0.045f, bar),
                        CornerRadius(4f, 4f),
                    )
                }
            }
            else -> {
                val base = h * 0.78f
                drawRoundRect(brand.claySoft, Offset(w * 0.24f, base - h * 0.32f), Size(w * 0.12f, h * 0.32f), CornerRadius(6f, 6f))
                drawRoundRect(brand.terracotta, Offset(w * 0.37f, base - h * 0.4f), Size(w * 0.13f, h * 0.4f), CornerRadius(6f, 6f))
                drawRoundRect(brand.moon, Offset(w * 0.51f, base - h * 0.36f), Size(w * 0.12f, h * 0.36f), CornerRadius(6f, 6f))
                drawRoundRect(brand.cardSurface, Offset(w * 0.65f, base - h * 0.27f), Size(w * 0.12f, h * 0.27f), CornerRadius(6f, 6f))
                drawLine(scheme.primary, Offset(w * 0.2f, base + 4f), Offset(w * 0.82f, base + 4f), strokeWidth = 5f, cap = StrokeCap.Round)
                drawCircle(brand.moon, radius = h * 0.09f, center = Offset(w * 0.76f, h * 0.2f))
                drawRoundRect(brand.cardSurface, Offset(w * 0.4f, h * 0.2f), Size(w * 0.18f, h * 0.035f), CornerRadius(4f, 4f))
                drawRoundRect(brand.pine.copy(alpha = 0.5f), Offset(w * 0.4f, h * 0.27f), Size(w * 0.11f, h * 0.028f), CornerRadius(4f, 4f))
            }
        }
    }
}
