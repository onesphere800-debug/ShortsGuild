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
import java.util.concurrent.Executors
import android.net.Uri

private val Ink = Color(0xFF10131C)
private val Panel = Color(0xFF1B2030)
private val Violet = Color(0xFF9B8CFF)
private val Muted = Color(0xFFA7AEC2)

private val ShortsGuildBackgroundExecutor = Executors.newSingleThreadExecutor()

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
                3 -> BrandScreen(Modifier.padding(padding))
                else -> PublishReviewScreen(Modifier.padding(padding))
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
        item { ToolCard(Icons.Default.Palette, "Brand presets", "Save and reuse your channel style across Shorts") }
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
    var exporting by remember { mutableStateOf(false) }
    var exportedUri by rememberSaveable { mutableStateOf<String?>(null) }
    var brandList by remember { mutableStateOf(BrandPresetStore.all(context)) }
    var selectedBrandName by rememberSaveable { mutableStateOf(prefs.getString("selected_brand", "") ?: "") }
    var activeProjectId by rememberSaveable { mutableStateOf(prefs.getString("active_project_id", null)) }
    val selectedBrand = brandList.firstOrNull { it.name == selectedBrandName }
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
        Text("Create a Short, then reuse a saved brand identity on every future video.", color = Muted)
        if (brandList.isNotEmpty()) {
            var brandMenu by remember { mutableStateOf(false) }
            Text("Apply saved brand", fontWeight = FontWeight.SemiBold)
            Box {
                OutlinedButton(onClick = { brandMenu = true }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (selectedBrand == null) "No brand selected" else selectedBrand.name)
                }
                DropdownMenu(expanded = brandMenu, onDismissRequest = { brandMenu = false }) {
                    DropdownMenuItem(text = { Text("No brand") }, onClick = { selectedBrandName = ""; prefs.edit().remove("selected_brand").apply(); brandMenu = false })
                    brandList.forEach { preset -> DropdownMenuItem(text = { Text(preset.name) }, onClick = { selectedBrandName = preset.name; prefs.edit().putString("selected_brand", preset.name).apply(); brandMenu = false }) }
                }
            }
            Text("The selected brand will be applied to exported scenes.", color = Muted, fontSize = 11.sp)
        }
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
            Button(
                enabled = !exporting && script.isNotBlank(),
                onClick = {
                    prefs.edit().putString("script", script).putString("creation_mode", "script").apply()
                    exporting = true
                    exportedUri = null
                    status = "Rendering your MP4 on this phone. Please keep ShortsGuild open."
                    ShortsGuildBackgroundExecutor.execute {
                        try {
                            val result = HindiVoiceoverExporter.render(context.applicationContext, script, selectedBrand)
                            android.os.Handler(android.os.Looper.getMainLooper()).post {
                                exporting = false
                                exportedUri = result
                                status = "MP4 with Hindi voiceover exported to Movies/ShortsGuild."
                            }
                        } catch (error: Throwable) {
                            android.os.Handler(android.os.Looper.getMainLooper()).post {
                                exporting = false
                                status = "Export failed: ${error.message ?: "This phone's video encoder may not support this format."}"
                            }
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.PlayCircle, contentDescription = null)
                Text(if (exporting) "  Rendering video + Hindi voice…" else "  Export MP4 with Hindi voiceover")
            }
            exportedUri?.let { savedUri ->
                OutlinedButton(onClick = {
                    val view = Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(Uri.parse(savedUri), "video/mp4")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(view, "Preview exported Short"))
                }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null)
                    Text("  Preview exported video")
                }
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
            activeProjectId = null
            script = ""
            imageUri = null
            mode = "script"
            scenePlan = ""
            exportedUri = null
            prefs.edit()
                .remove("active_project_id")
                .putString("script", "")
                .remove("image_uri")
                .putString("creation_mode", "script")
                .apply()
            status = "New project started. Your saved projects remain unchanged."
        }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.Add, contentDescription = null)
            Text("  New project")
        }
        OutlinedButton(onClick = {
            prefs.edit()
                .putString("script", script)
                .putString("image_uri", imageUri)
                .putString("creation_mode", mode)
                .putString("selected_brand", selectedBrandName)
                .apply()
            val projectTitle = suggestTitle(script).ifBlank { "Untitled Short" }
            val projectId = activeProjectId ?: java.util.UUID.randomUUID().toString()
            ProjectDraftStore.save(
                context,
                ProjectDraft(
                    id = projectId,
                    title = projectTitle,
                    script = script,
                    imageUri = imageUri,
                    mode = mode,
                    brandName = selectedBrandName,
                    updatedAt = System.currentTimeMillis()
                )
            )
            activeProjectId = projectId
            prefs.edit().putString("active_project_id", projectId).apply()
            status = "Project saved to your Library on this device."
        }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.Save, contentDescription = null)
            Text("  Save project to Library")
        }
        Text(status, color = Muted, fontSize = 12.sp)
        Text("Export creates a 9:16 scene-card MP4 with timed captions and Hindi narration. If selected, your saved brand colours, name and tagline are reused. This is not generative AI footage.", color = Muted, fontSize = 11.sp)
    }
}

