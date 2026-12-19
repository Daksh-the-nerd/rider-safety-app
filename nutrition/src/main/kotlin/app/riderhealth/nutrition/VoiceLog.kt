package app.riderhealth.nutrition

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import app.riderhealth.core.ui.BigButton
import app.riderhealth.core.ui.BigOutlinedButton
import app.riderhealth.data.FoodNames
import app.riderhealth.data.SpokenItem
import app.riderhealth.data.displayName
import app.riderhealth.engine.DrinkKind
import kotlin.math.roundToInt

/** Language tag for speech recognition, from the app language. */
fun speechTag(lang: String) = when (lang) { "hi" -> "hi-IN"; "ur" -> "ur-PK"; "ar" -> "ar-AE"; else -> "en-IN" }

/** Set by tests: what the "microphone" hears. */
object VoiceForTest { @Volatile var heard: String? = null }

/**
 * "Ravi, what did you eat?": listens in the app's language, then shows what it understood to check and add.
 * If the phone cannot listen (no speech service or no microphone permission), the rider can type instead.
 */
@Composable
fun VoiceLogScreen(vm: NutritionViewModel, name: String, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var heard by remember { mutableStateOf("") }
    var listening by remember { mutableStateOf(false) }
    var typing by remember { mutableStateOf(false) }
    var items by remember { mutableStateOf<List<SpokenItem>?>(null) }
    var recognizer by remember { mutableStateOf<SpeechRecognizer?>(null) }
    var round by remember { mutableStateOf(0) }

    fun finish(text: String) {
        listening = false
        heard = text
        items = vm.understand(text)
    }

    fun start() {
        items = null; heard = ""; typing = false
        VoiceForTest.heard?.let { listening = true; heard = it; return }
        if (!SpeechRecognizer.isRecognitionAvailable(context)) { typing = true; return }
        val r = recognizer ?: SpeechRecognizer.createSpeechRecognizer(context).also { recognizer = it }
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { listening = true }
            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() = Unit
            override fun onError(error: Int) { listening = false; if (heard.isBlank()) typing = true else finish(heard) }
            override fun onResults(results: Bundle?) {
                finish(results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull() ?: heard)
            }
            override fun onPartialResults(partial: Bundle?) {
                partial?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.let { if (it.isNotBlank()) heard = it }
            }
            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })
        r.startListening(
            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, speechTag(FoodNames.lang))
                .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1),
        )
    }

    val askMic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> if (ok) start() else typing = true }
    LaunchedEffect(round) {
        if (VoiceForTest.heard != null || ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) start()
        else runCatching { askMic.launch(Manifest.permission.RECORD_AUDIO) }.onFailure { typing = true }
    }
    DisposableEffect(Unit) { onDispose { recognizer?.destroy() } }

    val found = items
    if (found != null) {
        ConfirmItems(name, found, onAdd = { vm.logAll(it); onClose() }, onAgain = { round++ }, onClose = onClose, modifier = modifier)
        return
    }

    val c = MaterialTheme.colorScheme
    Column(modifier.fillMaxSize().background(c.background).padding(horizontal = 24.dp, vertical = 16.dp)) {
        BackCircle(onClose)
        Spacer(Modifier.height(20.dp))
        Text(stringResource(R.string.n4_what_eat, name), style = MaterialTheme.typography.displaySmall)
        if (typing) {
            Spacer(Modifier.height(24.dp))
            var text by remember { mutableStateOf("") }
            OutlinedTextField(
                text, { text = it }, placeholder = { Text(stringResource(R.string.n4_type_it)) }, shape = RoundedCornerShape(20.dp),
                textStyle = MaterialTheme.typography.titleLarge, modifier = Modifier.fillMaxWidth().semantics { contentDescription = "What did you eat" },
            )
            Spacer(Modifier.weight(1f))
            BigButton(stringResource(R.string.n4_done), onClick = { finish(text) }, enabled = text.isNotBlank())
            Spacer(Modifier.height(10.dp))
            BigOutlinedButton(stringResource(R.string.n4_say_again), onClick = { round++ })
            return@Column
        }
        Column(Modifier.weight(1f).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(28.dp, Alignment.CenterVertically)) {
            val pulse by rememberInfiniteTransition(label = "pulse").animateFloat(1f, 1.12f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "s")
            Box(Modifier.size(240.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.size(240.dp).scale(if (listening) pulse else 1f).clip(CircleShape).background(c.primary.copy(alpha = 0.10f)))
                Box(Modifier.size(180.dp).clip(CircleShape).background(c.primary.copy(alpha = 0.18f)))
                Box(Modifier.size(128.dp).clip(CircleShape).background(c.primary).clickable { if (!listening) round++ }, contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Mic, null, tint = Color.White, modifier = Modifier.size(60.dp))
                }
            }
            if (heard.isNotBlank()) Text("“$heard”", style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        }
        BigButton(stringResource(R.string.n4_done), onClick = { recognizer?.stopListening(); if (VoiceForTest.heard != null || heard.isNotBlank()) finish(heard) })
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
internal fun BackCircle(onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surface).clickable(onClick = onClick).semantics { contentDescription = "Back" },
        contentAlignment = Alignment.Center,
    ) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, null, modifier = Modifier.size(28.dp)) }
}

