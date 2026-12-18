package app.riderhealth.ridermode

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.outlined.BeachAccess
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import app.riderhealth.core.ui.BigButton
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker

/** Default spot when there is no GPS fix yet: central Dubai. */
private const val DEFAULT_LAT = 25.2048
private const val DEFAULT_LON = 55.2708

/** Shade and water nearby, on an OpenStreetMap map, with the nearest one at the bottom. */
@Composable
fun MapScreen(lat: Double?, lon: Double?, onBack: () -> Unit, showMap: Boolean = true) {
    val context = LocalContext.current
    val here = (lat ?: DEFAULT_LAT) to (lon ?: DEFAULT_LON)
    var places by remember { mutableStateOf<List<Place>?>(null) }
    var filter by remember { mutableStateOf(setOf(PlaceKind.SHADE, PlaceKind.WATER)) }
    LaunchedEffect(here) { places = Places.near(here.first, here.second) }
    val shown = places.orEmpty().filter { p -> p.kinds.any { it in filter } }
    val c = MaterialTheme.colorScheme
    Box(Modifier.fillMaxSize().background(Color(0xFFE8EEEA))) {
        if (showMap) AndroidView(
            factory = { ctx ->
                Configuration.getInstance().userAgentValue = ctx.packageName
                MapView(ctx).apply {
                    setTileSource(TileSourceFactory.MAPNIK)
                    setMultiTouchControls(true)
                    controller.setZoom(16.0)
                    controller.setCenter(GeoPoint(here.first, here.second))
                }
            },
            update = { map ->
                map.overlays.clear()
                map.overlays += Marker(map).apply { position = GeoPoint(here.first, here.second); title = "You" }
                shown.forEach { p -> map.overlays += Marker(map).apply { position = GeoPoint(p.lat, p.lon); title = p.name } }
                map.invalidate()
            },
            modifier = Modifier.fillMaxSize(),
        )
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                Modifier.size(44.dp).shadow(4.dp, CircleShape).clip(CircleShape).background(c.surface).clickable(onClick = onBack).semantics { contentDescription = "Back" },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, null, modifier = Modifier.size(28.dp)) }
            listOf(
                Triple(PlaceKind.SHADE, R.string.rm_shade, Icons.Outlined.BeachAccess),
                Triple(PlaceKind.WATER, R.string.rm_water, Icons.Outlined.WaterDrop),
                Triple(PlaceKind.REST, R.string.rm_rest, Icons.Outlined.Schedule),
            ).forEach { (k, label, icon) ->
                val on = k in filter
                Row(
                    Modifier.height(44.dp).shadow(3.dp, RoundedCornerShape(22.dp)).clip(RoundedCornerShape(22.dp))
                        .background(if (on) c.primaryContainer else c.surface).border(2.dp, if (on) c.primary else c.outlineVariant, RoundedCornerShape(22.dp))
                        .clickable { filter = if (on) filter - k else filter + k }.padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(if (on) Icons.Rounded.Check else icon, null, tint = c.primary, modifier = Modifier.size(18.dp))
                    Text(stringResource(label), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold))
                }
            }
        }
        val nearest = shown.firstOrNull()
        Column(
            Modifier.align(Alignment.BottomCenter).padding(16.dp).fillMaxWidth().shadow(8.dp, RoundedCornerShape(28.dp))
                .clip(RoundedCornerShape(28.dp)).background(c.surface).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (nearest == null) {
                Text(if (places == null) "…" else stringResource(R.string.rm_no_places), style = MaterialTheme.typography.titleMedium)
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Box(Modifier.size(52.dp).clip(RoundedCornerShape(18.dp)).background(c.primaryContainer), contentAlignment = Alignment.Center) {
                        Icon(kindIcon(nearest.kinds.first()), null, tint = c.primary, modifier = Modifier.size(28.dp))
                    }
                    val labels = nearest.kinds.map { kindLabel(it) }
                    Column {
                        Text(nearest.name, style = MaterialTheme.typography.titleLarge)
                        Text(
                            "${nearest.metres} m · " + labels.joinToString(" · "),
                            style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant,
                        )
                    }
                }
                BigButton(stringResource(R.string.rm_go_there), onClick = {
                    runCatching {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, Uri.parse("geo:${nearest.lat},${nearest.lon}?q=${nearest.lat},${nearest.lon}(${Uri.encode(nearest.name)})"))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    }
                })
            }
        }
    }
}

private fun kindIcon(k: PlaceKind): ImageVector = when (k) {
    PlaceKind.SHADE -> Icons.Outlined.BeachAccess
    PlaceKind.WATER -> Icons.Outlined.WaterDrop
    PlaceKind.REST -> Icons.Outlined.Schedule
}

@Composable
private fun kindLabel(k: PlaceKind) = stringResource(
    when (k) {
        PlaceKind.SHADE -> R.string.rm_shade
        PlaceKind.WATER -> R.string.rm_water
        PlaceKind.REST -> R.string.rm_rest
    },
)
