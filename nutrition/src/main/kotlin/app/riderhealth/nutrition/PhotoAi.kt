package app.riderhealth.nutrition

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.util.Base64
import app.riderhealth.data.FoodEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL

/** What the online recogniser thinks the photo shows. */
data class PhotoAnswer(val foodId: String, val portions: Double, val sure: Boolean)

/**
 * Online food recognition through our own server (photo-server/ on Cloudflare), which asks Claude.
 * The Claude key lives only on the server. With no server address set, or no internet, this returns null
 * and the app falls back to the phone's own guess.
 */
object PhotoAi {
    /** Set when the app starts, from the build settings. */
    @Volatile var serverUrl: String = ""
    @Volatile var appToken: String = ""

    /** Set by tests: the answer to give without going online. */
    @Volatile var forTest: PhotoAnswer? = null

    val isOn: Boolean get() = forTest != null || serverUrl.startsWith("https://")

    suspend fun recognise(photo: Bitmap, foods: List<FoodEntity>): PhotoAnswer? {
        forTest?.let { return it }
        if (!isOn || foods.isEmpty()) return null
        return withTimeoutOrNull(25_000) {
            withContext(Dispatchers.IO) {
                runCatching {
                    val body = JSONObject()
                        .put("image", jpegBase64(photo))
                        .put("foods", JSONArray(foods.map { JSONArray(listOf(it.id, it.name, it.portion)) }))
                        .toString()
                    val c = URL(serverUrl).openConnection() as HttpURLConnection
                    c.requestMethod = "POST"
                    c.connectTimeout = 10_000; c.readTimeout = 20_000
                    c.doOutput = true
                    c.setRequestProperty("content-type", "application/json")
                    c.setRequestProperty("x-app-token", appToken)
                    c.outputStream.use { it.write(body.toByteArray()) }
                    if (c.responseCode != 200) return@runCatching null
                    val a = JSONObject(c.inputStream.bufferedReader().use { it.readText() })
                    val id = a.optString("foodId").takeIf { !a.isNull("foodId") && it.isNotBlank() } ?: return@runCatching null
                    PhotoAnswer(id, a.optDouble("portions", 1.0), a.optBoolean("sure", false))
                }.getOrNull()
            }
        }
    }

    /** Shrinks the photo to at most 1024 px on its long side (enough to see the food, cheap to send). */
    private fun jpegBase64(photo: Bitmap): String {
        val scale = minOf(1f, 1024f / maxOf(photo.width, photo.height))
        val small = if (scale < 1f) Bitmap.createScaledBitmap(photo, (photo.width * scale).toInt(), (photo.height * scale).toInt(), true) else photo
        val out = ByteArrayOutputStream()
        small.compress(Bitmap.CompressFormat.JPEG, 80, out)
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }

    /** Reads a full-size camera photo, the right way up. */
    fun load(context: Context, uri: Uri): Bitmap? = runCatching {
        if (Build.VERSION.SDK_INT >= 28) {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { d, info, _ ->
                val long = maxOf(info.size.width, info.size.height)
                if (long > 1600) d.setTargetSampleSize(long / 1600)
                d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        } else {
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = 2 }) }
        }
    }.getOrNull()
}
