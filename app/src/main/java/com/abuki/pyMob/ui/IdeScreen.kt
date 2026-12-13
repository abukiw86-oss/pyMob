package com.abuki.pyMob.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.abuki.pyMob.IdeViewModel
import com.abuki.pyMob.model.ConsoleChunk
import com.abuki.pyMob.model.OpenFile
import com.abuki.pyMob.model.OutputTab
import com.abuki.pyMob.model.ProjectFile
import com.abuki.pyMob.model.SceneSnapshot
import com.abuki.pyMob.ui.components.FileSidebar
import com.abuki.pyMob.ui.components.OutputPanel
import com.abuki.pyMob.ui.components.PyMobTopBar
import com.abuki.pyMob.ui.dialogs.BridgeDialog
import com.abuki.pyMob.ui.dialogs.ConfirmDialog
import com.abuki.pyMob.ui.dialogs.ImageViewerDialog
import com.abuki.pyMob.ui.dialogs.TextPromptDialog
import com.abuki.pyMob.ui.dialogs.WorldLibraryDialog
import com.abuki.pyMob.ui.editor.CodeEditor
import com.abuki.pyMob.ui.editor.EditorHandle
import com.abuki.pyMob.ui.theme.Amber
import com.abuki.pyMob.ui.theme.AmberDim
import com.abuki.pyMob.ui.theme.BlueprintBackground
import com.abuki.pyMob.ui.theme.BlueprintLine
import com.abuki.pyMob.ui.theme.BlueprintLineSoft
import com.abuki.pyMob.ui.theme.BlueprintSurface
import com.abuki.pyMob.ui.theme.BlueprintSurfaceRaised
import com.abuki.pyMob.ui.theme.BlueprintSurfaceHover
import com.abuki.pyMob.ui.theme.Coral
import com.abuki.pyMob.ui.theme.Ink
import com.abuki.pyMob.ui.theme.InkFaint
import com.abuki.pyMob.ui.theme.InkMuted
import com.abuki.pyMob.ui.theme.InkSecondary
import com.abuki.pyMob.ui.theme.Mint
import com.abuki.pyMob.ui.theme.PlexMono
import com.abuki.pyMob.ui.theme.PlexSans
import kotlinx.coroutines.flow.receiveAsFlow

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun IdeScreen(viewModel: IdeViewModel) {
    val snackbarHostState = remember { SnackbarHostState() }
    val lifecycleOwner = LocalLifecycleOwner.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val editorHandle = remember { EditorHandle() }

    val dismissEditorFocus = {
        editorHandle.blurEditor()
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
    }
    val runAction = {
        editorHandle.flushNow()
        dismissEditorFocus()
        viewModel.run()
    }
    val saveAction = {
        editorHandle.flushNow()
        viewModel.saveCurrent()
    }

    var showNewProject by remember { mutableStateOf(false) }
    var showNewFile by remember { mutableStateOf(false) }
    var newFileDefault by remember { mutableStateOf("script.py") }
    var renameTarget by remember { mutableStateOf<ProjectFile?>(null) }
    var deleteTarget by remember { mutableStateOf<ProjectFile?>(null) }
    var confirmDeleteProject by remember { mutableStateOf(false) }
    var showWorldLibrary by remember { mutableStateOf(false) }
    var showFilesSheet by rememberSaveable { mutableStateOf(false) }
    var selectedFolder by remember { mutableStateOf<String?>(null) }
    val filesSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    LaunchedEffect(viewModel.currentProject?.name) {
        selectedFolder = null
        showFilesSheet = false
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri != null) viewModel.importProject(uri)
    }
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri != null) viewModel.exportCurrentProject(uri)
    }

    LaunchedEffect(Unit) {
        viewModel.messages.receiveAsFlow().collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                editorHandle.flushNow()
                viewModel.flushSaves()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val activeFile = viewModel.activeFile
    val dirtyPaths = remember(viewModel.openFiles, viewModel.editedPaths) {
        viewModel.openFiles.filter { it.isDirty }.map { it.relativePath }.toSet() +
            viewModel.editedPaths
    }
    val fileTree = remember(viewModel.files, viewModel.directories) { viewModel.fileTree() }
    val existingWorlds = remember(viewModel.files) {
        viewModel.files.filter { it.extension == "wld" }.map { it.name }.toSet()
    }

    val openNewFile: (String?) -> Unit = { folder ->
        newFileDefault = suggestedFileName(activeFile?.relativePath, folder)
        showNewFile = true
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(BlueprintBackground),
    ) {
        val wide = maxWidth >= 900.dp
        val landscape = maxWidth > maxHeight
        // With the soft keyboard open in landscape there is barely room for
        // the code. Hide every bar and let the editor own the screen.
        val minimalChrome = landscape && WindowInsets.isImeVisible

        Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = BlueprintBackground,
                topBar = {
                    if (!minimalChrome) {
                        PyMobTopBar(
                            project = viewModel.currentProject,
                            projects = viewModel.projects,
                            isRunning = viewModel.isRunning,
                            isBusy = viewModel.busyMessage != null,
                            canRun = activeFile?.isPython == true,
                            canSave = activeFile != null,
                            isDirty = viewModel.activePath in dirtyPaths,
                            showMenuButton = !wide,
                            onOpenMenu = { showFilesSheet = true },
                            onSelectProject = { project ->
                                editorHandle.flushNow()
                                viewModel.selectProject(project)
                            },
                            onNewProject = {
                                editorHandle.flushNow()
                                showNewProject = true
                            },
                            onImportProject = {
                                editorHandle.flushNow()
                                importLauncher.launch(null)
                            },
                            onExportProject = {
                                editorHandle.flushNow()
                                exportLauncher.launch(null)
                            },
                            onDeleteProject = {
                                editorHandle.flushNow()
                                confirmDeleteProject = true
                            },
                            onUndo = { editorHandle.undo() },
                            onRedo = { editorHandle.redo() },
                            onSave = saveAction,
                            onRun = runAction,
                            onStop = viewModel::stop,
                        )
                    }
                },
                snackbarHost = {
                    SnackbarHost(snackbarHostState) { data ->
                        Snackbar(
                            snackbarData = data,
                            containerColor = BlueprintSurfaceHover,
                            contentColor = Ink,
                            actionColor = Amber,
                            shape = RoundedCornerShape(10.dp),
                        )
                    }
                },
            ) { padding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .imePadding(),
                ) {
                    Row(Modifier.weight(1f)) {
                        if (wide) {
                            FileSidebar(
                                projectName = viewModel.currentProject?.name,
                                fileTree = fileTree,
                                fileCount = viewModel.files.size,
                                worldCount = viewModel.worlds.size,
                                activePath = viewModel.activePath,
                                dirtyPaths = dirtyPaths,
                                selectedFolder = selectedFolder,
                                onSelectFolder = { selectedFolder = it },
                                onOpenFile = viewModel::openFile,
                                onNewFile = { openNewFile(selectedFolder) },
                                onNewFileInFolder = { openNewFile(it) },
                                onRenameFile = { editorHandle.flushNow(); renameTarget = it },
                                onDeleteFile = { deleteTarget = it },
                                onOpenWorlds = { showWorldLibrary = true },
                                modifier = Modifier.width(280.dp),
                            )
                            Box(
                                Modifier
                                    .fillMaxHeight()
                                    .width(1.dp)
                                    .background(BlueprintLine),
                            )
                        }

                        if (!viewModel.isReady) {
                            LoadingState(Modifier.weight(1f))
                        } else {
                            EditorWorkspace(
                                openFiles = viewModel.openFiles,
                                activeFile = activeFile,
                                activePath = viewModel.activePath,
                                isRunning = viewModel.isRunning,
                                console = viewModel.console,
                                scene = viewModel.scene,
                                selectedOutput = viewModel.selectedOutput,
                                exitCode = viewModel.exitCode,
                                hideChrome = minimalChrome,
                                dirtyPaths = dirtyPaths,
                                editorHandle = editorHandle,
                                onSelectFile = viewModel::openFile,
                                onCloseFile = { path ->
                                    editorHandle.flushNow()
                                    viewModel.closeFile(path)
                                },
                                onTextChange = viewModel::updateEditorContent,
                                onModified = viewModel::markEditorModified,
                                onCursorChange = viewModel::updateCursor,
                                onSelectOutput = viewModel::selectOutput,
                                onClearConsole = viewModel::clearConsole,
                                onOpenWorlds = { showWorldLibrary = true },
                                onNewFile = { openNewFile(null) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    if (!minimalChrome) {
                        StatusBar(
                            isRunning = viewModel.isRunning,
                            busyMessage = viewModel.busyMessage,
                            exitCode = viewModel.exitCode,
                            isDirty = viewModel.activePath in dirtyPaths,
                            line = viewModel.cursorLine,
                            column = viewModel.cursorColumn,
                        )
                    }
                }
            }

        if (!wide && showFilesSheet) {
            val sheetHeight = (maxHeight * if (landscape) 0.9f else 0.68f)
                .coerceIn(320.dp, 620.dp)
            ModalBottomSheet(
                onDismissRequest = { showFilesSheet = false },
                sheetState = filesSheetState,
                containerColor = BlueprintSurface,
                contentColor = Ink,
                dragHandle = { BottomSheetDefaults.DragHandle(color = BlueprintLine) },
            ) {
                FileSidebar(
                    projectName = viewModel.currentProject?.name,
                    fileTree = fileTree,
                    fileCount = viewModel.files.size,
                    worldCount = viewModel.worlds.size,
                    activePath = viewModel.activePath,
                    dirtyPaths = dirtyPaths,
                    selectedFolder = selectedFolder,
                    onSelectFolder = { selectedFolder = it },
                    onOpenFile = { file ->
                        showFilesSheet = false
                        viewModel.openFile(file)
                    },
                    onNewFile = {
                        showFilesSheet = false
                        openNewFile(selectedFolder)
                    },
                    onNewFileInFolder = { folder ->
                        showFilesSheet = false
                        openNewFile(folder)
                    },
                    onRenameFile = {
                        editorHandle.flushNow()
                        showFilesSheet = false
                        renameTarget = it
                    },
                    onDeleteFile = {
                        showFilesSheet = false
                        deleteTarget = it
                    },
                    onOpenWorlds = {
                        showFilesSheet = false
                        showWorldLibrary = true
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(sheetHeight),
                )
            }
        }

        if (!viewModel.isReady) {
            // The scaffold above still draws the top bar; this overlay keeps
            // the first launch focused while projects and worlds are unpacked.
            Box(
                Modifier
                    .fillMaxSize()
                    .background(BlueprintBackground),
                contentAlignment = Alignment.Center,
            ) {
                LoadingState(Modifier.fillMaxSize())
            }
        }
    }

    if (showNewProject) {
        TextPromptDialog(
            title = "New project",
            label = "Project name",
            initialValue = "",
            confirmLabel = "Create",
            helper = "A folder is created inside PyMob's local storage. You can import and export folders from the project menu.",
            onDismissRequest = { showNewProject = false },
            onConfirm = { name ->
                showNewProject = false
                viewModel.createProject(name)
            },
        )
    }

    if (showNewFile) {
        TextPromptDialog(
            title = "New file",
            label = "File path",
            initialValue = newFileDefault,
            confirmLabel = "Create",
            helper = "Use folders to organize a project, for example lessons/loops.py.",
            onDismissRequest = { showNewFile = false },
            onConfirm = { path ->
                showNewFile = false
                viewModel.createFile(path)
            },
        )
    }

    renameTarget?.let { target ->
        TextPromptDialog(
            title = "Rename file",
            label = "File path",
            initialValue = target.relativePath,
            confirmLabel = "Rename",
            onDismissRequest = { renameTarget = null },
            onConfirm = { path ->
                renameTarget = null
                viewModel.renameFile(target, path)
            },
        )
    }

    deleteTarget?.let { target ->
        ConfirmDialog(
            title = "Delete file?",
            message = "“${target.relativePath}” will be removed from the project. This cannot be undone.",
            confirmLabel = "Delete",
            destructive = true,
            onDismissRequest = { deleteTarget = null },
            onConfirm = {
                deleteTarget = null
                viewModel.deleteFile(target)
            },
        )
    }

    if (confirmDeleteProject) {
        ConfirmDialog(
            title = "Delete project?",
            message = "“${viewModel.currentProject?.name ?: "This project"}” and all of its files will be deleted. This cannot be undone.",
            confirmLabel = "Delete project",
            destructive = true,
            onDismissRequest = { confirmDeleteProject = false },
            onConfirm = {
                confirmDeleteProject = false
                viewModel.deleteCurrentProject()
            },
        )
    }

    if (showWorldLibrary) {
        WorldLibraryDialog(
            worlds = viewModel.worlds,
            existingWorlds = existingWorlds,
            onDismissRequest = { showWorldLibrary = false },
            onCopyWorld = viewModel::copyWorldToProject,
        )
    }

    viewModel.activeDialog?.let { request ->
        BridgeDialog(request = request, onResult = viewModel::completeDialog)
    }

    viewModel.imageViewer?.let { state ->
        ImageViewerDialog(state = state, onDismissRequest = viewModel::dismissImageViewer)
    }
}

@Composable
private fun EditorWorkspace(
    openFiles: List<OpenFile>,
    activeFile: OpenFile?,
    activePath: String?,
    isRunning: Boolean,
    console: List<ConsoleChunk>,
    scene: SceneSnapshot?,
    selectedOutput: OutputTab,
    exitCode: Int?,
    hideChrome: Boolean,
    dirtyPaths: Set<String>,
    editorHandle: EditorHandle,
    onSelectFile: (ProjectFile) -> Unit,
    onCloseFile: (String) -> Unit,
    onTextChange: (String, String) -> Unit,
    onModified: (String) -> Unit,
    onCursorChange: (line: Int, column: Int) -> Unit,
    onSelectOutput: (OutputTab) -> Unit,
    onClearConsole: () -> Unit,
    onOpenWorlds: () -> Unit,
    onNewFile: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (openFiles.isEmpty() || activeFile == null) {
        EmptyEditor(onNewFile = onNewFile, modifier = modifier)
        return
    }

    BoxWithConstraints(modifier.fillMaxSize()) {
        val horizontal = maxWidth >= 700.dp && maxWidth > maxHeight * 1.15f
        var outputFraction by rememberSaveable { mutableFloatStateOf(0.36f) }
        var outputVisible by rememberSaveable { mutableStateOf(true) }
        val widthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val heightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)

        LaunchedEffect(isRunning) {
            if (isRunning) outputVisible = true
        }
        val showOutput = outputVisible && !hideChrome

        val divider: @Composable () -> Unit = {
            SplitDivider(
                horizontal = horizontal,
                onDrag = { deltaX, deltaY ->
                    val total = if (horizontal) widthPx else heightPx
                    val delta = if (horizontal) deltaX else deltaY
                    outputFraction = (outputFraction - delta / total).coerceIn(0.22f, 0.66f)
                },
            )
        }

        // EditorPane always sits at the same position in the composition.
        // Toggling the output panel and hiding the chrome for the IME only
        // changes what is drawn next to it, so the editor keeps its scroll
        // position, undo history and document instead of being rebuilt.
        if (horizontal) {
            Row(Modifier.fillMaxSize()) {
                EditorPane(
                    openFiles = openFiles,
                    activeFile = activeFile,
                    activePath = activePath,
                    hideChrome = hideChrome,
                    dirtyPaths = dirtyPaths,
                    editorHandle = editorHandle,
                    onSelectFile = onSelectFile,
                    onCloseFile = onCloseFile,
                    onTextChange = onTextChange,
                    onModified = onModified,
                    onCursorChange = onCursorChange,
                    onNewFile = onNewFile,
                    modifier = Modifier
                        .weight(if (showOutput) 1f - outputFraction else 1f)
                        .fillMaxHeight(),
                )
                if (showOutput) {
                    divider()
                    OutputPanel(
                        console = console,
                        scene = scene,
                        selectedTab = selectedOutput,
                        isRunning = isRunning,
                        exitCode = exitCode,
                        activeFileName = activeFile.name,
                        onSelectTab = onSelectOutput,
                        onClearConsole = onClearConsole,
                        onOpenWorlds = onOpenWorlds,
                        onClose = { outputVisible = false },
                        modifier = Modifier
                            .weight(outputFraction)
                            .fillMaxHeight(),
                    )
                }
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                EditorPane(
                    openFiles = openFiles,
                    activeFile = activeFile,
                    activePath = activePath,
                    hideChrome = hideChrome,
                    dirtyPaths = dirtyPaths,
                    editorHandle = editorHandle,
                    onSelectFile = onSelectFile,
                    onCloseFile = onCloseFile,
                    onTextChange = onTextChange,
                    onModified = onModified,
                    onCursorChange = onCursorChange,
                    onNewFile = onNewFile,
                    modifier = Modifier
                        .weight(if (showOutput) 1f - outputFraction else 1f)
                        .fillMaxWidth(),
                )
                if (showOutput) {
                    divider()
                    OutputPanel(
                        console = console,
                        scene = scene,
                        selectedTab = selectedOutput,
                        isRunning = isRunning,
                        exitCode = exitCode,
                        activeFileName = activeFile.name,
                        onSelectTab = onSelectOutput,
                        onClearConsole = onClearConsole,
                        onOpenWorlds = onOpenWorlds,
                        onClose = { outputVisible = false },
                        modifier = Modifier
                            .weight(outputFraction)
                            .fillMaxWidth(),
                    )
                }
            }
        }

        if (!showOutput && !hideChrome) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PanelOverlayButton(
                    icon = Icons.Filled.Terminal,
                    description = "Open console",
                ) {
                    outputVisible = true
                    onSelectOutput(OutputTab.CONSOLE)
                }
                PanelOverlayButton(
                    icon = Icons.Filled.Public,
                    description = "Open world",
                ) {
                    outputVisible = true
                    onSelectOutput(OutputTab.WORLD)
                }
            }
        }
    }
}

