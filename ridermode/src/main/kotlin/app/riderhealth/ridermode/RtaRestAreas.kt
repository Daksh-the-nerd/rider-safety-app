package app.riderhealth.ridermode

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.LocalDate
import java.time.MonthDay

/**
 * Rest areas for delivery riders announced by Dubai's RTA.
 *
 * RTA names the sites in its press releases but publishes no coordinates. Sites with a known position are listed
 * here; the rest are looked up once by name in OpenStreetMap and remembered on the phone. The 40 permanent
 * air-conditioned rest areas are only named by district (Hessa Street, Al Barsha, Al Karama, ...), so they appear
 * only where OpenStreetMap has mapped them, until RTA shares the exact list.
 *
 * Source: RTA press release "23 Temporary Rest Areas to Protect Delivery Riders From Heat-Stress", 22 June 2026
 * (bus and metro stations, 15 June to 15 September).
 */
object RtaRestAreas {
    data class Site(val name: String, val summerOnly: Boolean, val lat: Double?, val lon: Double?, val osmName: String, val station: String)

    /** The 11 temporary sites RTA named (of 23). [osmName] is a pattern for finding the station in OpenStreetMap. */
    val SITES = listOf(
        Site("Gold Souq Bus Station", true, 25.2761, 55.3017, "Gold Souq", "bus"),
        Site("Al Satwa Bus Station", true, null, null, "Satwa", "bus"),
        Site("Al Jafiliya Bus Station", true, null, null, "Jafil?iya", "bus"),
        Site("Al Qusais Bus Station", true, null, null, "Qusais", "bus"),
        Site("Al Karama Bus Station", true, null, null, "Karama", "bus"),
        Site("Centrepoint Metro Station", true, 25.2300, 55.3914, "Centrepoint", "metro"),
        Site("Al Furjan Metro Station", true, null, null, "Furjan", "metro"),
        Site("DMCC Metro Station", true, null, null, "DMCC", "metro"),
        Site("BurJuman Metro Station", true, null, null, "BurJuman", "metro"),
        Site("Ibn Battuta Metro Station", true, 25.0468, 55.1175, "Ibn Battuta", "metro"),
        Site("e& Metro Station", true, null, null, "^e&|Etisalat", "metro"),
    )

    private val SUMMER_START = MonthDay.of(6, 15)
    private val SUMMER_END = MonthDay.of(9, 15)
    fun isSummer(day: LocalDate = LocalDate.now()) = MonthDay.from(day).let { it >= SUMMER_START && it <= SUMMER_END }

    /** Dubai, roughly. */
    private const val BBOX = "24.75,54.85,25.40,55.65"

    /** Set by tests to skip the internet. */
    @Volatile var forTest: List<Place>? = null

    /** RTA rest areas within [radiusM] of the rider, nearest first. */
    suspend fun near(context: Context, lat: Double, lon: Double, radiusM: Int = 10_000): List<Place> {
        forTest?.let { return it }
        val all = positions(context) + mapped(context)
        return all.map { it.copy(metres = Places.metres(lat, lon, it.lat, it.lon)) }.filter { it.metres <= radiusM }.sortedBy { it.metres }
    }

    private fun place(name: String, lat: Double, lon: Double, summerOnly: Boolean) =
        Place(name, lat, lon, setOf(PlaceKind.REST, PlaceKind.SHADE, PlaceKind.WATER), 0, rta = true, summerOnly = summerOnly)

