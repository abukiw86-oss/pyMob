package com.example.pyMob.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.pyMob.model.FileNode
import com.example.pyMob.model.ProjectFile
import com.example.pyMob.ui.theme.Amber
import com.example.pyMob.ui.theme.BlueprintBackground
import com.example.pyMob.ui.theme.BlueprintLine
import com.example.pyMob.ui.theme.BlueprintSurface
import com.example.pyMob.ui.theme.BlueprintSurfaceHover
import com.example.pyMob.ui.theme.BlueprintSurfaceRaised
import com.example.pyMob.ui.theme.Coral
import com.example.pyMob.ui.theme.Ink
import com.example.pyMob.ui.theme.InkFaint
import com.example.pyMob.ui.theme.InkMuted
import com.example.pyMob.ui.theme.InkSecondary
import com.example.pyMob.ui.theme.Mint
import com.example.pyMob.ui.theme.MintDim
import com.example.pyMob.ui.theme.PlexMono
import com.example.pyMob.ui.theme.PlexSans
import com.example.pyMob.ui.theme.PythonBlue

@Composable
fun FileSidebar(
    projectName: String?,
    fileTree: List<FileNode>,
    fileCount: Int,
    worldCount: Int,
    activePath: String?,
    dirtyPaths: Set<String>,
    onOpenFile: (ProjectFile) -> Unit,
    onNewFile: () -> Unit,
    onRenameFile: (ProjectFile) -> Unit,
    onDeleteFile: (ProjectFile) -> Unit,
    onOpenWorlds: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .background(BlueprintSurface)
            .fillMaxHeight(),
    ) {
        Column(Modifier.padding(start = 16.dp, end = 12.dp, top = 16.dp, bottom = 12.dp)) {
            Text(
                text = "PROJECT FILES",
                color = InkFaint,
                fontFamily = PlexMono,
                fontSize = 9.sp,
                letterSpacing = 1.3.sp,
            )
            Spacer(Modifier.height(5.dp))
            Text(
                text = projectName ?: "No project",
                color = Ink,
                fontFamily = PlexSans,
                fontSize = 19.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = "$fileCount FILES  ·  $worldCount WORLDS",
                color = InkFaint,
                fontFamily = PlexMono,
                fontSize = 9.sp,
                letterSpacing = 0.7.sp,
            )
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = onNewFile,
                enabled = projectName != null,
                colors = ButtonDefaults.buttonColors(
                    containerColor = BlueprintSurfaceRaised,
                    contentColor = Ink,
                    disabledContainerColor = BlueprintSurfaceRaised.copy(alpha = 0.5f),
                    disabledContentColor = InkFaint,
                ),
                shape = RoundedCornerShape(9.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    horizontal = 12.dp,
                    vertical = 0.dp,
                ),
                modifier = Modifier.height(34.dp),
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, tint = Amber, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(5.dp))
                Text("New file", fontFamily = PlexSans, fontSize = 12.sp)
            }
        }

        HorizontalDivider(color = BlueprintLine)

        if (fileTree.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(20.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "// no files yet\nTap New file to begin.",
                    color = InkFaint,
                    fontFamily = PlexMono,
                    fontSize = 11.sp,
                    lineHeight = 18.sp,
                )
            }
        } else {
            FileTree(
                nodes = fileTree,
                activePath = activePath,
                dirtyPaths = dirtyPaths,
                onOpenFile = onOpenFile,
                onRenameFile = onRenameFile,
                onDeleteFile = onDeleteFile,
                modifier = Modifier.weight(1f),
            )
        }

        HorizontalDivider(color = BlueprintLine)

        Column(Modifier.padding(12.dp)) { 
            Spacer(Modifier.height(9.dp))
            Text(
                text = "cs1robots · cs1graphics · cs1media · easygui",
                color = InkFaint,
                fontFamily = PlexMono,
                fontSize = 8.sp,
                letterSpacing = 0.2.sp,
                modifier = Modifier.padding(start = 2.dp),
            )
        }
    }
}

