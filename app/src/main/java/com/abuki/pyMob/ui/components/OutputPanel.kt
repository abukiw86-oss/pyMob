package com.abuki.pyMob.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abuki.pyMob.model.ConsoleChunk
import com.abuki.pyMob.model.ConsoleKind
import com.abuki.pyMob.model.OutputTab
import com.abuki.pyMob.model.SceneSnapshot
import com.abuki.pyMob.ui.scene.SceneCanvas
import com.abuki.pyMob.ui.theme.Amber
import com.abuki.pyMob.ui.theme.AmberDim
import com.abuki.pyMob.ui.theme.BlueprintLine
import com.abuki.pyMob.ui.theme.BlueprintSurface
import com.abuki.pyMob.ui.theme.BlueprintSurfaceRaised
import com.abuki.pyMob.ui.theme.BlueprintVoid
import com.abuki.pyMob.ui.theme.Coral
import com.abuki.pyMob.ui.theme.Ink
import com.abuki.pyMob.ui.theme.InkFaint
import com.abuki.pyMob.ui.theme.InkMuted
import com.abuki.pyMob.ui.theme.InkSecondary
import com.abuki.pyMob.ui.theme.Mint
import com.abuki.pyMob.ui.theme.MintDim
import com.abuki.pyMob.ui.theme.PlexMono
import com.abuki.pyMob.ui.theme.PlexSans
import kotlinx.coroutines.delay

/**
 * A single rendered console line. Python's `print()` arrives as several writes
 * (one per argument plus the newline), so consecutive chunks of the same kind
 * are concatenated before being split into lines.
 */
private data class ConsoleLine(
    val key: String,
    val text: String,
    val kind: ConsoleKind,
)

private fun buildConsoleLines(console: List<ConsoleChunk>): List<ConsoleLine> {
    val lines = mutableListOf<ConsoleLine>()
    val buffer = StringBuilder()
    var bufferKind: ConsoleKind? = null
    var bufferKey: Long = 0L

    fun flushBuffer() {
        val kind = bufferKind ?: return
        val parts = buffer.toString().replace("\r\n", "\n").split('\n')
        buffer.setLength(0)
        bufferKind = null
        parts.forEachIndexed { index, raw ->
            val isTrailingNewline = index == parts.lastIndex && raw.isEmpty()
            if (isTrailingNewline) return@forEachIndexed
            lines += ConsoleLine(
                key = "$bufferKey:$index",
                text = raw,
                kind = kind,
            )
        }
    }

    for (chunk in console) {
        if (bufferKind != null && bufferKind != chunk.kind) {
            flushBuffer()
        }
        if (bufferKind == null) {
            bufferKind = chunk.kind
            bufferKey = chunk.id
        }
        buffer.append(chunk.text)
    }
    flushBuffer()
    return lines
}

