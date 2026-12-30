package com.shortsguild.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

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
    var tab by remember { mutableIntStateOf(0) }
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
                1 -> SimpleScreen(Modifier.padding(padding), "Create a Short", "Start with a video, an idea or a script.", listOf("Import a video from your phone", "Write or generate a script", "Choose Hindi voiceover", "Add auto-timed subtitles", "Preview in vertical 9:16"))
                2 -> SimpleScreen(Modifier.padding(padding), "Your Library", "Your drafts and exports will live here.", listOf("Draft projects", "Exported Shorts", "Saved audio", "Reusable media"))
                3 -> SimpleScreen(Modifier.padding(padding), "Brand identity", "Save a consistent style for your channel.", listOf("Logo and watermark", "Fonts and colours", "Intro and outro", "Reusable templates"))
                else -> SimpleScreen(Modifier.padding(padding), "Publish planner", "Prepare and organize YouTube uploads.", listOf("Connect YouTube channel", "Set title and description", "Choose audience setting", "Select publish date and time", "Review upload status"))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeScreen(modifier: Modifier = Modifier, onCreate: () -> Unit) {
    LazyColumn(modifier.fillMaxSize().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item { Spacer(Modifier.height(4.dp)); Text("Your creator workspace", color = Muted) }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(24.dp)) {
                Column(Modifier.padding(20.dp)) {
                    Text("Your next Short starts here", fontSize = 25.sp, fontWeight = FontWeight.Bold, lineHeight = 31.sp)
                    Spacer(Modifier.height(8.dp))
                    Text("Turn an idea into a Hindi voiceover video with captions and your saved brand style.", color = Muted)
                    Spacer(Modifier.height(18.dp))
                    Button(onClick = onCreate, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Text("  Create a Short")
                    }
                }
            }
        }
        item { Text("Quick tools", fontSize = 18.sp, fontWeight = FontWeight.Bold) }
        item { ToolCard(Icons.Default.PlayCircle, "Video editor", "Import, arrange and preview vertical clips") }
        item { ToolCard(Icons.Default.Collections, "Hindi voice & captions", "Narration and synchronized subtitles") }
        item { ToolCard(Icons.Default.Palette, "Brand presets", "Reuse your channel logo, colours and style") }
        item { ToolCard(Icons.Default.CalendarMonth, "Publish planner", "Prepare titles and plan upload times") }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Creation workflow", fontWeight = FontWeight.Bold)
                    Step("01", "Script and hook")
                    Step("02", "Hindi voiceover")
                    Step("03", "Captions and visuals")
                    Step("04", "Preview and export")
                    Step("05", "Publish to YouTube")
                }
            }
        }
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
        Spacer(Modifier.weight(1f))
        Text("This module is part of the ShortsGuild build roadmap. Service integrations will be added in later development steps.", color = Muted, fontSize = 12.sp)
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
private fun Step(number: String, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(number, color = Violet, fontWeight = FontWeight.Bold)
        Text("   $label")
    }
}
