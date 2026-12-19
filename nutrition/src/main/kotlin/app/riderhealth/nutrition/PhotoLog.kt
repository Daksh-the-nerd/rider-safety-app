package app.riderhealth.nutrition

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.riderhealth.core.ui.BigButton
import app.riderhealth.data.FoodEntity
import app.riderhealth.data.displayName
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.math.roundToInt

/** Set by tests: skip the camera and pretend the picture showed these things. */
object PhotoForTest { @Volatile var labels: List<String>? = null }

/**
 * What the phone sees in a photo (on the phone, no internet) → dishes it could be.
 * The phone's labels are general ("Rice", "Bread", "Pizza"), so these are only suggestions: the rider picks.
 */
object PhotoGuess {
    private val byLabel = listOf(
        listOf("rice", "risotto", "pilaf") to listOf("chicken_biryani", "chicken_mandi", "rice_plate", "chicken_machboos", "veg_biryani"),
        listOf("bread", "flatbread", "tortilla", "pita") to listOf("khubz", "roti", "naan", "paratha"),
        listOf("pizza") to listOf("pizza_cheese", "pizza_pepperoni"),
        listOf("burger", "hamburger", "sandwich", "bun", "fast food") to listOf("beef_burger", "chicken_burger", "zinger", "club_sandwich"),
        listOf("fries", "french fries", "chips") to listOf("fries"),
        listOf("egg", "omelette") to listOf("omelette", "boiled_egg", "egg_bhurji"),
        listOf("noodle", "pasta", "spaghetti", "ramen") to listOf("maggi", "cup_noodles"),
        listOf("cake", "dessert", "pastry", "sweet", "pie") to listOf("cake", "kunafa", "gulab_jamun"),
        listOf("cookie", "biscuit", "cracker") to listOf("biscuits"),
        listOf("fruit", "banana", "apple", "orange", "mango", "grape", "melon") to listOf("banana", "apple", "orange", "mango", "watermelon"),
        listOf("salad", "vegetable", "leaf") to listOf("fattoush", "tabbouleh", "mixed_veg"),
        listOf("soup", "curry", "stew", "sauce", "gravy") to listOf("dal", "chicken_curry", "mutton_curry"),
        listOf("meat", "chicken", "poultry", "kebab", "barbecue", "grill") to listOf("grilled_chicken", "chicken_tikka", "fried_chicken", "seekh_kebab"),
        listOf("fish", "seafood") to listOf("grilled_fish", "fish_curry"),
        listOf("wrap", "burrito") to listOf("chicken_shawarma", "falafel_wrap"),
        listOf("milk", "yogurt", "dairy") to listOf("dahi", "laban", "milk"),
    )

    fun foodIds(labels: List<String>): List<String> =
        labels.flatMap { l -> val x = l.lowercase(); byLabel.filter { (words, _) -> words.any { it in x } }.flatMap { it.second } }.distinct()

    suspend fun labels(bitmap: Bitmap): List<String> = suspendCancellableCoroutine { cont ->
        runCatching {
            ImageLabeling.getClient(ImageLabelerOptions.Builder().setConfidenceThreshold(0.5f).build())
                .process(InputImage.fromBitmap(bitmap, 0))
                .addOnSuccessListener { l -> cont.resume(l.sortedByDescending { it.confidence }.map { it.text }) }
                .addOnFailureListener { cont.resume(emptyList()) }
        }.onFailure { cont.resume(emptyList()) }
    }
}

/** "Ravi, what is this?": take a photo, pick the dish from suggestions, choose how much, add. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PhotoLogScreen(vm: NutritionViewModel, name: String, onSearch: () -> Unit, onClose: () -> Unit, modifier: Modifier = Modifier) {
    var photo by remember { mutableStateOf<Bitmap?>(null) }
    var labels by remember { mutableStateOf(PhotoForTest.labels) }
    var asked by remember { mutableStateOf(false) }
    val takePhoto = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bmp ->
        if (bmp == null) onClose() else photo = bmp
    }
    LaunchedEffect(Unit) {
        if (labels == null && !asked) { asked = true; runCatching { takePhoto.launch(null) }.onFailure { onClose() } }
    }
    LaunchedEffect(photo) { photo?.let { labels = PhotoGuess.labels(it) } }

    val usual by vm.usual.collectAsState()
    val popular by vm.popular.collectAsState()
    val all by vm.allFoods.collectAsState()
    val byId = remember(all) { all.associateBy { it.id } }
    val suggestions = remember(labels, usual, byId) {
        val guessed = PhotoGuess.foodIds(labels.orEmpty()).mapNotNull { byId[it] }
        (guessed + usual + popular).distinctBy { it.id }.take(5)
    }
    var picked by remember { mutableStateOf<FoodEntity?>(null) }
    var portions by remember { mutableDoubleStateOf(1.0) }
    val choice = picked ?: suggestions.firstOrNull()
    val c = MaterialTheme.colorScheme

    if (labels == null) {
        Box(modifier.fillMaxSize().background(c.background), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.PhotoCamera, null, tint = c.primary, modifier = Modifier.padding(24.dp))
        }
        return
    }
    Column(modifier.fillMaxSize().background(c.background).padding(horizontal = 24.dp, vertical = 16.dp)) {
        BackCircle(onClose)
        Spacer(Modifier.height(16.dp))
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Text(stringResource(R.string.n4_what_is, name), style = MaterialTheme.typography.displaySmall)
            Spacer(Modifier.height(14.dp))
            Box(
                Modifier.fillMaxWidth().height(190.dp).clip(RoundedCornerShape(26.dp)).background(c.surfaceVariant).clickable { takePhoto.launch(null) },
                contentAlignment = Alignment.Center,
            ) {
                photo?.let { Image(it.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
                    ?: Icon(Icons.Outlined.PhotoCamera, null, tint = c.onSurfaceVariant)
            }
            Spacer(Modifier.height(14.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                suggestions.forEach { f -> Choice(f.displayName(), f.id == choice?.id) { picked = f } }
                Choice(stringResource(R.string.n4_search), false, onSearch)
            }
            Spacer(Modifier.height(18.dp))
            Text(stringResource(R.string.n2_how_much), style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(0.5 to "½", 1.0 to "1", 1.5 to "1½", 2.0 to "2").forEach { (v, label) ->
                    val on = portions == v
                    Box(
                        Modifier.weight(1f).height(56.dp).clip(RoundedCornerShape(18.dp)).background(if (on) c.primaryContainer else c.surface)
                            .border(2.dp, if (on) c.primary else c.outlineVariant, RoundedCornerShape(18.dp)).clickable { portions = v },
                        contentAlignment = Alignment.Center,
                    ) { Text(label, style = MaterialTheme.typography.titleLarge) }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        BigButton(
            stringResource(R.string.n4_add_kcal, ((choice?.kcal ?: 0.0) * portions).roundToInt()),
            onClick = { choice?.let { vm.logFood(it, portions) }; onClose() }, enabled = choice != null,
        )
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun Choice(text: String, on: Boolean, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Box(
        Modifier.height(48.dp).clip(RoundedCornerShape(24.dp)).background(if (on) c.primaryContainer else c.surface)
            .border(2.dp, if (on) c.primary else c.outlineVariant, RoundedCornerShape(24.dp)).clickable(onClick = onClick).padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold), maxLines = 1) }
}
