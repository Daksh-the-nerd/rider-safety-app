package app.riderhealth.ridermode

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

enum class PlaceKind { SHADE, WATER, REST }

/** A nearby place with shade, water or somewhere to rest. */
data class Place(
    val name: String, val lat: Double, val lon: Double, val kinds: Set<PlaceKind>, val metres: Int,
    /** One of RTA's rest areas for delivery riders. */
    val rta: Boolean = false,
    /** RTA's temporary rest areas open only 15 June to 15 September. */
    val summerOnly: Boolean = false,
)

/**
 * Nearby places from OpenStreetMap (Overpass). The map data has no "shade" label, so places that usually have
 * shade, water or a place to sit are used: petrol stations, mosques, malls, parks, shelters, shops, water fountains.
 */
object Places {
    private val kindsByTag = mapOf(
        "amenity=fuel" to setOf(PlaceKind.SHADE, PlaceKind.WATER),
        "shop=mall" to setOf(PlaceKind.SHADE, PlaceKind.WATER, PlaceKind.REST),
        "amenity=place_of_worship" to setOf(PlaceKind.SHADE, PlaceKind.WATER, PlaceKind.REST),
        "leisure=park" to setOf(PlaceKind.SHADE, PlaceKind.REST),
        "amenity=shelter" to setOf(PlaceKind.SHADE, PlaceKind.REST),
        "amenity=drinking_water" to setOf(PlaceKind.WATER),
        "shop=convenience" to setOf(PlaceKind.WATER),
        "shop=supermarket" to setOf(PlaceKind.WATER, PlaceKind.SHADE),
    )

    private val defaultNames = mapOf(
        "amenity=fuel" to "Petrol station", "shop=mall" to "Mall", "amenity=place_of_worship" to "Mosque",
        "leisure=park" to "Park", "amenity=shelter" to "Shelter", "amenity=drinking_water" to "Drinking water",
        "shop=convenience" to "Shop", "shop=supermarket" to "Supermarket",
    )

    /** Set by tests to skip the internet. */
    @Volatile var forTest: List<Place>? = null

    /** Places within [radiusM] metres, nearest first. Empty if there is no internet. */
    suspend fun near(lat: Double, lon: Double, radiusM: Int = 1500): List<Place> = forTest ?: withContext(Dispatchers.IO) {
        runCatching {
            val parts = kindsByTag.keys.joinToString("") { tag ->
                val (k, v) = tag.split('=')
                "nwr[\"$k\"=\"$v\"](around:$radiusM,$lat,$lon);"
            }
            val q = "[out:json][timeout:15];($parts);out center 60;"
            val url = URL("https://overpass-api.de/api/interpreter?data=" + URLEncoder.encode(q, "UTF-8"))
            val text = (url.openConnection() as HttpURLConnection).run {
                connectTimeout = 15_000; readTimeout = 20_000
                setRequestProperty("User-Agent", "RiderHealth/1.0")
                inputStream.bufferedReader().use { it.readText() }
            }
            parse(text, lat, lon)
        }.getOrDefault(emptyList())
    }

    fun parse(json: String, lat: Double, lon: Double): List<Place> {
        val els = JSONObject(json).getJSONArray("elements")
        return (0 until els.length()).mapNotNull { i ->
            val e = els.getJSONObject(i)
            val tags = e.optJSONObject("tags") ?: return@mapNotNull null
            val tag = kindsByTag.keys.firstOrNull { t -> val (k, v) = t.split('='); tags.optString(k) == v } ?: return@mapNotNull null
            val c = e.optJSONObject("center")
            val plat = c?.optDouble("lat") ?: e.optDouble("lat")
            val plon = c?.optDouble("lon") ?: e.optDouble("lon")
            if (plat.isNaN() || plon.isNaN()) return@mapNotNull null
            val name = tags.optString("name:en").ifBlank { tags.optString("name") }.ifBlank { defaultNames[tag].orEmpty() }
            Place(name, plat, plon, kindsByTag.getValue(tag), metres(lat, lon, plat, plon))
        }.sortedBy { it.metres }
    }

    fun metres(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Int {
        val r = 6_371_000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) + cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2) * sin(dLon / 2)
        return (r * 2 * atan2(sqrt(a), sqrt(1 - a))).roundToInt()
    }
}