    /** Every named site with a position: built in, remembered, or found now in OpenStreetMap. */
    private suspend fun positions(context: Context): List<Place> = withContext(Dispatchers.IO) {
        val prefs = context.getSharedPreferences("rta_rest_areas", Context.MODE_PRIVATE)
        val found = HashMap<String, Pair<Double, Double>>()
        prefs.getString("found", null)?.let { s ->
            runCatching { JSONObject(s).let { o -> o.keys().forEach { k -> val a = o.getJSONArray(k); found[k] = a.getDouble(0) to a.getDouble(1) } } }
        }
        val missing = SITES.filter { it.lat == null && it.name !in found }
        if (missing.isNotEmpty()) runCatching {
            val parts = missing.joinToString("") { s ->
                val filter = if (s.station == "metro") "[\"railway\"=\"station\"]" else "[\"amenity\"=\"bus_station\"]"
                "nwr$filter[\"name\"~\"${s.osmName}\",i]($BBOX);"
            }
            val els = overpass("[out:json][timeout:20];($parts);out center 80;")
            for (s in missing) {
                val re = Regex(s.osmName, RegexOption.IGNORE_CASE)
                val wantMetro = s.station == "metro"
                val hit = (0 until els.length()).map { els.getJSONObject(it) }.firstOrNull { e ->
                    val t = e.optJSONObject("tags") ?: return@firstOrNull false
                    val isMetro = t.optString("railway") == "station"
                    isMetro == wantMetro && (re.containsMatchIn(t.optString("name")) || re.containsMatchIn(t.optString("name:en")))
                } ?: continue
                val (plat, plon) = center(hit) ?: continue
                found[s.name] = plat to plon
            }
            prefs.edit().putString("found", JSONObject(found.mapValues { JSONArray(listOf(it.value.first, it.value.second)) }).toString()).apply()
        }
        SITES.mapNotNull { s ->
            val (plat, plon) = if (s.lat != null && s.lon != null) s.lat to s.lon else found[s.name] ?: return@mapNotNull null
            place(s.name, plat, plon, s.summerOnly)
        }
    }

    /** Rider rest areas that people have mapped in OpenStreetMap (some of RTA's 40 permanent ones). */
    private suspend fun mapped(context: Context): List<Place> = withContext(Dispatchers.IO) {
        val prefs = context.getSharedPreferences("rta_rest_areas", Context.MODE_PRIVATE)
        val day = 24 * 3600_000L
        val cached = prefs.getString("mapped", null)
        if (cached != null && System.currentTimeMillis() - prefs.getLong("mappedAt", 0) < 7 * day) return@withContext decode(cached)
        runCatching {
            val els = overpass(
                "[out:json][timeout:20];(nwr[\"name\"~\"(delivery|rider|riders).*(rest|shelter)|استراحة\",i]($BBOX);" +
                    "nwr[\"name:en\"~\"(delivery|rider).*(rest|shelter)\",i]($BBOX););out center 80;",
            )
            val list = (0 until els.length()).mapNotNull { i ->
                val e = els.getJSONObject(i)
                val t = e.optJSONObject("tags") ?: return@mapNotNull null
                val (plat, plon) = center(e) ?: return@mapNotNull null
                place(t.optString("name:en").ifBlank { t.optString("name") }.ifBlank { "Rider rest area" }, plat, plon, false)
            }
            prefs.edit().putString("mapped", encode(list)).putLong("mappedAt", System.currentTimeMillis()).apply()
            list
        }.getOrElse { cached?.let(::decode).orEmpty() }
    }

    private fun overpass(q: String): JSONArray {
        val url = URL("https://overpass-api.de/api/interpreter?data=" + URLEncoder.encode(q, "UTF-8"))
        val text = (url.openConnection() as HttpURLConnection).run {
            connectTimeout = 15_000; readTimeout = 25_000
            setRequestProperty("User-Agent", "RiderHealth/1.0")
            inputStream.bufferedReader().use { it.readText() }
        }
        return JSONObject(text).getJSONArray("elements")
    }

    private fun center(e: JSONObject): Pair<Double, Double>? {
        val c = e.optJSONObject("center")
        val lat = c?.optDouble("lat") ?: e.optDouble("lat")
        val lon = c?.optDouble("lon") ?: e.optDouble("lon")
        return if (lat.isNaN() || lon.isNaN()) null else lat to lon
    }

    private fun encode(l: List<Place>) = JSONArray(l.map { JSONArray(listOf(it.name, it.lat, it.lon)) }).toString()
    private fun decode(s: String) = runCatching {
        JSONArray(s).let { a -> (0 until a.length()).map { val x = a.getJSONArray(it); place(x.getString(0), x.getDouble(1), x.getDouble(2), false) } }
    }.getOrDefault(emptyList())
}
