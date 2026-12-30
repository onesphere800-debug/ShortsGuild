package com.shortsguild.app

import android.content.Intent
import android.os.Bundle
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

private val Ink = Color(0xFF10131C)
private val Panel = Color(0xFF1B2030)
private val Violet = Color(0xFF9B8CFF)
private val Muted = Color(0xFFA7AEC2)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { ShortsGuildApp() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShortsGuildApp() {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val labels = listOf("Home", "Create", "Library", "Brand", "Publish")
    val icons = listOf(Icons.Default.Home, Icons.Default.Add, Icons.Default.Collections, Icons.Default.Palette, Icons.Default.CalendarMonth)

    MaterialTheme(colorScheme = darkColorScheme(primary = Violet, background = Ink, surface = Panel)) {
        Scaffold(
            containerColor = Ink,
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text("ShortsGuild", fontWeight = FontWeight.ExtraBold, fontSize = 21.sp)
                            Text("Create. Grow. Repeat.", color = Muted, fontSize = 11.sp)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Ink)
                )
            },
            bottomBar = {
                NavigationBar(containerColor = Panel) {
                    labels.forEachIndexed { index, label ->
                        NavigationBarItem(
                            selected = tab == index,
                            onClick = { tab = index },
                            icon = { Icon(icons[index], contentDescription = label) },
                            label = { Text(label, fontSize = 10.sp) }
                        )
                    }
                }
            }
        ) { padding ->
            when (tab) {
                0 -> HomeScreen(Modifier.padding(padding)) { tab = 1 }
                1 -> CreateScreen(Modifier.padding(padding))
                2 -> LibraryScreen(Modifier.padding(padding))
                3 -> SimpleScreen(Modifier.padding(padding), "Brand identity", "Reusable channel styling is coming in the next build.", listOf("Logo and watermark", "Fonts and colours", "Intro and outro", "Reusable templates"))
                else -> SimpleScreen(Modifier.padding(padding), "Publish planner", "YouTube connection and scheduled uploads will be added after OAuth setup.", listOf("Connect YouTube channel", "Set title and description", "Choose audience setting", "Select publish date and time", "Review upload status"))
            }
        }
    }
}

@Composable
private fun HomeScreen(modifier: Modifier = Modifier, onCreate: () -> Unit) {
    LazyColumn(modifier.fillMaxSize().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item { Spacer(Modifier.height(4.dp)); Text("Your creator workspace", color = Muted) }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(24.dp)) {
                Column(Modifier.padding(20.dp)) {
                    Text("Your next Short starts here", fontSize = 25.sp, fontWeight = FontWeight.Bold, lineHeight = 31.sp)
                    Spacer(Modifier.height(8.dp))
                    Text("Write your script, choose a video and listen to a Hindi voice preview.", color = Muted)
                    Spacer(Modifier.height(18.dp))
                    Button(onClick = onCreate, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Text("  Open Creator Studio")
                    }
                }
            }
        }
        item { Text("Creator tools", fontSize = 18.sp, fontWeight = FontWeight.Bold) }
        item { ToolCard(Icons.Default.PlayCircle, "Video import", "Choose a clip from your phone") }
        item { ToolCard(Icons.Default.PlayArrow, "Hindi voice preview", "Use the Hindi speech engine available on your device") }
        item { ToolCard(Icons.Default.Save, "Local drafts", "Save your script and selected video reference") }
        item { ToolCard(Icons.Default.Palette, "Brand presets", "Reusable channel styling is planned next") }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Build roadmap", fontWeight = FontWeight.Bold)
                    Step("01", "Script and video selection")
                    Step("02", "Hindi voiceover preview")
                    Step("03", "Timed captions and visual editor")
                    Step("04", "9:16 rendering and export")
                    Step("05", "YouTube publishing")
                }
            }
        }
    }
}