@Composable
private fun BrandScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var presets by remember { mutableStateOf(BrandPresetStore.all(context)) }
    var name by rememberSaveable { mutableStateOf("") }
    var tagline by rememberSaveable { mutableStateOf("Create. Grow. Repeat.") }
    var palette by rememberSaveable { mutableStateOf(BrandPresetStore.palettes.first()) }
    var status by remember { mutableStateOf("Save a style once, then reuse it for every new Short.") }
    var importedBackgrounds by remember { mutableStateOf<List<Int>?>(null) }
    var importedAccent by remember { mutableStateOf<Int?>(null) }
    val videoStylePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            status = "Sampling colours from the selected video…"
            ShortsGuildBackgroundExecutor.execute {
                try {
                    val sampled = BrandVideoStyleExtractor.extract(context.applicationContext, uri)
                    android.os.Handler(android.os.Looper.getMainLooper()).post {
                        importedBackgrounds = sampled.first
                        importedAccent = sampled.second
                        palette = "Imported video colours"
                        status = "Video colours sampled. Review the preview, then save this brand project."
                    }
                } catch (error: Throwable) {
                    android.os.Handler(android.os.Looper.getMainLooper()).post {
                        status = "Could not sample this video: ${error.message ?: "Unsupported video format."}"
                    }
                }
            }
        }
    }

    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
        Text("Your Brand Projects", fontSize = 25.sp, fontWeight = FontWeight.Bold)
        Text("Turn a video look you love into a reusable brand preset.", color = Muted)
        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Brand / project name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(value = tagline, onValueChange = { tagline = it }, label = { Text("Tagline / footer text") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        Text("Visual style", fontWeight = FontWeight.SemiBold)
        BrandPresetStore.palettes.forEach { option ->
            val (_, accent) = BrandPresetStore.colors(option)
            Card(
                onClick = { palette = option; importedBackgrounds = null; importedAccent = null },
                colors = CardDefaults.cardColors(containerColor = if (palette == option) Panel else Ink),
                border = if (palette == option) androidx.compose.foundation.BorderStroke(1.dp, Violet) else null
            ) {
                Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(34.dp).padding(2.dp), contentAlignment = Alignment.Center) {
                        androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) { drawCircle(Color(accent)) }
                    }
                    Text(option, Modifier.weight(1f).padding(start = 12.dp), fontWeight = FontWeight.Medium)
                    if (palette == option) Icon(Icons.Default.Save, contentDescription = "Selected", tint = Violet)
                }
            }
        }
        OutlinedButton(
            onClick = { videoStylePicker.launch(arrayOf("video/*")) },
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Default.Collections, contentDescription = null)
            Text("  Import a video and sample its colours")
        }
        Text(
            if (importedBackgrounds != null) "Imported video colour palette selected"
            else "You can also import a finished Short to sample its colour palette.",
            color = Muted,
            fontSize = 11.sp
        )
        val (defaultPreviewBackgrounds, defaultPreviewAccent) = BrandPresetStore.colors(palette)
        val previewBackgrounds = importedBackgrounds?.toIntArray() ?: defaultPreviewBackgrounds
        val previewAccent = importedAccent ?: defaultPreviewAccent
        Card(
            colors = CardDefaults.cardColors(containerColor = Color(previewBackgrounds[0])),
            shape = RoundedCornerShape(22.dp)
        ) {
            Column(
                Modifier.fillMaxWidth().padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    (name.ifBlank { "YOUR BRAND" }).uppercase().take(24),
                    color = Color(previewAccent),
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 13.sp
                )
                Text("A NEW SHORT STARTS HERE", color = Color.White.copy(alpha = 0.72f), fontSize = 10.sp)
                Text(
                    "Your story.\nYour style.",
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 27.sp,
                    lineHeight = 32.sp
                )
                Text(
                    tagline.ifBlank { "Create. Grow. Repeat." },
                    color = Color.White.copy(alpha = 0.78f),
                    fontSize = 12.sp
                )
                Box(Modifier.fillMaxWidth().height(4.dp)) {
                    androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                        drawRoundRect(Color(previewAccent), cornerRadius = androidx.compose.ui.geometry.CornerRadius(8f, 8f))
                    }
                }
            }
        }
        Text("Preview updates as you change the name, tagline or palette.", color = Muted, fontSize = 11.sp)
        Button(onClick = {
            if (name.isBlank()) status = "Enter a brand name first."
            else {
                BrandPresetStore.save(
                    context,
                    BrandPreset(
                        name.trim(),
                        palette,
                        tagline.trim().ifBlank { "Create. Grow. Repeat." },
                        importedBackgrounds,
                        importedAccent
                    )
                )
                presets = BrandPresetStore.all(context)
                status = "Brand project saved. Select it in Creator Studio for future exports."
                name = ""
                importedBackgrounds = null
                importedAccent = null
                palette = BrandPresetStore.palettes.first()
            }
        }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.Save, contentDescription = null)
            Text("  Save brand project")
        }
        Text(status, color = Muted, fontSize = 12.sp)
        Text("Saved brand projects", fontWeight = FontWeight.Bold)
        if (presets.isEmpty()) EmptyState("No brand projects yet", "Create a name, choose a style and save your first brand.")
        presets.forEach { preset ->
            val (_, accent) = BrandPresetStore.colors(preset)
            Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(preset.name, Modifier.weight(1f), fontWeight = FontWeight.Bold)
                        Text(preset.palette, color = Color(accent), fontSize = 11.sp)
                    }
                    Text(preset.tagline, color = Muted, fontSize = 12.sp)
                    TextButton(onClick = {
                        BrandPresetStore.delete(context, preset.name)
                        presets = BrandPresetStore.all(context)
                        if (context.getSharedPreferences("shortsguild_drafts", android.content.Context.MODE_PRIVATE).getString("selected_brand", "") == preset.name) {
                            context.getSharedPreferences("shortsguild_drafts", android.content.Context.MODE_PRIVATE).edit().remove("selected_brand").apply()
                        }
                        status = "Brand project deleted."
                    }) { Text("Delete brand") }
                }
            }
        }
        Text("Imported videos are analysed on this phone for sample colours only. Fonts, layouts, animation and logo are not automatically copied. Presets stay on this device.", color = Muted, fontSize = 11.sp)
    }
}