private fun step(p: Double, up: Boolean) = when {
    up -> if (p < 1.0) p + 0.5 else p + 1.0
    else -> if (p <= 1.0) maxOf(0.0, p - 0.5) else p - 1.0
}

private fun amount(p: Double) = when (p) { 0.5 -> "½"; 1.5 -> "1½"; else -> if (p % 1.0 == 0.0) p.toInt().toString() else p.toString() }

internal fun SpokenItem.kcal(): Double = food?.let { it.kcal * portions } ?: drink?.let { DrinkKind.valueOf(it).kcal * portions } ?: 0.0

/** "Ravi ate": each food with − and +, the total, Add all, Say again. */
@Composable
fun ConfirmItems(name: String, found: List<SpokenItem>, onAdd: (List<SpokenItem>) -> Unit, onAgain: () -> Unit, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val list = remember(found) { mutableStateListOf(*found.toTypedArray()) }
    val c = MaterialTheme.colorScheme
    Column(modifier.fillMaxSize().background(c.background).padding(horizontal = 24.dp, vertical = 16.dp)) {
        BackCircle(onClose)
        Spacer(Modifier.height(20.dp))
        if (list.isEmpty()) {
            Text(stringResource(R.string.n4_not_caught, name), style = MaterialTheme.typography.displaySmall)
            Spacer(Modifier.weight(1f))
            BigButton(stringResource(R.string.n4_say_again), onClick = onAgain)
            Spacer(Modifier.height(10.dp))
            BigOutlinedButton(stringResource(R.string.n4_search), onClick = onClose)
            Spacer(Modifier.height(16.dp))
            return@Column
        }
        Text(stringResource(R.string.n4_ate, name), style = MaterialTheme.typography.displaySmall)
        Spacer(Modifier.height(18.dp))
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            list.forEachIndexed { i, it ->
                val colour = it.drink?.let { d -> DrinkKind.valueOf(d).colour() } ?: Color(0xFFE8772E)
                val label = it.food?.displayName() ?: drinkLabel(DrinkKind.valueOf(it.drink!!)).substringBefore("\n")
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(c.surface).border(2.dp, c.outlineVariant, RoundedCornerShape(22.dp))
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(Modifier.size(width = 10.dp, height = 44.dp).clip(RoundedCornerShape(5.dp)).background(colour))
                    Column(Modifier.weight(1f)) {
                        Text(label, style = MaterialTheme.typography.titleMedium, maxLines = 2)
                        Text("${it.kcal().roundToInt()} kcal", style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                    }
                    RoundButton("−", "Less") { list[i] = it.copy(portions = step(it.portions, false)) }
                    Text(amount(it.portions), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center, modifier = Modifier.size(width = 34.dp, height = 30.dp))
                    RoundButton("+", "More") { list[i] = it.copy(portions = step(it.portions, true)) }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                Text(stringResource(R.string.n4_total), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                Text("${list.sumOf { it.kcal() }.roundToInt()} kcal", style = MaterialTheme.typography.titleLarge)
            }
        }
        BigButton(stringResource(R.string.n4_add_all), onClick = { onAdd(list.filter { it.portions > 0 }) }, enabled = list.any { it.portions > 0 })
        Spacer(Modifier.height(10.dp))
        BigOutlinedButton(stringResource(R.string.n4_say_again), onClick = onAgain)
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun RoundButton(text: String, description: String, onClick: () -> Unit) {
    Box(
        Modifier.size(42.dp).clip(CircleShape).border(2.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape).clickable(onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) { Text(text, style = MaterialTheme.typography.titleLarge) }
}
