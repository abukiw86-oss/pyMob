package com.example.pyMob.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.pyMob.ui.theme.Amber
import com.example.pyMob.ui.theme.BlueprintBackground
import com.example.pyMob.ui.theme.BlueprintLine
import com.example.pyMob.ui.theme.BlueprintSurfaceRaised
import com.example.pyMob.ui.theme.Ink
import com.example.pyMob.ui.theme.InkFaint
import com.example.pyMob.ui.theme.InkMuted
import com.example.pyMob.ui.theme.InkSecondary
import com.example.pyMob.ui.theme.Mint
import com.example.pyMob.ui.theme.MintDim
import com.example.pyMob.ui.theme.PlexMono
import com.example.pyMob.ui.theme.PlexSans
import kotlinx.coroutines.delay

@Composable
fun WorldLibraryDialog(
    worlds: List<String>,
    existingWorlds: Set<String>,
    onDismissRequest: () -> Unit,
    onCopyWorld: (String) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var copied by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(copied) {
        if (copied != null) {
            delay(1500)
            copied = null
        }
    }
    val filtered = remember(worlds, query) {
        val needle = query.trim()
        if (needle.isEmpty()) {
            worlds
        } else {
            worlds.filter { it.contains(needle, ignoreCase = true) }
        }
    }

    PyMobDialogCard(onDismissRequest = onDismissRequest, maxWidth = 560.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(MintDim),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Public, contentDescription = null, tint = Mint, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = "World library",
                    color = Ink,
                    fontFamily = PlexSans,
                    fontSize = 19.sp,
                )
                Text(
                    text = "${worlds.size} BUNDLED .WLD WORLDS",
                    color = InkFaint,
                    fontFamily = PlexMono,
                    fontSize = 8.sp,
                    letterSpacing = 0.9.sp,
                )
            }
            IconButton(onClick = onDismissRequest, modifier = Modifier.size(32.dp)) {
                Icon(
                    Icons.Filled.Close,
                    contentDescription = "Close",
                    tint = InkMuted,
                    modifier = Modifier.size(17.dp),
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search worlds", color = InkFaint, fontSize = 12.sp) },
            leadingIcon = {
                Icon(Icons.Filled.Search, contentDescription = null, tint = InkMuted, modifier = Modifier.size(18.dp))
            },
            singleLine = true,
            colors = promptFieldColors(),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(10.dp))

        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "No worlds match “$query”.",
                    color = InkMuted,
                    fontFamily = PlexSans,
                    fontSize = 12.sp,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(BlueprintBackground),
            ) {
                items(filtered) { world ->
                    val inProject = world in existingWorlds
                    val justCopied = copied == world
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onCopyWorld(world)
                                copied = world
                            }
                            .padding(start = 12.dp, end = 4.dp, top = 7.dp, bottom = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Filled.Public,
                            contentDescription = null,
                            tint = if (inProject) Mint else InkMuted,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(9.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = world,
                                color = Ink,
                                fontFamily = PlexMono,
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = when {
                                    justCopied -> "Copied to worlds/"
                                    inProject -> "In this project"
                                    else -> "Copy to worlds/"
                                },
                                color = when {
                                    justCopied -> Mint
                                    inProject -> Mint.copy(alpha = 0.8f)
                                    else -> InkFaint
                                },
                                fontFamily = PlexSans,
                                fontSize = 10.sp,
                            )
                        }
                        IconButton(
                            onClick = {
                                onCopyWorld(world)
                                copied = world
                            },
                            modifier = Modifier.size(34.dp),
                        ) {
                            Icon(
                                imageVector = if (justCopied) Icons.Filled.Check else Icons.Filled.ContentCopy,
                                contentDescription = "Copy $world",
                                tint = if (justCopied) Mint else InkMuted,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "load_world(\"name.wld\") finds worlds/ first.",
                color = InkFaint,
                fontFamily = PlexMono,
                fontSize = 9.sp,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onDismissRequest) {
                Text("Done", color = Amber, fontFamily = PlexSans)
            }
        }
    }
}