@Composable
fun OutputPanel(
    console: List<ConsoleChunk>,
    scene: SceneSnapshot?,
    selectedTab: OutputTab,
    isRunning: Boolean,
    exitCode: Int?,
    activeFileName: String?,
    onSelectTab: (OutputTab) -> Unit,
    onClearConsole: () -> Unit,
    onOpenWorlds: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.background(BlueprintVoid)) {
        HorizontalDivider(color = BlueprintLine)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(32.dp)
                .background(BlueprintSurface),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutputTabButton(
                label = "CONSOLE",
                selected = selectedTab == OutputTab.CONSOLE,
                onClick = { onSelectTab(OutputTab.CONSOLE) },
            )
            OutputTabButton(
                label = "WORLD",
                badge = scene?.scenes?.size?.takeIf { it > 0 }?.toString(),
                selected = selectedTab == OutputTab.WORLD,
                onClick = { onSelectTab(OutputTab.WORLD) },
            )
            Spacer(Modifier.weight(1f))
            RunStateChip(isRunning = isRunning, exitCode = exitCode)
            if (selectedTab == OutputTab.CONSOLE) {
                ConsoleActions(console = console, onClear = onClearConsole)
            } else {
                IconButton(onClick = onOpenWorlds, modifier = Modifier.size(30.dp)) {
                    Icon(
                        Icons.Filled.Public,
                        contentDescription = "World library",
                        tint = InkMuted,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            IconButton(onClick = onClose, modifier = Modifier.size(30.dp)) {
                Icon(
                    Icons.Filled.Close,
                    contentDescription = "Close output",
                    tint = InkMuted,
                    modifier = Modifier.size(16.dp),
                )
            }
            Spacer(Modifier.width(2.dp))
        }
        HorizontalDivider(color = BlueprintLine)

        when (selectedTab) {
            OutputTab.CONSOLE -> ConsoleBody(
                console = console,
                activeFileName = activeFileName,
                modifier = Modifier.fillMaxSize(),
            )

            OutputTab.WORLD -> WorldBody(
                scene = scene,
                onOpenWorlds = onOpenWorlds,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun OutputTabButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    badge: String? = null,
) {
    Box(
        modifier = Modifier
            .fillMaxHeight()
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = label,
                color = if (selected) Ink else InkFaint,
                fontFamily = PlexMono,
                fontSize = 9.sp,
                letterSpacing = 0.9.sp,
            )
            if (badge != null) {
                Spacer(Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (selected) Amber else BlueprintSurfaceRaised)
                        .padding(horizontal = 5.dp, vertical = 1.dp),
                ) {
                    Text(
                        text = badge,
                        color = if (selected) BlueprintVoid else InkMuted,
                        fontFamily = PlexMono,
                        fontSize = 9.sp,
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .width(22.dp)
                .height(2.dp)
                .background(if (selected) Amber else Color.Transparent),
        )
    }
}

@Composable
private fun RunStateChip(isRunning: Boolean, exitCode: Int?) {
    if (isRunning) {
        Row(
            modifier = Modifier.padding(horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(Amber),
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = "RUNNING",
                color = Amber,
                fontFamily = PlexMono,
                fontSize = 8.sp,
                letterSpacing = 0.7.sp,
            )
        }
    } else if (exitCode != null) {
        val ok = exitCode == 0
        Text(
            text = if (ok) "EXIT 0" else "EXIT $exitCode",
            color = if (ok) Mint else Coral,
            fontFamily = PlexMono,
            fontSize = 8.sp,
            letterSpacing = 0.5.sp,
            modifier = Modifier
                .clip(RoundedCornerShape(5.dp))
                .background(if (ok) MintDim else Color(0xFF331717))
                .padding(horizontal = 5.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun ConsoleActions(console: List<ConsoleChunk>, onClear: () -> Unit) {
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(1400)
            copied = false
        }
    }
    IconButton(
        onClick = {
            clipboard.setText(AnnotatedString(console.joinToString(separator = "") { it.text }))
            copied = true
        },
        enabled = console.isNotEmpty(),
        modifier = Modifier.size(30.dp),
    ) {
        Icon(
            imageVector = if (copied) Icons.Filled.Check else Icons.Filled.ContentCopy,
            contentDescription = "Copy console",
            tint = if (copied) Mint else InkMuted,
            modifier = Modifier.size(15.dp),
        )
    }
    IconButton(
        onClick = onClear,
        enabled = console.isNotEmpty(),
        modifier = Modifier.size(30.dp),
    ) {
        Icon(
            Icons.Filled.DeleteSweep,
            contentDescription = "Clear console",
            tint = InkMuted,
            modifier = Modifier.size(15.dp),
        )
    }
}

@Composable
private fun ConsoleBody(
    console: List<ConsoleChunk>,
    activeFileName: String?,
    modifier: Modifier = Modifier,
) {
    if (console.isEmpty()) {
        Column(
            modifier = modifier
                .background(BlueprintVoid)
                .padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = "$ python ${activeFileName ?: "main.py"}",
                color = InkMuted,
                fontFamily = PlexMono,
                fontSize = 10.5.sp,
            )
            Spacer(Modifier.height(4.dp))
            Row {
                Text(
                    text = ">>>",
                    color = Amber,
                    fontFamily = PlexMono,
                    fontSize = 11.sp,
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "tap Run to execute this file",
                    color = InkFaint,
                    fontFamily = PlexMono,
                    fontSize = 11.sp,
                )
            }
            Spacer(Modifier.height(9.dp))
            Text(
                text = "Save your changes before Run — the Save button is in the top bar.",
                color = Amber,
                fontFamily = PlexSans,
                fontSize = 10.5.sp,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = "Output, errors, and program input appear here.",
                color = InkFaint,
                fontFamily = PlexSans,
                fontSize = 10.5.sp,
            )
        }
        return
    }

    val lines = remember(console) { buildConsoleLines(console) }
    val listState = rememberLazyListState()
    val lastKey = lines.lastOrNull()?.key
    LaunchedEffect(lastKey) {
        if (lines.isNotEmpty()) {
            listState.scrollToItem(lines.lastIndex)
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier
            .background(BlueprintVoid)
            .fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 12.dp,
            end = 12.dp,
            top = 8.dp,
            bottom = 10.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        items(lines, key = { it.key }) { line ->
            val color = when (line.kind) {
                ConsoleKind.STDOUT -> Ink
                ConsoleKind.STDERR -> Coral
                ConsoleKind.INFO -> InkMuted
            }
            Text(
                text = line.text.ifEmpty { "\u00A0" },
                color = color,
                fontFamily = PlexMono,
                fontSize = 11.sp,
                lineHeight = 17.sp,
                fontStyle = if (line.kind == ConsoleKind.INFO) FontStyle.Italic else FontStyle.Normal,
            )
        }
    }
}

@Composable
private fun WorldBody(
    scene: SceneSnapshot?,
    onOpenWorlds: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (scene == null || scene.scenes.isEmpty()) {
        Column(
            modifier = modifier
                .background(BlueprintVoid)
                .fillMaxSize()
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MintDim),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Filled.Public,
                    contentDescription = null,
                    tint = Mint,
                    modifier = Modifier.size(21.dp),
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Nothing on the canvas yet",
                color = Ink,
                fontFamily = PlexSans,
                fontSize = 14.sp,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Run a cs1robots or cs1graphics program. Worlds copied from the library are found automatically by load_world().",
                color = InkMuted,
                fontFamily = PlexSans,
                fontSize = 11.sp,
                lineHeight = 16.sp,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            TextButton(onClick = onOpenWorlds) {
                Icon(Icons.Filled.Public, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(5.dp))
                Text("Browse world library", fontFamily = PlexSans, fontSize = 11.sp)
            }
        }
        return
    }

    var selectedIndex by remember(scene) { mutableIntStateOf(0) }
    val index = selectedIndex.coerceIn(0, scene.scenes.lastIndex)
    Column(modifier.background(BlueprintVoid)) {
        if (scene.scenes.size > 1) {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(BlueprintSurface)
                    .padding(vertical = 4.dp, horizontal = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                items(scene.scenes.size) { position ->
                    SceneChip(
                        title = scene.scenes[position].title.ifBlank { "Canvas ${position + 1}" },
                        selected = position == index,
                        onClick = { selectedIndex = position },
                    )
                }
            }
            HorizontalDivider(color = BlueprintLine)
        }
        SceneCanvas(
            scene = scene.scenes[index],
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        )
    }
}

@Composable
private fun SceneChip(title: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(7.dp))
            .background(if (selected) AmberDim else BlueprintSurfaceRaised)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        Text(
            text = title,
            color = if (selected) Amber else InkSecondary,
            fontFamily = PlexMono,
            fontSize = 9.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