@Composable
private fun PanelOverlayButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(BlueprintSurfaceRaised)
            .border(1.dp, BlueprintLine, RoundedCornerShape(11.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = description,
            tint = Amber,
            modifier = Modifier.size(19.dp),
        )
    }
}

@Composable
private fun EditorPane(
    openFiles: List<OpenFile>,
    activeFile: OpenFile,
    activePath: String?,
    hideChrome: Boolean,
    dirtyPaths: Set<String>,
    editorHandle: EditorHandle,
    onSelectFile: (ProjectFile) -> Unit,
    onCloseFile: (String) -> Unit,
    onTextChange: (String, String) -> Unit,
    onModified: (String) -> Unit,
    onCursorChange: (line: Int, column: Int) -> Unit,
    onNewFile: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.background(BlueprintBackground)) {
        if (!hideChrome) {
            FileTabs(
                openFiles = openFiles,
                activePath = activePath,
                dirtyPaths = dirtyPaths,
                onSelectFile = onSelectFile,
                onCloseFile = onCloseFile,
                onNewFile = onNewFile,
            )
            HorizontalDivider(color = BlueprintLine)
            PathStrip(activeFile, dirty = activeFile.relativePath in dirtyPaths)
            HorizontalDivider(color = BlueprintLineSoft)
        }
        CodeEditor(
            path = activeFile.relativePath,
            initialText = activeFile.content,
            onTextChange = onTextChange,
            onModified = onModified,
            onCursorChange = onCursorChange,
            handle = editorHandle,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        )
    }
}