@Composable
private fun LibraryScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("shortsguild_drafts", android.content.Context.MODE_PRIVATE) }
    var projects by remember { mutableStateOf(ProjectDraftStore.all(context)) }

    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Your Library", fontSize = 25.sp, fontWeight = FontWeight.Bold)
        Text("Saved projects on this phone", color = Muted)
        if (projects.isEmpty()) {
            EmptyState("No saved projects", "Create a Short and tap Save project to Library.")
        } else {
            projects.forEach { project ->
                Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(project.title, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        Text(if (project.mode == "image") "Image-to-video project" else "Script-to-video project", color = Violet, fontSize = 12.sp)
                        Text(project.script.ifBlank { "No script or motion prompt saved." }, color = Muted, maxLines = 4)
                        Text(
                            if (project.imageUri.isNullOrBlank()) "No reference image" else "Reference image attached",
                            color = Muted,
                            fontSize = 11.sp
                        )
                        if (project.brandName.isNotBlank()) Text("Brand: ${project.brandName}", color = Violet, fontSize = 11.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = {
                                prefs.edit()
                                    .putString("script", project.script)
                                    .putString("image_uri", project.imageUri)
                                    .putString("creation_mode", project.mode)
                                    .putString("selected_brand", project.brandName)
                                    .putString("active_project_id", project.id)
                                    .apply()
                                android.widget.Toast.makeText(context, "Project loaded. Open the Create tab to continue.", android.widget.Toast.LENGTH_LONG).show()
                            }) { Text("Load project") }
                            TextButton(onClick = {
                                ProjectDraftStore.delete(context, project.id)
                                if (prefs.getString("active_project_id", null) == project.id) {
                                    prefs.edit().remove("active_project_id").apply()
                                }
                                projects = ProjectDraftStore.all(context)
                            }) { Text("Delete") }
                        }
                    }
                }
            }
        }
        Text("Projects are stored locally on this device. They are not synced or backed up to cloud storage.", color = Muted, fontSize = 12.sp)
    }
}

