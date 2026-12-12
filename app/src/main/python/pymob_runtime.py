"""PyMob's Python-side glue for the CS1 teaching modules.

Responsibilities:
  * install the fake Tk scene sink and native PIL.ImageTk bridge;
  * replace easygui's Tk dialogs with native Android dialogs;
  * make cs1robots world loading work from the project folder and bundled
    world library;
  * run a student's script with a clean module state on every Run.
"""

from __future__ import annotations

import base64
import importlib
import io
import os
import runpy
import sys
import threading
import traceback
from pathlib import Path

import pymob_bridge as _bridge
import pymob_easygui as _easygui_android
import pymob_photo as _photo

# State shared with the runner and the Android Stop button.
_main_thread_id: int | None = None

# ---------------------------------------------------------------------------
# Output streams


class _BridgeWriter(io.TextIOBase):
    def __init__(self, error: bool = False):
        self._error = error

    @property
    def encoding(self):
        return "utf-8"

    @property
    def errors(self):
        return "replace"

    def writable(self):
        return True

    def isatty(self):
        return False

    def write(self, text):
        text = str(text)
        if text:
            _bridge.post_output(text, self._error)
        return len(text)

    def flush(self):
        return None


class _NativeStdin(io.TextIOBase):
    @property
    def encoding(self):
        return "utf-8"

    def readable(self):
        return True

    def readline(self, size=-1):
        result = _bridge.dialog(
            {
                "kind": "input",
                "title": "Program input",
                "message": "The program is waiting for a line of input.",
                "default": "",
                "password": False,
                "buttons": ["Send", "Cancel"],
            }
        )
        if result.get("cancelled"):
            raise EOFError("Input cancelled")
        return str(result.get("value", "")) + "\n"

    def read(self, size=-1):
        return self.readline()


# ---------------------------------------------------------------------------
# Module installation


def _neutralize_robot_scene() -> None:
    """Detach cs1robots' world-scene globals before canvases are torn down.

    Robot.__del__ calls _scene.remove(...) on the module global.  If a robot
    survives until the next Run (it is often kept alive by reference cycles),
    that destructor would otherwise run after the old canvas has been reset
    and print a confusing KeyError/ValueError traceback into the new console.
    """
    module = sys.modules.get("cs1robots")
    if module is None:
        return
    try:
        module._scene = None
        module._world = None
    except Exception:
        pass


def _reset_tk() -> None:
    _neutralize_robot_scene()
    try:
        import tkinter as _tk

        _tk.set_scene_sink(lambda payload: _bridge.post_scene(payload))
        _tk.reset()
    except Exception:
        pass


def _patch_cs1graphics(module) -> None:
    # cs1graphics normally waits for all windows to be closed when the main
    # thread ends.  On Android the scene remains visible after the run, so the
    # process must finish immediately.
    try:
        module._exitMainThread = lambda: None
    except Exception:
        pass
    try:
        if getattr(module, "_graphicsManager", None) is not None:
            module._graphicsManager._handlingEvents = "No"
    except Exception:
        pass


def _resolve_world(filename):
    if filename is None:
        return None
    text = os.path.expanduser(str(filename))
    if os.path.isabs(text):
        return text
    candidates = [
        Path(os.getcwd()) / text,
        Path(os.getcwd()) / "worlds" / text,
    ]
    worlds_dir = os.environ.get("PYMOB_WORLDS")
    if worlds_dir:
        candidates.append(Path(worlds_dir) / text)
    for candidate in candidates:
        if candidate.is_file():
            return str(candidate)
    return text


def _patch_cs1robots(module) -> None:
    original = getattr(module, "_pymob_original_load_world", None)
    if original is None:
        original = getattr(module, "load_world")
        module._pymob_original_load_world = original

    def load_world(filename=None):
        return original(_resolve_world(filename))

    module.load_world = load_world


def _picture_data_url(image) -> str:
    try:
        preview = image.copy()
        preview.thumbnail((1600, 1600))
        buffer = io.BytesIO()
        preview.convert("RGB").save(buffer, format="PNG")
        return "data:image/png;base64," + base64.b64encode(buffer.getvalue()).decode("ascii")
    except Exception:
        return ""


def _patch_cs1media(module) -> None:
    try:
        from PIL import Image
    except Exception:
        return

    def show(self, wait=True):
        data_url = _picture_data_url(self._surf)
        if data_url:
            _bridge.show_image(self.title(), data_url, wait=wait)

    def show1(self):
        show(self, wait=False)

    def choose_color():
        result = _bridge.dialog(
            {
                "kind": "input",
                "title": "Choose a colour",
                "message": "Enter a colour as #rrggbb or r,g,b",
                "default": "#18a078",
                "password": False,
                "buttons": ["Use colour", "Cancel"],
            }
        )
        if result.get("cancelled"):
            return (128, 128, 128)
        text = str(result.get("value", "")).strip()
        try:
            if text.startswith("#"):
                digits = text[1:]
                if len(digits) == 3:
                    digits = "".join(c * 2 for c in digits)
                return (int(digits[0:2], 16), int(digits[2:4], 16), int(digits[4:6], 16))
            parts = [int(part.strip()) for part in text.split(",")]
            return tuple(max(0, min(255, value)) for value in parts[:3])
        except Exception:
            return (128, 128, 128)

    try:
        module.Picture.show = show
        module.Picture.show1 = show1
        module.choose_color = choose_color
    except Exception:
        pass


