# PyMob architecture

This document describes how PyMob is put together: the layers, the data flow
between Kotlin, Python and the WebView editor, the storage layout and the
release pipeline. It is meant to be read before changing code.

- [1. Overview](#1-overview)
- [2. Layers](#2-layers)
- [3. Directory layout](#3-directory-layout)
- [4. UI layer](#4-ui-layer)
- [5. State and the ViewModel](#5-state-and-the-viewmodel)
- [6. Data layer](#6-data-layer)
- [7. Python runtime](#7-python-runtime)
- [8. The editor](#8-the-editor)
- [9. Scene rendering](#9-scene-rendering)
- [10. Dialogs](#10-dialogs)
- [11. Threading](#11-threading)
- [12. Build and release](#12-build-and-release)
- [13. Design decisions](#13-design-decisions)

---

## 1. Overview

PyMob is a single-activity Jetpack Compose app. It embeds CPython 3.11 through
Chaquopy and adapts the CS1 teaching modules to run inside an Android app:

```
┌──────────────────────────────────────────────────────────────────────┐
│                         MainActivity (ComponentActivity)             │
│  WebView debugging · Python.start · storage permission · intents     │
└───────────────────────────────┬──────────────────────────────────────┘
                                │ setContent
┌───────────────────────────────▼──────────────────────────────────────┐
│ IdeScreen (Compose)                                                  │
│  TopBar · Files sheet/FileSidebar · EditorPane ── CodeEditor (WebView) │
│  OutputPanel (Console / World) · Dialogs · Snackbars                 │
└───────────────────────────────┬──────────────────────────────────────┘
                                │ state / events
┌───────────────────────────────▼──────────────────────────────────────┐
│ IdeViewModel (AndroidViewModel, PythonBridge.Listener)               │
│  projects · openFiles · console · scene · running · dialogs          │
└───────────────┬──────────────────────────────────┬───────────────────┘
                │                                  │
┌───────────────▼───────────────┐   ┌──────────────▼───────────────────┐
│ ProjectRepository             │   │ PythonBridge (static)            │
│  filesDir/projects            │   │  output / scene / image / dialog │
│  filesDir/worlds              │   │  main-thread posting, latches    │
│  SAF import/export            │   └──────────────┬───────────────────┘
└───────────────────────────────┘                  │ Chaquopy
                                    ┌──────────────▼───────────────────┐
                                    │ Python runtime                   │
                                    │  pymob_runner → pymob_runtime    │
                                    │  cs1robots / cs1graphics /       │
                                    │  cs1media / easygui / tkinter    │
                                    └──────────────────────────────────┘
```

Two principles shape the design:

1. **Do not fork the teaching modules.** ``cs1robots``, ``cs1graphics`` and
   ``cs1media`` are course code. PyMob patches their runtime (scene sink,
   ``PIL.ImageTk``, Tk dialogs, world lookup) instead of editing them, so the
   modules keep matching the course material.
2. **Keep the UI thread free.** Python runs on Chaquopy's worker thread, scene
   parsing happens on ``Dispatchers.Default``, file I/O on ``Dispatchers.IO``,
   and the editor lays out only the visible window inside a WebView.

---

## 2. Layers

| Layer | Main classes | Responsibility |
|---|---|---|
| Activity | ``MainActivity`` | Python bootstrap, edge-to-edge, permissions, ``.py`` intents |
| UI | ``IdeScreen``, ``EditorWorkspace``, ``EditorPane``, ``TopBar``, ``FileSidebar``, ``OutputPanel``, dialogs | composition, layout, IME behaviour, panels |
| Editor | ``CodeEditor.kt`` (``CodeEditor``, ``EditorHandle``, ``CodeMirrorEditor``, ``EditorColors``) | WebView host, text mirror, document sync |
| State | ``IdeViewModel`` | source of truth for UI state, run/stop, dirty tracking, dialogs |
| Model | ``IdeModels.kt``, ``SceneModels.kt``, ``SceneParser``, ``TkColors``, ``BridgeDialogSpec`` | immutable UI models, scene JSON parsing, Tk colour names |
| Data | ``ProjectRepository``, ``Samples`` | project/file storage, SAF import/export, world seeding |
| Bridge | ``PythonBridge`` | static entry points for Python, listener, modal dialogs |
| Python | ``pymob_runner``, ``pymob_runtime``, ``pymob_bridge``, ``pymob_easygui``, ``pymob_photo``, ``tkinter/`` | execution, output capture, scene sink, native dialogs, images |

---

## 3. Directory layout

```
pyMob/
├── build.gradle.kts              root build: AGP 8.5.1, Kotlin 2.0, Chaquopy 17.2
├── settings.gradle.kts
├── gradle/wrapper/                Gradle 8.7
├── keystore.properties            signing credentials (git-ignored)
├── keystore/pymob-release.jks     release key
├── common_py_modules/            shared teaching modules (also used by desktop tools)
│   ├── cs1robots.py              robot API, .wld parsing, trace/pause
│   ├── cs1robots_images.py       robot sprites and beeper art
│   ├── cs1graphics.py            course graphics library
│   ├── cs1media.py               pixel/image helpers (Pillow)
│   └── easygui.py                original API surface; Android version lives in python/
├── common_worlds/                40+ bundled .wld worlds (copied at build time)
├── app/
│   ├── build.gradle.kts          modules, signing, R8, ABI splits, Chaquopy, worlds copy
│   ├── proguard-rules.pro        bridge/model/JavascriptInterface keeps
│   └── src/main/
│       ├── AndroidManifest.xml   permissions, .py VIEW/EDIT/SEND filters
│       ├── java/com/abuki/pyMob/
│       │   ├── MainActivity.kt
│       │   ├── IdeViewModel.kt
│       │   ├── PythonBridge.kt
│       │   ├── data/ProjectRepository.kt
│       │   ├── model/
│       │   │   ├── IdeModels.kt          ProjectFile, OpenFile, ConsoleChunk, FileNode…
│       │   │   ├── SceneModels.kt        SceneSnapshot, Scene, SceneItem
│       │   │   ├── SceneParser.kt        JSON → models
│       │   │   ├── TkColors.kt           Tk colour names → Compose Color
│       │   │   └── BridgeDialogSpec.kt   dialog request/result models
│       │   └── ui/
│       │       ├── IdeScreen.kt          screen, files sheet, workspace, overlay buttons
│       │       ├── components/           TopBar, FileSidebar, OutputPanel
│       │       ├── dialogs/              BridgeDialog, WorldLibrary, ImageViewer, DialogKit
│       │       ├── editor/CodeEditor.kt  CodeMirror WebView host
│       │       ├── scene/SceneCanvas.kt  Compose canvas + data-URL images
│       │       └── theme/                Color, Theme, Type
│       ├── python/
│       │   ├── pymob_runner.py    stable Kotlin entry points (run_file, stop)
│       │   ├── pymob_runtime.py   module patching, output capture, world lookup, run loop
│       │   ├── pymob_bridge.py    Java bridge access (or local sinks for desktop tests)
│       │   ├── pymob_easygui.py   native-dialog easygui implementation
│       │   ├── pymob_photo.py     PIL.ImageTk replacement (PNG data URLs)
│       │   └── tkinter/           minimal Tk shim (Canvas, PhotoImage, dialogs, font…)
│       ├── assets/editor/
│       │   ├── editor.html        CodeMirror bootstrap, theme, document protocol
│       │   ├── codemirror.min.js  5.65.18
│       │   ├── codemirror.min.css
│       │   ├── python.min.js      Python mode
│       │   └── ibm-plex-mono.ttf  editor font
│       └── res/                   launcher icons, themes, Compose font faces
```

Build output: ``app/build/generated/pymob-assets/worlds/*.wld`` is generated by
the ``copyBundledWorlds`` task and registered as an extra asset source.

---

## 4. UI layer

``IdeScreen`` is the only screen. Its structure:

```
Scaffold
├── topBar: PyMobTopBar          (hidden when minimalChrome)
└── Column
    ├── Row(weight 1)
    │   ├── FileSidebar          (only when width >= 900 dp)
    │   └── EditorWorkspace
    │       ├── Row or Column
    │       │   ├── EditorPane   (tabs + path strip + CodeEditor)
    │       │   └── OutputPanel  (only when showOutput)
    │       └── overlay buttons  (only when !showOutput && !hideChrome)
    └── StatusBar (READY/DONE, Ln/Col, Python version)

ModalBottomSheet               (narrow screens only, opened by the Files button)
└── FileSidebar                 (file tree, per-folder new-file action)
```

Important layout rules:

- **``EditorPane`` occupies a fixed position in the composition** in both the
  ``Row`` and ``Column`` branches. ``if (showOutput)`` wraps only the divider and
  ``OutputPanel``. If the editor were inside the conditional, toggling the panel
  (or the IME chrome) would dispose and recreate the WebView, losing scroll
  position, undo history and the document.
- The narrow-screen file browser is a ``ModalBottomSheet``, not a navigation
  drawer. A drawer intercepts horizontal swipes, which fought CodeMirror's own
  panning; the sheet leaves both axes to the editor. It has a drag handle and
  dismisses on back or scrim tap. The wide-screen sidebar is unchanged.
- **``FileSidebar``** renders empty directories too. Tapping a directory row
  selects it and toggles expansion; its **+** button opens *New file* with the
  path prefilled as ``<folder>/script.py``. A selected folder also drives the
  tab-row **+**.
- The editor's weight is ``if (showOutput) 1f - outputFraction else 1f``; the
  output panel keeps ``outputFraction`` (0.22–0.66, draggable via ``SplitDivider``).
- ``minimalChrome = landscape && WindowInsets.isImeVisible``. It hides the app
  bar, the file tab row and the path strip, and forces the output panel closed;
  the editor gets the whole screen while typing in landscape. Closing the
  keyboard restores everything without rebuilding the editor.
- The console and world buttons in the bottom-right corner appear only when the
  panel is closed, so the editor can always be brought back to full screen.
- ``imePadding()`` plus ``adjustResize`` keeps the caret above the keyboard in
  portrait.

The visual theme is a dark "blueprint" palette: navy surfaces
(``BlueprintBackground``), cool ink text, amber action colour, mint for
successful runs. IBM Plex Sans is used for chrome, IBM Plex Mono for code (the
same font is embedded in the editor page).

---

## 5. State and the ViewModel

``IdeViewModel`` is an ``AndroidViewModel`` and the single source of truth.
State is exposed as Compose ``mutableStateOf`` properties with private setters:
``projects``, ``currentProject``, ``files``, ``directories``, ``openFiles``,
``activePath``, ``editedPaths``, ``isReady``, ``isRunning``, ``exitCode``,
``console``, ``scene``, ``selectedOutput``, ``busyMessage``, ``activeDialog``,
``imageViewer``, ``cursorLine``, ``cursorColumn``.

Key flows:

- **Load** — ``init`` runs ``repository.ensureInitialized()``, restores the last
  project (``SharedPreferences`` "pymob"), loads its file and directory lists
  and opens the first Python file. ``isReady`` gates the UI.
- **Edit** — typing updates only the CodeMirror document and its Kotlin mirror.
  ``markEditorModified(path)`` adds the path to ``editedPaths`` once per dirty
  streak; that set, combined with each ``OpenFile``'s ``isDirty``, drives the
  dot and the *UNSAVED* label. The full document is never copied on every
  keystroke.
- **Save** — the UI calls ``EditorHandle.flushNow()`` first, which publishes the
  complete mirror through ``updateEditorContent``. ``saveCurrent`` then writes
  the active file on ``Dispatchers.IO``; ``persistDirty`` writes every open file
  whose content differs from ``savedContent``. Closing a tab flushes and writes
  that file, and ``flushSaves`` handles ``ON_STOP`` and project switches.
- **Run** — ``run()`` is preceded by ``EditorHandle.flushNow()`` in the UI,
  persists dirty files, clears the console/scene epoch and calls
  ``pymob_runner.run_file`` on a background coroutine. Exit codes and output
  arrive through ``PythonBridge``.
- **Stop** — ``stop()`` calls ``pymob_runner.stop()`` from a background thread;
  the runner raises an interrupt in the executing thread.
- **Scene** — a conflated channel receives raw JSON, parsing happens on
  ``Dispatchers.Default``, and a monotonically increasing ``sceneEpoch`` drops
  results from a run that has already been replaced. The first non-empty scene
  automatically switches the output tab to *World*.
- **Dialogs** — requests are queued in ``dialogQueue``; only one
  ``activeDialog`` is shown at a time. Python blocks on a latch until the UI
  resolves it (see §10).

---

## 6. Data layer

``ProjectRepository`` owns all file access. Storage lives in the app's private
directory, so no permission is needed at runtime:

```
filesDir/
├── projects/
│   ├── <Project>/
│   │   ├── *.py, *.wld, assets/
│   │   └── worlds/*.wld
│   └── Opened Files/          external .py files
└── worlds/                    extracted copy of the bundled world library
```

- ``ensureInitialized()`` creates the directories, extracts ``assets/worlds`` to
  ``filesDir/worlds`` and creates the sample project on first launch.
- ``listFiles`` walks the project tree, skipping hidden files, and normalises
  paths with ``/`` separators for the UI.
- ``listDirectories`` collects every folder, including empty ones, and
  ``buildFileTree(files, directories)`` merges both lists. Empty folders stay
  visible and selectable so students can start a file inside them.
- ``writeText`` enforces ``MAX_TEXT_BYTES = 2 MiB`` and UTF-8.
- **Import** copies a SAF tree into a new project folder (``DocumentFile``
  recursion). **Export** writes a project tree back to a user-picked folder.
- **Worlds** can be copied from the bundled library into a project with
  ``copyWorld``.
- **External files** are read through ``ContentResolver.openInputStream`` (with
  ``file://`` support via ``requestLegacyExternalStorage`` on Android 10),
  renamed uniquely and written into the *Opened Files* project.

``Samples`` provides the templates used by *New project* and the Welcome
project.

---

## 7. Python runtime

Chaquopy embeds CPython 3.11 (``chaquopy.python 17.2.0``) and packages Pillow
11.0.0. On startup ``MainActivity`` calls ``Python.start(AndroidPlatform(this))``.

Module resolution, from the app's perspective:

1. ``app/src/main/python`` (Python sources packaged by Chaquopy)
2. ``common_py_modules`` (added with ``chaquopy.sourceSets.main.srcDir``)
3. Chaquopy's stdlib and site-packages (Pillow)

### Execution (`pymob_runtime.py`)

``run_file(script_path, project_dir, worlds_dir)``:

1. Flushes ``sys.stdout``/``stderr`` into a ``_BridgeWriter`` that forwards
   text to ``PythonBridge.output``.
2. Patches the Tk surface: installs a scene sink in the fake ``tkinter`` module
   so every ``Canvas`` operation serialises the scene to JSON.
3. Installs the ``PIL.ImageTk`` replacement (``pymob_photo.PhotoImage``).
4. Replaces easygui dialogs with native ones.
5. Prepends the project folder and the bundled worlds folder to ``sys.path`` /
   world lookup so ``load_world("x.wld")`` works.
6. Executes the script with ``runpy`` in a fresh module namespace, so each Run
   starts clean; the previous scene is cleared first.
7. Catches ``KeyboardInterrupt`` (Stop), prints tracebacks with line numbers and
   returns an integer exit code.

``pymob_runner.py`` is a thin, stable facade (``run_file``, ``stop``) so Kotlin
never imports the internals directly.

### Bridge (`pymob_bridge.py`)

Resolves ``com.abuki.pyMob.PythonBridge`` lazily through Chaquopy's ``jclass``,
so the same runtime can be smoke-tested on desktop Python with local sinks
(``set_local_sinks``). Every call is best-effort: a missing bridge must not
crash a student's program.

### tkinter shim (`app/src/main/python/tkinter/`)

Pillow's ``ImageTk`` and the teaching modules import ``tkinter`` symbols. The
shim provides ``Canvas``, ``PhotoImage``, ``font``, ``messagebox``,
``simpledialog``, ``filedialog`` and ``colorchooser`` with just enough
behaviour to keep the modules importable and to turn drawing calls into scene
snapshots. ``cs1graphics`` renders through this shim; the Compose canvas does
the actual drawing.

### easygui (`pymob_easygui.py`)

Reimplements the subset of easygui used by the course (msgbox, buttonbox,
enterbox, choicebox, textbox, fileopenbox, …) on top of the native dialog
bridge, preserving return-value conventions.

---

## 8. The editor

### Why a WebView

The first implementation used a native ``EditText`` with syntax spans. Profiling
on a 2 MB file showed ``DynamicLayout.reflow`` blocking the main thread for
minutes: ``EditText`` lays out the entire editable buffer on every change.
A WebView hosting CodeMirror 5 only lays out the visible viewport, so opening,
scrolling and typing a 2 MB file take a few hundred milliseconds.

### Components (`ui/editor/CodeEditor.kt`)

- ``EditorHandle`` — the object the chrome holds. ``flushNow()`` publishes the
  mirrored buffer to the ViewModel, ``blurEditor()`` releases the IME, and
  ``undo()``/``redo()`` call CodeMirror's history.
- ``CodeEditor`` — a ``@Composable`` wrapper around ``AndroidView``. It creates
  the WebView once and calls ``view.sync(path, initialText)`` on every
  recomposition.
- ``CodeMirrorEditor`` — the ``WebView`` subclass. Owns the Kotlin mirror, the
  document protocol, the JS bridge and the release logic.

### Document protocol (Kotlin → JS)

Sending a multi-megabyte string in one ``evaluateJavascript`` call is unsafe.
``loadDoc`` splits the text into **100 000-character chunks**, preferring a
newline near the split point and never splitting a surrogate pair. Each chunk
is quoted with ``JSONObject.quote`` and sent as its own evaluation:

```
__docBegin(n)
__docPush(0, "…") … __docPush(n-1, "…")
__docApply()
```

The page stores parts by index, so assembly is order-independent, then
``cm.setValue(...)`` runs with change suppression and ``onDocApplied`` is
reported back. While ``loading`` is true, Kotlin ignores incoming diffs; if one
arrives anyway, ``needsResync`` triggers a pull (below).

### Edit protocol (JS → Kotlin)

Every user edit produces a diff ``onChange(start, end, text)`` (offsets computed
with ``indexFromPos`` and the removed text length). Kotlin applies it to a
``StringBuilder`` mirror and sets a local dirty flag. The first edit of a dirty
streak also calls ``onModified(path)``, which only adds the path to
``editedPaths``; document text does not cross the bridge while typing.

``flushNow()`` publishes the entire mirror through ``onTextChange`` and clears
the dirty flag. The UI calls it for Save, Run, tab close and ``ON_STOP``, so
those actions always see the latest text. There is no timer and no autosave.
Because input events are ordered before the later Run tap on the main looper,
the mirror is already current when flush runs.

If a diff does not fit the mirror (out-of-range), Kotlin calls ``__docGet()``,
replaces the mirror with CodeMirror's authoritative document and pushes it to
the ViewModel. This resync is the safety net for any divergence.

### Sizing

``html``/``body``/``#ed`` are sized from ``window.innerHeight`` by ``fit()`` at
startup, on ``resize`` and again after 800 ms, followed by ``cm.refresh()``.
WebView resolves ``100%``/``100vh`` against a zero-height viewport when the page
parses before the view is measured, which produced an invisible editor without
this pass.

### Content and behaviour

The page embeds CodeMirror 5.65.18, the Python mode with 4-space indentation,
the blueprint theme, and IBM Plex Mono. Fonts, CSS and JS are vendored under
``assets/editor`` so the editor works offline with no network permission.
``.CodeMirror-scroll`` uses ``overflow: auto`` with
``touch-action: pan-x pan-y`` and no line wrapping, so touch pans freely in both
directions; gutters stay aligned because CodeMirror scrolls its document and
gutters together.

Debug builds enable ``WebView.setWebContentsDebuggingEnabled`` so the page can be
inspected from ``chrome://inspect``.

---

## 9. Scene rendering

Python serialises the fake Tk canvas on demand:

```json
{
  "scenes": [
    {
      "title": "World",
      "width": 640,
      "height": 480,
      "background": "#ffffff",
      "items": [
        {"type": "polygon", "coords": [10, 10, 100, 40], "fill": "#336699",
         "outline": "#000000", "width": 1},
        {"type": "oval", "coords": [20, 20, 60, 60], "fill": "#ffcc00"},
        {"type": "text", "x": 30, "y": 50, "text": "hi", "font": "Arial 12",
         "fill": "#000000", "anchor": "nw"},
        {"type": "image", "x": 0, "y": 0, "url": "data:image/png;base64,…"}
      ]
    }
  ]
}
```

- ``PythonBridge.scene(json)`` posts to the main thread.
- The ViewModel sends it to a conflated channel; ``SceneParser`` (on
  ``Dispatchers.Default``) builds ``SceneSnapshot`` / ``Scene`` / ``SceneItem``.
- ``SceneCanvas`` draws shapes, text and images with Compose ``Canvas``; Tk
  colour names are resolved by ``TkColors``; images are data URLs decoded by
  ``DataUrlImages`` and cached.
- Images that ``cs1media``/``cs1graphics`` want to show in a separate window go
  through ``PythonBridge.image`` and open ``ImageViewerDialog``.

Old scene payloads are dropped by comparing the run epoch, so a slow parse can
never overwrite a newer run's output.

---

## 10. Dialogs

``easygui`` and ``tkinter.messagebox`` are modal in the original course setup.
On Android:

1. Python calls ``pymob_bridge.dialog(spec_json)`` and blocks on a
   ``CountDownLatch``.
2. ``PythonBridge.dialog`` allocates a request id, posts
   ``onPythonDialog(id, spec)`` to the main thread and waits (with a timeout).
3. ``IdeViewModel`` queues the request and shows ``BridgeDialog``, which renders
   message/input/choice/file dialogs from ``BridgeDialogSpec``.
4. The user's answer is posted back with ``PythonBridge.completeDialog``, which
   releases the latch and returns the JSON to Python.
5. ``clearListener``/``cancelPendingDialogs`` release any waiter when the
   ViewModel is cleared, so the Python thread cannot leak.

The same pattern powers the image viewer and the world library.

---

## 11. Threading

| Work | Thread / dispatcher |
|---|---|
| Compose composition, WebView, JS bridge callbacks | main thread |
| Document chunking + ``evaluateJavascript`` | main thread (chunked, yielding) |
| Mirror diff application | main thread (arrives via ``Handler``) |
| Explicit save/run/close flush | main thread copies the mirror, then ``Dispatchers.IO`` writes |
| Project list, file reads/writes, SAF import/export | ``Dispatchers.IO`` |
| Scene JSON parsing | ``Dispatchers.Default`` |
| Student Python code | Chaquopy worker thread |
| Bridge callbacks | post to main via ``Handler`` |
| Dialog blocking | Python thread waits on a latch; UI answers on main |

``PythonBridge`` is intentionally static: Chaquopy calls JVM methods by class
name, and a static object avoids activity-lifetime problems. The listener is
registered by the ViewModel and cleared in ``onCleared``.

---

## 12. Build and release

``app/build.gradle.kts``:

- ``compileSdk 34``, ``minSdk 26``, ``targetSdk 34``, version 1.0.0.
- ABIs: ``armeabi-v7a``, ``arm64-v8a``, ``x86_64``; ABI splits with a universal
  APK as well.
- Chaquopy: Python 3.11, host interpreter auto-detected (see
  ``pymob.buildPython`` / ``PYMOB_BUILD_PYTHON``), ``pillow==11.0.0``.
- ``copyBundledWorlds`` syncs ``common_worlds/*.wld`` into
  ``build/generated/pymob-assets/worlds``; that directory is an extra asset
  source. ``merge*Assets`` **and lint tasks** depend on it, otherwise Gradle 8
  task validation rejects the release build.
- **Release**: ``isMinifyEnabled = true``, ``isShrinkResources = true``,
  ``proguard-android-optimize.txt`` plus ``proguard-rules.pro``.
- ``lint { checkReleaseBuilds = false }`` keeps ``assembleRelease`` from
  downloading the large lint toolchain; run lint separately when needed.
- **Signing**: ``keystore.properties`` (git-ignored) drives the release
  signing config; debug uses the same key locally so release can be installed
  over debug without wiping data.
- ``dependenciesInfo`` is disabled (not needed by the APK), and duplicate
  ``META-INF`` resources are excluded.
- ``resourceConfigurations += "en"`` keeps only English resources.

ProGuard keeps:

```
-keep class com.abuki.pyMob.PythonBridge { public static *; }
-keep interface com.abuki.pyMob.PythonBridge$Listener { *; }
-keep class com.abuki.pyMob.model.** { public *; }
-keepattributes SourceFile,LineNumberTable
-keepattributes RuntimeVisibleAnnotations
-keepclassmembers class * { @android.webkit.JavascriptInterface <methods>; }
```

``PythonBridge`` must survive because Python looks it up by name; the model
classes are reflected by Chaquopy; the ``@JavascriptInterface`` methods are
invoked from JavaScript by name.

Release pipeline:

```bash
./gradlew :app:assembleRelease     # split APKs + universal APK
./gradlew :app:bundleRelease       # AAB
apksigner verify --print-certs app/build/outputs/apk/release/…
```

First release builds download R8/lint artifacts; subsequent builds are cached.

Automated releases run in [`.github/workflows/release.yml`](.github/workflows/release.yml)
on any `v*` tag whose commit is reachable from `origin/main`, using signing
secrets (`ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`,
`ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`) to attach signed split/universal
APKs and `SHA256SUMS.txt` to a GitHub Release with the tag and `versionName`.

---

## 13. Design decisions

**CodeMirror in a WebView instead of a native editor.**
Native ``EditText`` reflows the whole buffer; 2 MB files froze the UI. CodeMirror
lays out the viewport only. The cost is a bridge and a mirror, which is paid for
by instant editing of large files.

**Chunked document transfer.**
One ``evaluateJavascript`` call with megabytes of JSON can exceed Binder/JS
message limits and blocks the main thread. 100 000-character chunks with a
begin/push/apply protocol keep each call small and allow the UI to breathe.

**Incremental diffs plus a resync fallback.**
Sending the whole document after every keystroke would be quadratic for large
files. Diffs keep edits O(change). ``__docGet()`` exists because any cross-runtime
mirror can diverge; the fallback makes correctness independent of the ordering
assumptions.

**Explicit Save instead of autosave.**
The previous 700 ms write-back hid when a change actually reached disk and could
surprise a student after undo. Typing now reports only a dirty path; the full
buffer is published on Save, Run, tab close or ``ON_STOP``. The *UNSAVED* label
and the console hint make the contract visible: save before running.

**Bottom sheet instead of a navigation drawer.**
The drawer's edge-swipe gesture competed with CodeMirror's horizontal panning.
A modal bottom sheet keeps the file tree off the editor's gesture area while
still opening from the Files button.

**Free two-axis panning.**
The editor disables wrapping and lets CodeMirror own both scroll axes with
``touch-action: pan-x pan-y``. Students can reach long lines and distant lines
with the same swipe gesture, without a mode switch.

**Fake Tk instead of a Python-side UI toolkit.**
The course modules are written against Tk. A minimal shim that serialises
canvas operations lets the same modules run unchanged while Compose renders the
result natively and the UI stays responsive.

**Static bridge with latches for dialogs.**
Chaquopy calls static methods easily; latches reproduce Tk's modal semantics
without blocking the main thread. Timeouts and cancellation on ``onCleared``
prevent leaks.

**App-local project storage + SAF.**
Projects in ``filesDir`` need no permissions and survive updates. SAF handles
import/export and ``content://`` shares. Broad storage permissions are only a
fallback for ``file://`` intents on older Android releases.

**Same key for debug and release (locally).**
Lets the release build be installed over a debug build during testing without
uninstalling (which would delete student projects). The keystore is git-ignored;
back it up before publishing.