@Composable
private fun CreateScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("shortsguild_drafts", android.content.Context.MODE_PRIVATE) }
    var mode by rememberSaveable { mutableStateOf("script") }
    var script by rememberSaveable {
        mutableStateOf(prefs.getString("script", "") ?: "")
    }
    var imageUri by rememberSaveable { mutableStateOf(prefs.getString("image_uri", null)) }
    var scenePlan by rememberSaveable { mutableStateOf("") }
    var status by rememberSaveable { mutableStateOf("Choose a creation method to begin.") }
    var ttsReady by remember { mutableStateOf(false) }
    val speechController = remember { HindiSpeechController(context) { ready -> ttsReady = ready } }
    DisposableEffect(speechController) { onDispose { speechController.close() } }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            catch (_: SecurityException) { }
            imageUri = uri.toString()
            status = "Reference image selected. Save draft to keep it."
        }
    }

    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
        Text("AI Video Studio", fontSize = 25.sp, fontWeight = FontWeight.Bold)
        Text("Your main workflow: turn a script or a still image into a Short.", color = Muted)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = mode == "script", onClick = { mode = "script" }, label = { Text("Script to Video") })
            FilterChip(selected = mode == "image", onClick = { mode = "image" }, label = { Text("Image to Video") })
        }
        if (mode == "script") {
            Text("Your video script", fontWeight = FontWeight.SemiBold)
            OutlinedTextField(
                value = script, onValueChange = { script = it; scenePlan = "" },
                modifier = Modifier.fillMaxWidth(), minLines = 7, maxLines = 12,
                placeholder = { Text("Write the complete narration or story for your Short...") }
            )
            Text("ShortsGuild will turn this script into a sequence of visual scenes.", color = Muted, fontSize = 12.sp)
            Button(onClick = {
                val parts = script.split(Regex("(?<=[.!?।])\\s+|\\n+")).map { it.trim() }.filter { it.isNotBlank() }
                scenePlan = parts.mapIndexed { i, part -> "Scene ${i + 1}: $part" }.joinToString("\n\n")
                status = if (parts.isEmpty()) "Add a script first." else "Scene outline prepared. AI rendering requires a connected video-generation service."
            }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null)
                Text("  Prepare scene plan")
            }
            if (scenePlan.isNotBlank()) {
                Text("Scene breakdown", fontWeight = FontWeight.SemiBold)
                Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
                    Text(scenePlan, modifier = Modifier.padding(14.dp), color = Color.White)
                }
            }
            OutlinedButton(onClick = {
                if (script.isBlank()) status = "Write a script before voice preview."
                else if (!ttsReady) status = "Hindi speech engine is not ready. Check Hindi voice data in phone settings."
                else { speechController.speak(script); status = "Playing device Hindi voice preview." }
            }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.PlayArrow, contentDescription = null)
                Text("  Preview Hindi voice")
            }
        } else {
            Text("Upload one reference image", fontWeight = FontWeight.SemiBold)
            OutlinedButton(onClick = { imagePicker.launch(arrayOf("image/*")) }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Image, contentDescription = null)
                Text("  Choose image from phone")
            }
            Text(if (imageUri == null) "No image selected" else "Image selected: ${android.net.Uri.parse(imageUri).lastPathSegment ?: "Reference image"}", color = Muted, fontSize = 12.sp)
            Text("Describe the motion and scene you want the AI to create.", fontWeight = FontWeight.SemiBold)
            OutlinedTextField(
                value = script, onValueChange = { script = it },
                modifier = Modifier.fillMaxWidth(), minLines = 5, maxLines = 9,
                placeholder = { Text("Example: Slowly zoom in, wind moves the trees, cinematic sunrise...") }
            )
            Text("The image remains the visual reference for the generated clip.", color = Muted, fontSize = 12.sp)
        }
        OutlinedButton(onClick = {
            prefs.edit().putString("script", script).putString("image_uri", imageUri).putString("creation_mode", mode).apply()
            status = "Draft saved on this device."
        }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.Save, contentDescription = null)
            Text("  Save draft")
        }
        Text(status, color = Muted, fontSize = 12.sp)
        Text("AI video rendering is not connected yet. This build prepares the script/scene outline and image input; the next integration connects a video-generation API.", color = Muted, fontSize = 11.sp)
    }
}

@Composable
private fun LibraryScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("shortsguild_drafts", android.content.Context.MODE_PRIVATE) }
    var script by remember { mutableStateOf(prefs.getString("script", null)) }
    var imageUri by remember { mutableStateOf(prefs.getString("image_uri", null)) }
    var creationMode by remember { mutableStateOf(prefs.getString("creation_mode", "script") ?: "script") }
    LaunchedEffect(Unit) {
        script = prefs.getString("script", null)
        imageUri = prefs.getString("image_uri", null)
        creationMode = prefs.getString("creation_mode", "script") ?: "script"
    }
    Column(modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Your Library", fontSize = 25.sp, fontWeight = FontWeight.Bold)
        Text("Draft saved on this phone", color = Muted)
        if (script.isNullOrBlank() && imageUri.isNullOrBlank()) {
            EmptyState("No saved draft", "Create a Short and tap Save draft to see it here.")
        } else {
            Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Latest draft", fontWeight = FontWeight.Bold)
                    Text(if (creationMode == "image") "Image-to-video draft" else "Script-to-video draft", color = Violet, fontSize = 12.sp)
                    Text(script?.takeIf { it.isNotBlank() } ?: "No script saved", color = Muted, maxLines = 5)
                    Text(if (imageUri == null) "No reference image attached" else "Reference image saved", color = Violet, fontSize = 12.sp)
                }
            }
        }
        Text("Drafts are currently stored locally on this device, not synced to cloud storage.", color = Muted, fontSize = 12.sp)
    }
}

@Composable
private fun SimpleScreen(modifier: Modifier, title: String, subtitle: String, items: List<String>) {
    Column(modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(title, fontSize = 25.sp, fontWeight = FontWeight.Bold)
        Text(subtitle, color = Muted)
        items.forEachIndexed { index, item ->
            Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(16.dp)) {
                Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("%02d".format(index + 1), color = Violet, fontWeight = FontWeight.Bold)
                    Text(item, Modifier.padding(start = 14.dp), fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

@Composable
private fun ToolCard(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, detail: String) {
    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(18.dp)) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = Violet, modifier = Modifier.size(26.dp))
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                Text(title, fontWeight = FontWeight.SemiBold)
                Text(detail, color = Muted, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun EmptyState(title: String, detail: String) {
    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.fillMaxWidth().padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Default.Collections, contentDescription = null, tint = Violet, modifier = Modifier.size(32.dp))
            Spacer(Modifier.height(10.dp))
            Text(title, fontWeight = FontWeight.Bold)
            Text(detail, color = Muted, fontSize = 12.sp)
        }
    }
}

@Composable
private fun Step(number: String, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(number, color = Violet, fontWeight = FontWeight.Bold)
        Text("   $label")
    }
}

private class HindiSpeechController(
    context: android.content.Context,
    private val onReady: (Boolean) -> Unit
) {
    private lateinit var engine: TextToSpeech

    init {
        engine = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val languageStatus = engine.setLanguage(Locale("hi", "IN"))
                onReady(languageStatus >= TextToSpeech.LANG_AVAILABLE)
            } else {
                onReady(false)
            }
        }
    }

    fun speak(text: String) {
        if (::engine.isInitialized && text.isNotBlank()) {
            engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "shortsguild-preview")
        }
    }

    fun close() {
        if (::engine.isInitialized) {
            engine.stop()
            engine.shutdown()
        }
    }
}