@Composable
private fun PublishReviewScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val activity = context as? ComponentActivity
    val prefs = remember { context.getSharedPreferences("shortsguild_drafts", android.content.Context.MODE_PRIVATE) }
    val savedScript = prefs.getString("script", "") ?: ""
    var title by rememberSaveable { mutableStateOf(suggestTitle(savedScript).take(100)) }
    var description by rememberSaveable { mutableStateOf(suggestDescription(savedScript)) }
    var hashtags by rememberSaveable { mutableStateOf(suggestHashtags(savedScript)) }
    var videoUri by rememberSaveable { mutableStateOf<String?>(null) }
    var accessToken by remember { mutableStateOf<String?>(null) }
    var approved by rememberSaveable { mutableStateOf(false) }
    var madeForKids by rememberSaveable { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var status by rememberSaveable { mutableStateOf("Choose an exported MP4, connect YouTube, review the details and approve this exact private upload.") }
    val executor = remember { Executors.newSingleThreadExecutor() }

    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            catch (_: SecurityException) { }
            videoUri = uri.toString()
            approved = false
            status = "Video selected. Review the metadata and approve before upload."
        }
    }
    val authorizationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        try {
            val authResult = com.google.android.gms.auth.api.identity.Identity.getAuthorizationClient(context)
                .getAuthorizationResultFromIntent(result.data)
            accessToken = authResult.accessToken
            status = if (accessToken.isNullOrBlank()) "Google authorization returned no access token." else "YouTube access granted for this session."
        } catch (error: Exception) {
            status = "Authorization was not completed: ${error.message ?: "Please try again."}"
        }
    }

    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Publish preview", fontSize = 25.sp, fontWeight = FontWeight.Bold)
        Text("YouTube connection • Private test upload", color = Muted)
        Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(20.dp)) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("VIDEO TO UPLOAD", color = Violet, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text(videoUri?.let { Uri.parse(it).lastPathSegment ?: "Selected MP4" } ?: "No video selected", color = Color.White)
                OutlinedButton(onClick = { videoPicker.launch(arrayOf("video/mp4", "video/*")) }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Collections, contentDescription = null)
                    Text("  Choose exported MP4")
                }
            }
        }
        OutlinedTextField(value = title, onValueChange = { title = it.take(100); approved = false }, label = { Text("Video title (max 100)") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = description, onValueChange = { description = it; approved = false }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth(), minLines = 3)
        OutlinedTextField(value = hashtags, onValueChange = { hashtags = it; approved = false }, label = { Text("Hashtags") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = madeForKids, onCheckedChange = { madeForKids = it; approved = false })
            Text("This video is made for kids", fontSize = 13.sp)
        }
        Text("Choose the audience declaration accurately for this specific video.", color = Muted, fontSize = 11.sp)
        OutlinedButton(
            enabled = !busy && activity != null,
            onClick = {
                val request = com.google.android.gms.auth.api.identity.AuthorizationRequest.builder()
                    .setRequestedScopes(listOf(com.google.android.gms.common.api.Scope("https://www.googleapis.com/auth/youtube.upload")))
                    .build()
                com.google.android.gms.auth.api.identity.Identity.getAuthorizationClient(context)
                    .authorize(request)
                    .addOnSuccessListener { auth ->
                        if (auth.hasResolution()) {
                            val pendingIntent = auth.pendingIntent
                            if (pendingIntent != null) {
                                authorizationLauncher.launch(
                                    androidx.activity.result.IntentSenderRequest.Builder(pendingIntent).build()
                                )
                            } else status = "Google authorization needs another attempt."
                        } else {
                            accessToken = auth.accessToken
                            status = "YouTube access granted for this session."
                        }
                    }
                    .addOnFailureListener { error -> status = "Could not start Google authorization: ${error.message}" }
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (accessToken.isNullOrBlank()) "Connect Google / YouTube" else "YouTube connected for this session") }

        Button(
            enabled = !busy && !approved && title.isNotBlank() && videoUri != null && accessToken != null,
            onClick = {
                if (title.isBlank() || videoUri == null) status = "Choose a video and enter a title first."
                else {
                    approved = true
                    prefs.edit().putString("publish_title", title).putString("publish_description", description)
                        .putString("publish_hashtags", hashtags).putBoolean("publish_made_for_kids", madeForKids)
                        .putBoolean("publish_approved", true).apply()
                    status = "This exact video and metadata are approved for a PRIVATE upload. Press the upload button to proceed."
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Approve this exact video") }

        if (approved) {
            Text("Approved for PRIVATE upload", color = Violet, fontWeight = FontWeight.Bold)
            Button(
                enabled = !busy && accessToken != null && videoUri != null,
                onClick = {
                    val token = accessToken
                    val selectedUri = videoUri?.let(Uri::parse)
                    if (token == null || selectedUri == null) status = "Reconnect YouTube and select the video again."
                    else {
                        busy = true
                        status = "Uploading privately to YouTube. Keep the app open and maintain your internet connection."
                        val finalTitle = title
                        val finalDescription = (description + "\n\n" + hashtags).trim()
                        val audience = madeForKids
                        executor.execute {
                            try {
                                val videoId = YouTubeUploadClient.uploadPrivate(
                                    context.applicationContext, token, selectedUri, finalTitle, finalDescription, audience
                                )
                                android.os.Handler(android.os.Looper.getMainLooper()).post {
                                    busy = false
                                    status = "Private upload complete. Video ID: $videoId\nhttps://youtu.be/$videoId"
                                    prefs.edit().putString("last_youtube_video_id", videoId).apply()
                                }
                            } catch (error: Throwable) {
                                android.os.Handler(android.os.Looper.getMainLooper()).post {
                                    busy = false
                                    status = "Upload failed: ${error.message ?: "Unknown error"}. No public publishing was attempted."
                                }
                            }
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text(if (busy) "Uploading…" else "Upload approved video as PRIVATE") }
        }
        OutlinedButton(onClick = {
            accessToken = null
            approved = false
            status = "Session authorization cleared from this screen. Reconnect when needed."
        }, modifier = Modifier.fillMaxWidth(), enabled = !busy) { Text("Disconnect this session") }
        Text(status, color = Muted, fontSize = 12.sp)
        Text("ShortsGuild uploads as PRIVATE only. It does not make videos public or schedule them automatically. Review the private video in YouTube Studio before deciding what to do next.", color = Muted, fontSize = 11.sp)
        Text("OAuth access tokens are kept in memory and are not saved in project files.", color = Muted, fontSize = 11.sp)
    }
}

private fun suggestTitle(script: String): String {
    val clean = script.replace(Regex("\\s+"), " ").trim()
    if (clean.isBlank()) return ""
    val firstSentence = clean.split(Regex("[.!?।]")).firstOrNull()?.trim().orEmpty()
    return (if (firstSentence.isBlank()) clean else firstSentence).take(65)
        .let { if (it.isBlank()) "" else "$it | #Shorts" }
}

private fun suggestDescription(script: String): String {
    val clean = script.replace(Regex("\\s+"), " ").trim()
    return if (clean.isBlank()) "" else clean.take(350) + if (clean.length > 350) "…" else ""
}

private fun suggestHashtags(script: String): String {
    val words = Regex("[\\p{L}]{4,}").findAll(script.lowercase())
        .map { it.value }.distinct().take(4).toList()
    return (words.map { "#$it" } + listOf("#Shorts", "#YouTubeShorts")).distinct().joinToString(" ")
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
