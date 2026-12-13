package com.abuki.pyMob.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abuki.pyMob.data.ProjectInfo
import com.abuki.pyMob.ui.theme.Amber
import com.abuki.pyMob.ui.theme.AmberDim
import com.abuki.pyMob.ui.theme.BlueprintBackground
import com.abuki.pyMob.ui.theme.BlueprintLine
import com.abuki.pyMob.ui.theme.BlueprintSurface
import com.abuki.pyMob.ui.theme.BlueprintSurfaceRaised
import com.abuki.pyMob.ui.theme.Coral
import com.abuki.pyMob.ui.theme.CoralDim
import com.abuki.pyMob.ui.theme.Ink
import com.abuki.pyMob.ui.theme.InkFaint
import com.abuki.pyMob.ui.theme.InkMuted
import com.abuki.pyMob.ui.theme.InkSecondary
import com.abuki.pyMob.ui.theme.PlexMono
import com.abuki.pyMob.ui.theme.PlexSans

@Composable
fun PyMobTopBar(
    project: ProjectInfo?,
    projects: List<ProjectInfo>,
    isRunning: Boolean,
    isBusy: Boolean,
    canRun: Boolean,
    canSave: Boolean,
    isDirty: Boolean,
    showMenuButton: Boolean,
    onOpenMenu: () -> Unit,
    onSelectProject: (ProjectInfo) -> Unit,
    onNewProject: () -> Unit,
    onImportProject: () -> Unit,
    onExportProject: () -> Unit,
    onDeleteProject: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onSave: () -> Unit,
    onRun: () -> Unit,
    onStop: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(BlueprintSurface)
            .statusBarsPadding(),
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val showWordmark = maxWidth >= 620.dp

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .padding(horizontal = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (showMenuButton) {
                    IconButton(onClick = onOpenMenu, modifier = Modifier.size(34.dp)) {
                        Icon(
                            Icons.Filled.Menu,
                            contentDescription = "Files",
                            tint = InkSecondary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                LogoMark(showWordmark)
                Spacer(Modifier.width(6.dp))

                Box(Modifier.weight(1f)) {
                    ProjectChip(
                        project = project,
                        projects = projects,
                        onSelectProject = onSelectProject,
                        onNewProject = onNewProject,
                        onImportProject = onImportProject,
                        onExportProject = onExportProject,
                        onDeleteProject = onDeleteProject,
                        modifier = Modifier
                            .widthIn(max = 300.dp)
                            .fillMaxWidth(),
                    )
                }

                Spacer(Modifier.width(4.dp))

                if (canSave) {
                    IconButton(onClick = onUndo, modifier = Modifier.size(34.dp)) {
                        Icon(
                            Icons.AutoMirrored.Filled.Undo,
                            contentDescription = "Undo",
                            tint = InkSecondary,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    IconButton(onClick = onRedo, modifier = Modifier.size(34.dp)) {
                        Icon(
                            Icons.AutoMirrored.Filled.Redo,
                            contentDescription = "Redo",
                            tint = InkSecondary,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    IconButton(onClick = onSave, modifier = Modifier.size(34.dp)) {
                        Icon(
                            Icons.Filled.Save,
                            contentDescription = "Save file",
                            tint = if (isDirty) Amber else InkMuted,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                RunButton(
                    isRunning = isRunning,
                    enabled = isRunning || (canRun && !isBusy),
                    onRun = onRun,
                    onStop = onStop,
                )
            }
        }

        if (isRunning || isBusy) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.5.dp),
                color = if (isRunning) Amber else InkMuted,
                trackColor = Color.Transparent,
            )
        } else {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(BlueprintLine),
            )
        }
    }
}

@Composable
private fun LogoMark(showWordmark: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) { 
        if (showWordmark) {
            Spacer(Modifier.width(7.dp))
            Column {
                Text(
                    text = "PyMob",
                    color = Ink,
                    fontFamily = PlexSans,
                    fontSize = 16.sp,
                    letterSpacing = (-0.3).sp,
                )
                Text(
                    text = "PYTHON STUDIO",
                    color = InkFaint,
                    fontFamily = PlexMono,
                    fontSize = 7.sp,
                    letterSpacing = 1.2.sp,
                )
            }
        }
    }
}

@Composable
private fun ProjectChip(
    project: ProjectInfo?,
    projects: List<ProjectInfo>,
    onSelectProject: (ProjectInfo) -> Unit,
    onNewProject: () -> Unit,
    onImportProject: () -> Unit,
    onExportProject: () -> Unit,
    onDeleteProject: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(9.dp)
    Box(modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(30.dp)
                .clip(shape)
                .background(BlueprintSurfaceRaised)
                .border(1.dp, BlueprintLine, shape)
                .clickable { menuOpen = true }
                .padding(start = 8.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Filled.Folder,
                contentDescription = null,
                tint = Amber,
                modifier = Modifier.size(14.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = project?.name ?: "No project",
                color = Ink,
                fontFamily = PlexSans,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Icon(
                Icons.Filled.ArrowDropDown,
                contentDescription = "Switch project",
                tint = InkMuted,
                modifier = Modifier.size(17.dp),
            )
        }

        DropdownMenu(
            expanded = menuOpen,
            onDismissRequest = { menuOpen = false },
            containerColor = BlueprintSurfaceRaised,
            modifier = Modifier.widthIn(min = 248.dp, max = 320.dp),
        ) {
            Text(
                text = "PROJECTS",
                color = InkFaint,
                fontFamily = PlexMono,
                fontSize = 9.sp,
                letterSpacing = 1.2.sp,
                modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 6.dp),
            )
            projects.forEach { item ->
                val current = item.name == project?.name
                DropdownMenuItem(
                    text = {
                        Text(
                            text = item.name,
                            color = if (current) Amber else Ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = if (current) Icons.Filled.Check else Icons.Filled.Folder,
                            contentDescription = null,
                            tint = if (current) Amber else InkMuted,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    onClick = {
                        menuOpen = false
                        onSelectProject(item)
                    },
                )
            }
            HorizontalDivider(color = BlueprintLine, modifier = Modifier.padding(vertical = 6.dp))
            DropdownMenuItem(
                text = { Text("New project…") },
                leadingIcon = { Icon(Icons.Filled.Add, contentDescription = null, tint = Amber) },
                onClick = {
                    menuOpen = false
                    onNewProject()
                },
            )
            DropdownMenuItem(
                text = { Text("Import folder…") },
                leadingIcon = { Icon(Icons.Filled.FolderOpen, contentDescription = null, tint = InkSecondary) },
                onClick = {
                    menuOpen = false
                    onImportProject()
                },
            )
            DropdownMenuItem(
                text = { Text("Export project…") },
                leadingIcon = { Icon(Icons.Filled.Share, contentDescription = null, tint = InkSecondary) },
                enabled = project != null,
                onClick = {
                    menuOpen = false
                    onExportProject()
                },
            )
            DropdownMenuItem(
                text = { Text("Delete project…", color = Coral) },
                leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null, tint = Coral) },
                enabled = project != null,
                onClick = {
                    menuOpen = false
                    onDeleteProject()
                },
            )
        }
    }
}

@Composable
private fun RunButton(
    isRunning: Boolean,
    enabled: Boolean,
    onRun: () -> Unit,
    onStop: () -> Unit,
) {
    val container = when {
        isRunning -> CoralDim
        else -> Amber
    }
    val content = when {
        isRunning -> Coral
        else -> BlueprintBackground
    }
    Button(
        onClick = if (isRunning) onStop else onRun,
        enabled = enabled,
        shape = RoundedCornerShape(9.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = container,
            contentColor = content,
            disabledContainerColor = AmberDim.copy(alpha = 0.35f),
            disabledContentColor = InkSecondary.copy(alpha = 0.6f),
        ),
        contentPadding = PaddingValues(0.dp),
        modifier = Modifier.size(34.dp),
    ) {
        Icon(
            imageVector = if (isRunning) Icons.Filled.Stop else Icons.Filled.PlayArrow,
            contentDescription = if (isRunning) "Stop" else "Run",
            modifier = Modifier.size(18.dp),
        )
    }
}
