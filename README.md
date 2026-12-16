# PyMob

A compact, offline Python IDE for first-year computer-science courses on Android.

---

<img width="514" height="332" alt="image" src="https://github.com/user-attachments/assets/4602ceea-577c-40e5-8942-37a0a90aae3a" />

---

---

<img width="250" height="332" alt="image" src="https://github.com/user-attachments/assets/b49dbe18-2ab9-4e75-8e34-3ec630538acc" />

---

---

<img width="250" height="332" alt="image" src="https://github.com/user-attachments/assets/57de1614-0ce2-4cd0-8b80-b50f8f95ec58" />

---


PyMob bundles CPython 3.11 together with the teaching stack used in CS1
(``cs1robots``, ``cs1graphics``, ``cs1media`` and ``easygui``) and a library of
``.wld`` robot worlds, so students can write, run and debug assignments on a
phone without a laptop or an internet connection.

- **Editor** — CodeMirror 5 in a WebView: Python highlighting, line numbers,
  undo/redo, touch scrolling and multi-megabyte files without freezing.
- **Runner** — every *Run* starts a fresh Python interpreter state, streams
  output into the console, and renders the robot world live.
- **Worlds** — 40+ bundled ``.wld`` worlds, a world library to copy them into a
  project, and a Canvas renderer for ``cs1robots``, ``cs1graphics`` and
  ``cs1media``.
- **Projects** — folder-based projects, nested folders, rename/delete, import
  and export through the Storage Access Framework.
- **Open with PyMob** — ``.py`` files from file managers and share sheets open
  in a dedicated *Opened Files* project.
- **Keyboard-aware layout** — in landscape the app bar, file tabs and console
  step out of the way while the soft keyboard is open, so the code gets the
  whole screen back when you close it.

---

## Requirements

| | |
|---|---|
| Android | 8.0 (API 26) or newer |
| CPU | ARMv7, ARM64 or x86_64 |
| Storage | ~100 MB free (Python runtime + worlds) |
| Network | not required at runtime |

The first launch takes several seconds because Chaquopy unpacks the Python
runtime; later launches are fast.

---

## Installing

Release builds are produced as split APKs plus a universal APK:

| File | Use |
|---|---|
| ``app-arm64-v8a-release.apk`` | most current phones (recommended) |
| ``app-armeabi-v7a-release.apk`` | older 32-bit phones |
| ``app-x86_64-release.apk`` | emulators / x86 tablets |
| ``app-universal-release.apk`` | one file that works everywhere (largest) |

Install with ``adb install <file>.apk`` or by opening the file on the device.
The release and debug builds are signed with the same key in this repository,
so a release build can be installed over a debug build without wiping the
student's projects.

If downloading from a browser, enable *Install unknown apps* for that browser
first.

---

## Using PyMob

### First launch

PyMob creates a sample project named **Welcome 2** with a few assignments and
opens the first Python file. The project name in the top bar opens the project
menu:

- **New project…** — create a project from a template
  (``main.py`` / ``assignment.py`` / blank).
- **Import folder…** — copy a folder from device storage into PyMob.
- **Export project…** — write a copy of the project to a folder you choose.
- **Delete project…** — remove the project and all of its files.

The hamburger button opens the **Files** bottom sheet: the project's file tree,
the *New file* button, and the world library shortcut. Tap a folder to select
it, or tap the **+** beside a folder to start a file inside it. Empty folders
appear in the tree, so a project can start with nothing but folders and files
can be added to them later. On wide screens (tablets) the file panel stays
visible beside the editor.

### Editing

- Tap **+** in the file tab row to create a file. The suggested name follows
  the selected folder (or the folder of the active file).
- Tabs keep several files open at once; **×** closes a tab (unsaved changes are
  written first).