@Composable
private fun FileTabs(
    openFiles: List<OpenFile>,
    activePath: String?,
    dirtyPaths: Set<String>,
    onSelectFile: (ProjectFile) -> Unit,
    onCloseFile: (String) -> Unit,
    onNewFile: () -> Unit,
) {
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .height(31.dp)
            .background(BlueprintSurface),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items(openFiles, key = { it.relativePath }) { file ->
            FileTab(
                file = file,
                active = file.relativePath == activePath,
                dirty = file.relativePath in dirtyPaths,
                onClick = { onSelectFile(ProjectFile(file.relativePath, file.name)) },
                onClose = { onCloseFile(file.relativePath) },
            )
        }
        item {
            IconButton(onClick = onNewFile, modifier = Modifier.size(31.dp)) {
                Icon(
                    Icons.Filled.Add,
                    contentDescription = "New file",
                    tint = InkMuted,
                    modifier = Modifier.size(15.dp),
                )
            }
        }
    }
}

@Composable
private fun FileTab(
    file: OpenFile,
    active: Boolean,
    dirty: Boolean,
    onClick: () -> Unit,
    onClose: () -> Unit,
) {
    Column(
        modifier = Modifier
            .widthIn(min = 72.dp, max = 172.dp)
            .fillMaxHeight()
            .background(if (active) BlueprintBackground else Color.Transparent)
            .clickable(onClick = onClick),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(2.dp)
                .background(if (active) Amber else Color.Transparent),
        )
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(start = 9.dp, end = 1.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = file.name,
                color = if (active) Ink else InkMuted,
                fontFamily = PlexMono,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 128.dp),
            )
            if (dirty) {
                Spacer(Modifier.width(4.dp))
                Box(
                    Modifier
                        .size(4.dp)
                        .clip(CircleShape)
                        .background(Amber),
                )
            }
            Spacer(Modifier.width(2.dp))
            IconButton(onClick = onClose, modifier = Modifier.size(22.dp)) {
                Icon(
                    Icons.Filled.Close,
                    contentDescription = "Close ${file.name}",
                    tint = if (active) InkMuted else InkFaint,
                    modifier = Modifier.size(12.dp),
                )
            }
        }
    }
}

