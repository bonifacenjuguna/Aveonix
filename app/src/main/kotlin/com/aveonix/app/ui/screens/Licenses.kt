package com.aveonix.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.aveonix.app.ui.icons.Glyphs

private class Credit(val name: String, val use: String, val owner: String, val licence: String)

private val credits = listOf(
    Credit("Jetpack Compose and AndroidX", "Screens and app foundations", "The Android Open Source Project", "Apache-2.0"),
    Credit("Kotlin and coroutines", "The language and background work", "JetBrains s.r.o. and contributors", "Apache-2.0"),
    Credit("AndroidX Media3", "Video editor preview and export", "The Android Open Source Project", "Apache-2.0"),
    Credit("PdfBox-Android", "PDF handling. Includes Apache PDFBox, FontBox, Adobe CMaps and Liberation fonts (SIL OFL 1.1)", "Tom Roush, The Apache Software Foundation", "Apache-2.0"),
    Credit("Bouncy Castle", "Cryptography used by PdfBox-Android", "Copyright (c) 2000-2023 The Legion of the Bouncy Castle Inc.", "MIT"),
    Credit("commonmark-java", "Markdown", "Copyright (c) 2015, Atlassian Pty Ltd", "BSD-2"),
    Credit("Lucide", "Icons", "Copyright (c) Lucide Contributors", "ISC"),
    Credit("Feather", "Icons that Lucide grew from", "Copyright (c) 2013-2022 Cole Bemis", "MIT"),
) + if (Mp3.ready) listOf(Credit("LAME 3.100", "MP3 encoding, as a separate library. Source: lame.sourceforge.io", "The LAME Project", "LGPL-2")) else emptyList()

@Composable
internal fun Licenses(close: () -> Unit) {
    val context = LocalContext.current
    var shown by remember { mutableStateOf("") }
    Dialog(close, DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            LazyColumn(Modifier.safeDrawingPadding(), contentPadding = PaddingValues(bottom = 40.dp)) {
                item {
                    com.aveonix.app.ui.WordButton(close, Glyphs.Back, "Back")
                    Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                        Text("Open source", style = MaterialTheme.typography.headlineLarge)
                        Text("Aveonix stands on the work of these people. Thank you.", color = MaterialTheme.colorScheme.primary)
                    }
                }
                listOf(
                    "App foundations" to listOf("Jetpack Compose and AndroidX", "Kotlin and coroutines"),
                    "Video" to listOf("AndroidX Media3"),
                    "Documents" to listOf("PdfBox-Android", "Bouncy Castle", "commonmark-java"),
                    "Icons" to listOf("Lucide", "Feather"),
                    "Sound" to listOf("LAME 3.100"),
                ).forEach { (group, names) ->
                    val members = credits.filter { it.name in names }
                    if (members.isNotEmpty()) item {
                        Text(group, Modifier.padding(start = 20.dp, top = 18.dp, bottom = 4.dp), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleSmall)
                        HorizontalDivider(Modifier.padding(horizontal = 20.dp))
                    }
                    items(members, key = { it.name }) { c ->
                    val open = shown == c.name
                    Column(Modifier.clickable { shown = if (open) "" else c.name }.padding(horizontal = 20.dp, vertical = 10.dp)) {
                        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
                            Box(Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer), Alignment.Center) {
                                Icon(when (group) { "Documents" -> Glyphs.Document; "Icons" -> Glyphs.Brush; "Sound" -> Glyphs.Audio; "Video" -> Glyphs.Video; else -> Glyphs.Grid }, null, Modifier.size(20.dp))
                            }
                            Column(Modifier.weight(1f)) {
                                Text(c.name, style = MaterialTheme.typography.titleMedium)
                                Text(c.use, style = MaterialTheme.typography.bodySmall)
                                Text(if (open) "Hide licence" else "Read ${c.licence} licence", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
                            }
                            Icon(Glyphs.Chevron, null, Modifier.rotate(if (open) -90f else 90f))
                        }
                        AnimatedVisibility(open) {
                            val text = remember { context.assets.open("licenses/${c.licence}.txt").bufferedReader().use { it.readText() } }
                            Text("${c.owner}\n\n$text", Modifier.padding(top = 12.dp), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    }
                }
            }
        }
    }
}
