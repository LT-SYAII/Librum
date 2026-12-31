package app.librum.reader.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.librum.reader.ui.theme.LibrumMotion
import app.librum.reader.ui.theme.LocalBrandColors

/** A destination in the app's navigation shell. */
data class NavDestination(val route: String, val label: String, val icon: ImageVector)

/**
 * The phone shell: a quiet paper bar where the current destination settles into a soft green
 * pill. Icons shrink slightly when inactive, so the change reads even before the color lands.
 */
@Composable
fun LibrumNavigationBar(
    destinations: List<NavDestination>,
    current: String?,
    badges: Map<String, Int> = emptyMap(),
    minimal: Boolean = false,
    onSelect: (String) -> Unit,
) {
    val brand = LocalBrandColors.current
    Surface(color = brand.navContainer) {
        Column(Modifier.navigationBarsPadding()) {
            Box(Modifier.fillMaxWidth().height(1.dp).background(brand.navLine))
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                destinations.forEach { destination ->
                    NavigationItem(
                        destination = destination,
                        active = current == destination.route,
                        badge = badges[destination.route] ?: 0,
                        minimal = minimal,
                        modifier = Modifier.weight(1f),
                        onClick = { onSelect(destination.route) },
                    )
                }
            }
        }
    }
}

/** The tablet shell: the same items in a column, with the Librum mark above them. */
@Composable
fun LibrumNavigationRail(
    destinations: List<NavDestination>,
    current: String?,
    badges: Map<String, Int> = emptyMap(),
    minimal: Boolean = false,
    onSelect: (String) -> Unit,
) {
    val brand = LocalBrandColors.current
    Surface(color = brand.navContainer) {
        Row(Modifier.fillMaxHeight().safeDrawingPadding()) {
            Column(
                Modifier
                    .fillMaxHeight()
                    .width(100.dp)
                    .padding(horizontal = 10.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    LibrumIcons.OpenBook,
                    contentDescription = null,
                    tint = brand.pine,
                    modifier = Modifier.padding(bottom = 14.dp).size(30.dp),
                )
                destinations.forEach { destination ->
                    NavigationItem(
                        destination = destination,
                        active = current == destination.route,
                        badge = badges[destination.route] ?: 0,
                        minimal = minimal,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { onSelect(destination.route) },
                    )
                }
            }
            Box(Modifier.fillMaxHeight().width(1.dp).background(brand.navLine))
        }
    }
}

@Composable
private fun NavigationItem(
    destination: NavDestination,
    active: Boolean,
    badge: Int,
    minimal: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val brand = LocalBrandColors.current
    val fill by animateColorAsState(
        if (active) colors.secondaryContainer else Color.Transparent,
        tween(LibrumMotion.Standard),
        label = "navigation fill",
    )
    val tint by animateColorAsState(
        if (active) colors.onSecondaryContainer else brand.muted,
        tween(LibrumMotion.Standard),
        label = "navigation tint",
    )
    val scale by animateFloatAsState(
        if (active) 1f else 0.9f,
        spring(dampingRatio = LibrumMotion.SpringDamping, stiffness = Spring.StiffnessMediumLow),
        label = "navigation icon",
    )
    Column(
        modifier
            .clip(RoundedCornerShape(18.dp))
            .selectable(selected = active, role = Role.Tab, onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.width(60.dp).height(32.dp).background(fill, RoundedCornerShape(16.dp)), contentAlignment = Alignment.Center) {
            BadgedBox(badge = { if (badge > 0) Badge { Text(if (badge > 99) "99+" else badge.toString()) } }) {
            Icon(
                destination.icon,
                contentDescription = destination.label,
                tint = tint,
                modifier = Modifier.size(22.dp).graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                },
            )
        }
        }
        if (!minimal) {
            Spacer(Modifier.height(4.dp))
            Text(
                destination.label,
                style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.sp),
                color = if (active) brand.ink else brand.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