@Composable
private fun PathStrip(file: OpenFile, dirty: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(20.dp)
            .background(BlueprintBackground)
            .padding(horizontal = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = file.relativePath,
            color = InkFaint,
            fontFamily = PlexMono,
            fontSize = 8.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = if (dirty) "UNSAVED" else "SAVED",
            color = if (dirty) Amber else InkFaint,
            fontFamily = PlexMono,
            fontSize = 7.sp,
            letterSpacing = 0.6.sp,
        )
    }
}

@Composable
private fun SplitDivider(
    horizontal: Boolean,
    onDrag: (deltaX: Float, deltaY: Float) -> Unit,
) {
    Box(
        modifier = Modifier
            .then(
                if (horizontal) {
                    Modifier
                        .fillMaxHeight()
                        .width(8.dp)
                } else {
                    Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                },
            )
            .background(BlueprintSurface)
            .pointerInput(horizontal) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    onDrag(dragAmount.x, dragAmount.y)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .then(
                    if (horizontal) {
                        Modifier
                            .width(2.dp)
                            .height(30.dp)
                    } else {
                        Modifier
                            .height(2.dp)
                            .width(30.dp)
                    },
                )
                .background(BlueprintLine),
        )
    }
}

@Composable
private fun EmptyEditor(
    onNewFile: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(BlueprintBackground)
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(62.dp)
                .clip(RoundedCornerShape(17.dp))
                .background(BlueprintSurface)
                .border(1.dp, BlueprintLine, RoundedCornerShape(17.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = ">_",
                color = Amber,
                fontFamily = PlexMono,
                fontSize = 22.sp,
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = "No file open",
            color = Ink,
            fontFamily = PlexSans,
            fontSize = 20.sp,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Choose a file from the Files sheet, or start something new.",
            color = InkMuted,
            fontFamily = PlexSans,
            fontSize = 12.5.sp,
            lineHeight = 18.sp,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Tap Save before you run so your latest changes are written to disk.",
            color = InkFaint,
            fontFamily = PlexSans,
            fontSize = 11.sp,
            lineHeight = 16.sp,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(18.dp))
        Button(
            onClick = onNewFile,
            shape = RoundedCornerShape(9.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Amber,
                contentColor = BlueprintBackground,
            ),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
            modifier = Modifier.height(38.dp),
        ) {
            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(5.dp))
            Text("New file", fontFamily = PlexSans, fontSize = 13.sp)
        }
    }
}