- The path strip under the tabs shows the file's folder and its save state.
- The editor has Python syntax highlighting, bracket matching, line numbers,
  free two-axis touch scrolling, and **undo/redo** buttons in the top bar. A
  *Tab* (or the on-screen keyboard's tab key) inserts four spaces.
- There is **no autosave**. While you type, the title dot and the *UNSAVED*
  label show that the buffer has not reached disk yet. Tap **Save** in the top
  bar to write the file. **Tap Save before you run** so the output matches what
  you see; Run also flushes the editor and writes dirty files as a safety net.
- Files up to **2 MB** are supported; the editor only lays out the visible
  window, so scrolling and typing stay responsive even in very long files.

### Running

- **Run** (▶) saves the active file and executes it with Python 3.11.
- **Stop** (■) interrupts a running program.
- Output, errors and ``input()`` appear in the **Console** tab.
- Programs that use ``cs1robots`` or ``cs1graphics`` fill the **World** tab with
  a live canvas; the tab switches there automatically on the first scene update.
- The console header has **copy** and **clear** buttons.
- **×** closes the output panel and gives the editor the full screen. Two
  floating buttons in the bottom-right corner reopen the console and the world.

### Keyboard in landscape

While the soft keyboard is visible in landscape, the app bar, the file tab row
and the output panel are hidden so the editor fills the screen. Closing the
keyboard restores them. Tapping **Run** while the keyboard is open dismisses the
keyboard first, so the output is visible immediately.

### Opening `.py` files from other apps

PyMob registers for ``text/x-python`` and ``application/x-python`` files
(``ACTION_VIEW`` / ``ACTION_EDIT``) and for shares (``ACTION_SEND``). An opened
file is copied into the **Opened Files** project and displayed immediately, so
the original file is never modified by accident. On Android 10 the
``requestLegacyExternalStorage`` compatibility flag lets PyMob read ``file://``
URIs; newer Android versions normally deliver ``content://`` URIs, which work
through the same code path.

### Bundled teaching stack

| Module | Notes |
|---|---|
| ``cs1robots`` | full API, loads ``.wld`` worlds from the project and the bundled library |
| ``cs1graphics`` | drawing, colours, text, images, animation; rendered by Compose |
| ``cs1media`` | pixel-level image work through Pillow |
| ``easygui`` | msgbox, buttonbox, enterbox, choicebox, fileopenbox, … rendered as native dialogs |
| ``tkinter`` | a compatibility shim used internally by the modules above |

The **World library** (sidebar → *World library*) lists every bundled world and
copies the selected one into the project's ``worlds/`` folder.

---

## Building from source

### Prerequisites

- Linux, macOS or Windows (the commands below use a POSIX shell).
- **JDK 17** (AGP 8.5 requires 17).
- **Android SDK 34** with build tools 34.
- A host **CPython 3.11** for Chaquopy. PyMob looks for, in order:
  1. ``-Ppymob.buildPython=/path/to/python3.11``
  2. the ``PYMOB_BUILD_PYTHON`` environment variable
  3. common install locations (``/usr/bin/python3.11``, …)
  4. ``python3.11`` on ``PATH``
- Internet access on the first build (Gradle, AndroidX, Chaquopy and Pillow
  artifacts are downloaded once and cached).

### Commands

```bash
# Debug APKs (one per ABI + universal)
./gradlew :app:assembleDebug

# Minified, resource-shrunk release APKs
./gradlew :app:assembleRelease

# Android App Bundle for Play / AAB distribution
./gradlew :app:bundleRelease

# Install the ARMv7 build on a connected device
adb install -r app/build/outputs/apk/debug/app-armeabi-v7a-debug.apk
```

Outputs land in ``app/build/outputs/apk/<variant>/`` and
``app/build/outputs/bundle/release/``.

### Signing

Create ``keystore.properties`` in the repository root (it is git-ignored):

```properties
storeFile=keystore/pymob-release.jks
storePassword=…
keyAlias=pymob
keyPassword=…
```

The build reads it automatically. Without the file both variants fall back to
the debug key. **Back up the keystore and the properties file** — losing them
means you can no longer publish updates to existing installations.

### GitHub releases (CI/CD)

[`.github/workflows/release.yml`](.github/workflows/release.yml) builds and
publishes signed release APKs whenever a `v*` tag on `main` is pushed:

```bash
git tag v1.0.0
git push origin main v1.0.0
```

The workflow verifies that the tagged commit is on `main`, restores the signing
keystore from GitHub repository secrets, runs `./gradlew :app:assembleRelease`,
checks signatures with `apksigner`, generates `SHA256SUMS.txt`, and creates a
GitHub Release titled with both the tag and `versionName` from
`app/build.gradle.kts` containing the split APKs and the universal APK.

Required repository secrets:

| Secret | Value |
|---|---|
| ``ANDROID_KEYSTORE_BASE64`` | ``base64 -w 0 keystore/pymob-release.jks`` |
| ``ANDROID_KEYSTORE_PASSWORD`` | keystore password |
| ``ANDROID_KEY_ALIAS`` | key alias (``pymob``) |
| ``ANDROID_KEY_PASSWORD`` | key password |

### Size and optimisation

The release build enables R8 code shrinking, resource shrinking and
``proguard-android-optimize.txt``. PyMob's own rules keep the Chaquopy bridge
(``PythonBridge``), the model classes and ``@JavascriptInterface`` methods,
because both Python and JavaScript call them by name.

Splitting per ABI keeps the download small; the universal APK is kept for
sideloading. The dependency metadata block that only Play Console uses is
excluded from the APKs.

Approximate APK sizes (release, R8):

| APK | Size |
|---|---|
| ``app-armeabi-v7a-release.apk`` | ~26 MB |
| ``app-arm64-v8a-release.apk`` | ~31 MB |
| ``app-x86_64-release.apk`` | ~31 MB |
| ``app-universal-release.apk`` | ~50 MB |

Most of the size is the bundled CPython runtime, Pillow and the teaching
modules; the editor assets are only a few hundred kilobytes.

### Permissions

| Permission | Why |
|---|---|
| ``READ_EXTERNAL_STORAGE`` (≤ API 32) | open ``.py`` files handed over as ``file://`` URIs, browse folders for import |
| ``WRITE_EXTERNAL_STORAGE`` (≤ API 29) | export projects to shared storage on older releases |

Modern Android versions use the Storage Access Framework (``content://`` URIs),
which needs no permission at all; the manifest requests are capped with
``maxSdkVersion`` and are only used as a compatibility fallback.

---

## Troubleshooting

**The first start is slow.** Chaquopy unpacks the interpreter on first launch.
Give it 10–20 seconds; subsequent launches are immediate.

**"open failed: EACCES" when opening a file.** On Android 11+ a ``file://`` URI
from another app cannot be read directly. Use *Import folder…* or open the file
through a file manager that shares a ``content://`` URI.

**A world is not found.** ``load_world("x.wld")`` looks in the project first and
then in the bundled library. Copy the world with *World library* if you want to
edit it with the project.

**The editor is blank after a restore.** Rotate the device once or reopen the
file; the WebView reloads its document from the save state.

**Debugging the editor.** Debug builds enable ``WebView`` debugging, so the
editor is inspectable from Chrome at ``chrome://inspect``.

---

## Project layout

```
app/src/main/java/com/abuki/pyMob/   Android UI, ViewModel, repository, bridge
app/src/main/python/                 Python runtime glue and the tkinter shim
common_py_modules/                   cs1robots, cs1graphics, cs1media, easygui
common_worlds/                       bundled .wld worlds
app/src/main/assets/editor/          CodeMirror editor page and vendored assets
keystore/                            release keystore (not the properties file)
```

See [archtecture.md](archtecture.md) for the full architecture, the file layout
and the editor/Python data flow.

---

## Credits

- CPython on Android by [Chaquopy](https://chaquo.com/chaquopy/).
- Editor by [CodeMirror 5](https://codemirror.net/5/) (MIT).
- IBM Plex Sans / Mono fonts (SIL Open Font License 1.1).
- ``cs1robots``, ``cs1graphics``, ``cs1media`` and ``easygui`` are the course
  modules used by the CS1 curriculum; PyMob only adapts their runtime.

## 👨‍💻 Developed By
[`Abubeker`](https://github.com/abukiw86-oss).