@Composable
private fun FileTree(
    nodes: List<FileNode>,
    activePath: String?,
    dirtyPaths: Set<String>,
    onOpenFile: (ProjectFile) -> Unit,
    onRenameFile: (ProjectFile) -> Unit,
    onDeleteFile: (ProjectFile) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Directories start open; entries become false only when the student
    // explicitly collapses them.
    val expanded = remember { mutableStateMapOf<String, Boolean>() }
    val rows = flattenTree(nodes, expanded)

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 6.dp),
    ) {
        items(rows, key = { it.node.relativePath }) { row ->
            if (row.node.isDirectory) {
                DirectoryRow(
                    node = row.node,
                    depth = row.depth,
                    open = expanded[row.node.relativePath] != false,
                    onToggle = {
                        expanded[row.node.relativePath] = expanded[row.node.relativePath] == false
                    },
                )
            } else {
                FileRow(
                    node = row.node,
                    depth = row.depth,
                    active = row.node.relativePath == activePath,
                    dirty = row.node.relativePath in dirtyPaths,
                    onOpen = { onOpenFile(ProjectFile(row.node.relativePath, row.node.name)) },
                    onRename = { onRenameFile(ProjectFile(row.node.relativePath, row.node.name)) },
                    onDelete = { onDeleteFile(ProjectFile(row.node.relativePath, row.node.name)) },
                )
            }
        }
    }
}

private data class VisibleNode(
    val node: FileNode,
    val depth: Int,
)

private fun flattenTree(
    nodes: List<FileNode>,
    expanded: Map<String, Boolean>,
    depth: Int = 0,
): List<VisibleNode> {
    val rows = ArrayList<VisibleNode>()
    for (node in nodes) {
        rows += VisibleNode(node, depth)
        if (node.isDirectory && expanded[node.relativePath] != false) {
            rows += flattenTree(node.children, expanded, depth + 1)
        }
    }
    return rows
}

@Composable
private fun DirectoryRow(
    node: FileNode,
    depth: Int,
    open: Boolean,
    onToggle: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(34.dp)
            .clickable(onClick = onToggle)
            .padding(start = 10.dp + (depth * 14).dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = if (open) Icons.Filled.ExpandMore else Icons.Filled.ChevronRight,
            contentDescription = if (open) "Collapse" else "Expand",
            tint = InkFaint,
            modifier = Modifier.size(15.dp),
        )
        Spacer(Modifier.width(4.dp))
        Icon(
            imageVector = if (open) Icons.Filled.FolderOpen else Icons.Filled.Folder,
            contentDescription = null,
            tint = InkMuted,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(7.dp))
        Text(
            text = node.name,
            color = InkSecondary,
            fontFamily = PlexMono,
            fontSize = 11.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun FileRow(
    node: FileNode,
    depth: Int,
    active: Boolean,
    dirty: Boolean,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    var menuOpen by remember(node.relativePath) { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(35.dp)
            .background(if (active) BlueprintSurfaceHover else Color.Transparent)
            .clickable(onClick = onOpen),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .width(2.dp)
                .fillMaxHeight()
                .background(if (active) Amber else Color.Transparent),
        )
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(start = 8.dp + (depth * 14).dp, end = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val icon = fileIcon(node)
            Icon(
                imageVector = icon.first,
                contentDescription = null,
                tint = if (active) icon.second else icon.second.copy(alpha = 0.8f),
                modifier = Modifier.size(15.dp),
            )
            Spacer(Modifier.width(7.dp))
            Text(
                text = node.name,
                color = if (active) Ink else InkSecondary,
                fontFamily = PlexMono,
                fontSize = 11.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (dirty) {
                Spacer(Modifier.width(6.dp))
                Box(
                    Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(Amber),
                )
            }
        }

        Box {
            IconButton(
                onClick = { menuOpen = true },
                modifier = Modifier.size(28.dp),
            ) {
                Icon(
                    Icons.Filled.MoreVert,
                    contentDescription = "File actions",
                    tint = if (active) InkMuted else InkFaint,
                    modifier = Modifier.size(16.dp),
                )
            }
            DropdownMenu(
                expanded = menuOpen,
                onDismissRequest = { menuOpen = false },
                containerColor = BlueprintSurfaceRaised,
            ) {
                DropdownMenuItem(
                    text = { Text("Rename…") },
                    leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null, tint = InkSecondary) },
                    onClick = {
                        menuOpen = false
                        onRename()
                    },
                )
                DropdownMenuItem(
                    text = { Text("Delete…", color = Coral) },
                    leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null, tint = Coral) },
                    onClick = {
                        menuOpen = false
                        onDelete()
                    },
                )
            }
        }
    }
}

private fun fileIcon(node: FileNode): Pair<ImageVector, Color> {
    val extension = node.name.substringAfterLast('.', "").lowercase()
    return when (extension) {
        "py", "pyw" -> Icons.Filled.Code to PythonBlue
        "wld" -> Icons.Filled.Public to Mint
        "png", "jpg", "jpeg", "gif", "bmp", "webp" -> Icons.Filled.Image to Color(0xFFF2CC8F)
        "txt", "md", "csv", "json", "wld.txt" -> Icons.Filled.Description to InkMuted
        else -> Icons.Filled.InsertDriveFile to InkFaint
    }
}
