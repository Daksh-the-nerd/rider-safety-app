package app.riderhealth.ridermode

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.view.MotionEvent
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
import androidx.compose.material.icons.outlined.AcUnit
import androidx.compose.material.icons.outlined.BeachAccess
import androidx.compose.material.icons.outlined.MyLocation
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
import androidx.compose.ui.graphics.toArgb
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

/** Business Bay, Dubai: used in test builds when the phone is not in the UAE (the emulator starts in California). */
private const val TEST_LAT = 25.1857
private const val TEST_LON = 55.2650
private val RtaGreen = Color(0xFF0E7C5A)
private val ShadeOrange = Color(0xFFE8772E)
private val WaterBlue = Color(0xFF1767A6)
private val RestTeal = Color(0xFF2A9D8F)
private val RiderBlue = Color(0xFF2962FF)

fun inUae(lat: Double, lon: Double) = lat in 22.5..26.5 && lon in 51.0..56.5

/**
 * Shade, water and rest near the rider, on an OpenStreetMap map that follows the rider.
 * RTA's rider rest areas are shown as big green pins; other places as small coloured pins.
 */
@SuppressLint("ClickableViewAccessibility")
@Composable
fun MapScreen(lat: Double?, lon: Double?, onBack: () -> Unit, showMap: Boolean = true, testBuild: Boolean = false) {
    val context = LocalContext.current
    val useTestSpot = testBuild && (lat == null || lon == null || !inUae(lat, lon))
    val here = if (useTestSpot || lat == null || lon == null) TEST_LAT to TEST_LON else lat to lon
    var places by remember { mutableStateOf<List<Place>?>(null) }
    var fetchedAt by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var filter by remember { mutableStateOf(setOf(PlaceKind.SHADE, PlaceKind.WATER, PlaceKind.REST)) }
    var selected by remember { mutableStateOf<Place?>(null) }
    var follow by remember { mutableStateOf(true) }

    // Fetch again once the rider has moved 500 m from where the places were looked up.
    LaunchedEffect(here) {
        val last = fetchedAt
        if (last == null || Places.metres(last.first, last.second, here.first, here.second) > 500) {
            fetchedAt = here
            val rta = RtaRestAreas.near(context, here.first, here.second)
            val osm = Places.near(here.first, here.second)
            places = (rta + osm)
        }
    }
    // Distances follow the rider between fetches.
    val shown = places.orEmpty()
        .map { it.copy(metres = Places.metres(here.first, here.second, it.lat, it.lon)) }
        .filter { p -> p.kinds.any { it in filter } }
        .sortedWith(compareBy<Place> { if (it.rta && it.metres < 3_000) 0 else 1 }.thenBy { it.metres })
    val card = selected?.let { s -> shown.firstOrNull { it.name == s.name && it.lat == s.lat } } ?: shown.firstOrNull()
    val c = MaterialTheme.colorScheme

    Box(Modifier.fillMaxSize().background(Color(0xFFE8EEEA))) {
        if (showMap) {
            val dpScale = context.resources.displayMetrics.density
            AndroidView(
                factory = { ctx ->
                    Configuration.getInstance().userAgentValue = ctx.packageName
                    MapView(ctx).apply {
                        setTileSource(TileSourceFactory.MAPNIK)
                        setMultiTouchControls(true)
                        zoomController.setVisibility(org.osmdroid.views.CustomZoomButtonsController.Visibility.NEVER)
                        controller.setZoom(15.5)
                        controller.setCenter(GeoPoint(here.first, here.second))
                        setOnTouchListener { _, e -> if (e.action == MotionEvent.ACTION_MOVE) follow = false; false }
                    }
                },
                update = { map ->
                    map.overlays.clear()
                    shown.asReversed().forEach { p ->
                        val colour = when {
                            p.rta -> RtaGreen
                            PlaceKind.WATER in p.kinds && PlaceKind.SHADE !in p.kinds -> WaterBlue
                            PlaceKind.SHADE in p.kinds -> ShadeOrange
                            else -> RestTeal
                        }
                        map.overlays += Marker(map).apply {
                            position = GeoPoint(p.lat, p.lon)
                            title = p.name
                            icon = dot(colour, if (p.rta) 26 else 18, dpScale)
                            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                            setOnMarkerClickListener { _, _ -> selected = p; true }
                        }
                    }
                    map.overlays += Marker(map).apply {
                        position = GeoPoint(here.first, here.second)
                        icon = dot(RiderBlue, 20, dpScale)
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                        setOnMarkerClickListener { _, _ -> true }
                    }
                    if (follow) map.controller.animateTo(GeoPoint(here.first, here.second))
                    map.invalidate()
                },
                modifier = Modifier.fillMaxSize(),
            )
        }
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
            if (useTestSpot) Text(
                stringResource(R.string.rm_test_location),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold), color = Color.White,
                modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(ShadeOrange).padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
        Column(Modifier.align(Alignment.BottomCenter).padding(16.dp), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (!follow) Box(
                Modifier.size(52.dp).shadow(4.dp, CircleShape).clip(CircleShape).background(c.surface).clickable { follow = true }
                    .semantics { contentDescription = "Follow me" },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Outlined.MyLocation, null, tint = RiderBlue, modifier = Modifier.size(26.dp)) }
            Column(
                Modifier.fillMaxWidth().shadow(8.dp, RoundedCornerShape(28.dp)).clip(RoundedCornerShape(28.dp)).background(c.surface).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (card == null) {
                    Text(if (places == null) "…" else stringResource(R.string.rm_no_places), style = MaterialTheme.typography.titleMedium)
                } else {
                    PlaceCard(card)
                    BigButton(stringResource(R.string.rm_go_there), onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=${card.lat},${card.lon}&mode=l")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        }.onFailure {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse("geo:${card.lat},${card.lon}?q=${card.lat},${card.lon}(${Uri.encode(card.name)})"))
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                )
                            }
                        }
                    })
                }
            }
        }
    }
}

@Composable
private fun PlaceCard(p: Place) {
    val c = MaterialTheme.colorScheme
    val tint = if (p.rta) RtaGreen else c.primary
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.size(52.dp).clip(RoundedCornerShape(18.dp)).background(tint.copy(alpha = 0.13f)), contentAlignment = Alignment.Center) {
            Icon(if (p.rta) Icons.Outlined.AcUnit else kindIcon(p.kinds.first()), null, tint = tint, modifier = Modifier.size(28.dp))
        }
        val labels = p.kinds.sortedBy { it.ordinal }.map { kindLabel(it) }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(p.name, style = MaterialTheme.typography.titleLarge, maxLines = 2)
            Text(
                distance(p.metres) + " · " + labels.joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant,
            )
            if (p.rta) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Tag(stringResource(R.string.rm_rta_rest), RtaGreen)
                if (p.summerOnly) Tag(stringResource(R.string.rm_summer_only), if (RtaRestAreas.isSummer()) RtaGreen else ShadeOrange)
            }
        }
    }
}

@Composable
private fun Tag(text: String, colour: Color) {
    Text(
        text, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold), color = colour,
        modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(colour.copy(alpha = 0.12f)).padding(horizontal = 8.dp, vertical = 3.dp),
    )
}

private fun distance(m: Int) = if (m < 1000) "$m m" else "%.1f km".format(m / 1000.0)

private fun dot(colour: Color, sizeDp: Int, density: Float) = GradientDrawable().apply {
    shape = GradientDrawable.OVAL
    setColor(colour.toArgb())
    setStroke((3 * density).toInt(), android.graphics.Color.WHITE)
    val px = (sizeDp * density).toInt()
    setSize(px, px)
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