@Composable
private fun LoadingState(modifier: Modifier = Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(BlueprintSurface)
                    .border(1.dp, BlueprintLine, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = ">_",
                    color = Amber,
                    fontFamily = PlexMono,
                    fontSize = 19.sp,
                )
            }
            Spacer(Modifier.height(16.dp))
            Text(
                text = "PyMob",
                color = Ink,
                fontFamily = PlexSans,
                fontSize = 24.sp,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "PYTHON STUDIO",
                color = InkFaint,
                fontFamily = PlexMono,
                fontSize = 9.sp,
                letterSpacing = 1.4.sp,
            )
            Spacer(Modifier.height(20.dp))
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                color = Amber,
                strokeWidth = 2.dp,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Unpacking projects and worlds…",
                color = InkMuted,
                fontFamily = PlexSans,
                fontSize = 11.5.sp,
            )
        }
    }
}

@Composable
private fun StatusBar(
    isRunning: Boolean,
    busyMessage: String?,
    exitCode: Int?,
    isDirty: Boolean,
    line: Int,
    column: Int,
) {
    val (label, color) = when {
        busyMessage != null -> "BUSY" to Amber
        isRunning -> "RUNNING" to Amber
        exitCode == null -> "READY" to Mint
        exitCode == 0 -> "DONE" to Mint
        else -> "EXIT $exitCode" to Coral
    }
    Column {
        HorizontalDivider(color = BlueprintLine)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(20.dp)
                .background(BlueprintSurface)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(4.dp)
                    .clip(CircleShape)
                    .background(color),
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = label,
                color = color,
                fontFamily = PlexMono,
                fontSize = 7.5.sp,
                letterSpacing = 0.6.sp,
            )
            if (busyMessage != null) {
                Spacer(Modifier.width(7.dp))
                Text(
                    text = busyMessage,
                    color = InkFaint,
                    fontFamily = PlexSans,
                    fontSize = 8.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            } else {
                Spacer(Modifier.weight(1f))
            }
            if (isDirty) {
                Text(
                    text = "UNSAVED",
                    color = Amber,
                    fontFamily = PlexMono,
                    fontSize = 7.sp,
                    letterSpacing = 0.5.sp,
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = "Ln $line, Col $column",
                color = InkMuted,
                fontFamily = PlexMono,
                fontSize = 7.5.sp,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "PY 3.11",
                color = InkFaint,
                fontFamily = PlexMono,
                fontSize = 7.5.sp,
                letterSpacing = 0.4.sp,
            )
        }
    }
}

private fun suggestedFileName(activePath: String?, folder: String? = null): String {
    if (!folder.isNullOrBlank()) return "$folder/script.py"
    if (activePath == null) return "script.py"
    val directory = activePath.substringBeforeLast('/', missingDelimiterValue = "")
    return if (directory.isEmpty()) "script.py" else "$directory/script.py"
}