def _patch_easygui_module(module) -> None:
    _easygui_android.patch_easygui(module)


def _patch_filedialog() -> None:
    """Route tkinter.filedialog through the Android file picker when used."""
    try:
        import tkinter.filedialog as filedialog  # type: ignore
        import pymob_easygui as native

        filedialog.askopenfilename = native.fileopenbox
        filedialog.asksaveasfilename = native.filesavebox
        filedialog.askdirectory = native.diropenbox
    except Exception:
        pass


def _reload_bundled_modules() -> None:
    # Reloading gives every Run the same clean state as a fresh interpreter.
    for name in ("cs1graphics", "easygui", "cs1robots", "cs1media"):
        module = sys.modules.get(name)
        if module is None:
            continue
        try:
            importlib.reload(module)
        except Exception:
            # If a reload is impossible, leave the module in place; the runner
            # will still reset the public state below.
            pass


def install() -> None:
    _reset_tk()
    _photo.patch_pillow()
    _reload_bundled_modules()

    import cs1graphics  # noqa: F401
    import easygui
    import cs1robots
    import cs1media

    _patch_cs1graphics(cs1graphics)
    _patch_easygui_module(easygui)
    _patch_cs1robots(cs1robots)
    _patch_cs1media(cs1media)
    _patch_filedialog()

    # Make the same native dialogs available to late imports.
    sys.modules["easygui"] = easygui


def _clean_project_modules(project_dir: str) -> None:
    root = os.path.realpath(project_dir)
    for name, module in list(sys.modules.items()):
        filename = getattr(module, "__file__", None)
        if not filename:
            continue
        try:
            if os.path.realpath(filename).startswith(root + os.sep):
                sys.modules.pop(name, None)
        except Exception:
            continue
    for key in list(sys.path_importer_cache):
        try:
            if os.path.realpath(key).startswith(root + os.sep):
                sys.path_importer_cache.pop(key, None)
        except Exception:
            pass


# ---------------------------------------------------------------------------
# Run lifecycle


def _async_raise(thread_id: int, exception_type) -> bool:
    try:
        import ctypes

        count = ctypes.pythonapi.PyThreadState_SetAsyncExc(
            ctypes.c_ulong(thread_id), ctypes.py_object(exception_type)
        )
        if count == 0:
            return False
        if count > 1:
            ctypes.pythonapi.PyThreadState_SetAsyncExc(ctypes.c_ulong(thread_id), None)
            return False
        return True
    except Exception:
        return False


def stop() -> bool:
    """Ask the script thread to raise KeyboardInterrupt."""
    if _main_thread_id is None:
        return False
    return _async_raise(_main_thread_id, KeyboardInterrupt)


def _prepare_process(project_dir: str, worlds_dir: str, script_path: str) -> None:
    os.environ["PYMOB_PROJECT_DIR"] = project_dir
    os.environ["PYMOB_WORLDS"] = worlds_dir
    os.environ["PYTHONIOENCODING"] = "utf-8"
    sys.dont_write_bytecode = True

    real_project = os.path.realpath(project_dir)
    if real_project not in sys.path:
        sys.path.insert(0, real_project)
    _clean_project_modules(project_dir)

    try:
        os.chdir(project_dir)
    except Exception:
        pass

    sys.argv = [script_path]

    install()
    _bridge.clear_scene()


def _run_script(script_path: str) -> int:
    try:
        runpy.run_path(script_path, run_name="__main__")
        return 0
    except SystemExit as exc:
        code = exc.code
        if code is None or code == 0:
            return 0
        if isinstance(code, str):
            _bridge.post_output(code + "\n", True)
        else:
            _bridge.post_output("Program exited with status %s.\n" % code, True)
        return int(code) if isinstance(code, int) else 1
    except KeyboardInterrupt:
        _bridge.post_output("\nExecution stopped.\n", True)
        return 130
    except BaseException:
        text = traceback.format_exc()
        _bridge.post_output(text, True)
        return 1
    finally:
        pass


def run_file(script_path: str, project_dir: str, worlds_dir: str) -> int:
    """Entry point called by Kotlin on a background thread."""
    global _main_thread_id
    script_path = os.path.abspath(script_path)
    project_dir = os.path.abspath(project_dir)
    worlds_dir = os.path.abspath(worlds_dir)
    _main_thread_id = threading.get_ident()

    old_cwd = os.getcwd()
    old_path = list(sys.path)
    old_argv = list(sys.argv)
    old_stdout, old_stderr, old_stdin = sys.stdout, sys.stderr, sys.stdin

    try:
        sys.stdout = _BridgeWriter(False)
        sys.stderr = _BridgeWriter(True)
        sys.stdin = _NativeStdin()
        _prepare_process(project_dir, worlds_dir, script_path)
        return _run_script(script_path)
    except KeyboardInterrupt:
        _bridge.post_output("\nExecution stopped.\n", True)
        return 130
    except BaseException:
        _bridge.post_output(traceback.format_exc(), True)
        return 1
    finally:
        _main_thread_id = None
        sys.stdout, sys.stderr, sys.stdin = old_stdout, old_stderr, old_stdin
        sys.argv = old_argv
        sys.path[:] = old_path
        try:
            os.chdir(old_cwd)
        except Exception:
            pass
        try:
            _neutralize_robot_scene()
        except Exception:
            pass
        try:
            _clean_project_modules(project_dir)
        except Exception:
            pass
        # Keep the final scene visible; the next Run resets it.
