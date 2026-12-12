"""Bridge between the Python teaching runtime and the PyMob Android UI.

The Java class is loaded lazily so the same runtime can be smoke-tested on a
desktop Python installation.
"""

from __future__ import annotations

import json
import sys
import traceback
from typing import Any, Callable

_JavaBridge: Any = None
_JavaBridgeLoaded = False
_LocalOutput: Callable[[str, bool], None] | None = None
_LocalScene: Callable[[str], None] | None = None
_LocalImage: Callable[[str], None] | None = None
_LocalDialog: Callable[[str], str] | None = None


def _load_java_bridge():
    global _JavaBridge, _JavaBridgeLoaded
    if _JavaBridgeLoaded:
        return _JavaBridge
    _JavaBridgeLoaded = True
    try:
        from java import jclass  # type: ignore

        _JavaBridge = jclass("com.example.pyMob.PythonBridge")
    except Exception:
        _JavaBridge = None
    return _JavaBridge


def set_local_sinks(
    output: Callable[[str, bool], None] | None = None,
    scene: Callable[[str], None] | None = None,
    image: Callable[[str], None] | None = None,
    dialog: Callable[[str], str] | None = None,
) -> None:
    """Used by the headless runtime checks; no effect on Android."""
    global _LocalOutput, _LocalScene, _LocalImage, _LocalDialog
    _LocalOutput = output
    _LocalScene = scene
    _LocalImage = image
    _LocalDialog = dialog


def post_output(text: str, error: bool = False) -> None:
    if not text:
        return
    bridge = _load_java_bridge()
    if bridge is not None:
        try:
            bridge.output(str(text), bool(error))
            return
        except Exception:
            pass
    if _LocalOutput is not None:
        _LocalOutput(str(text), bool(error))
        return
    stream = sys.__stderr__ if error else sys.__stdout__
    try:
        stream.write(text)
        stream.flush()
    except Exception:
        pass


def post_scene(scene_json: str) -> None:
    if not scene_json:
        return
    bridge = _load_java_bridge()
    if bridge is not None:
        try:
            bridge.scene(str(scene_json))
            return
        except Exception:
            pass
    if _LocalScene is not None:
        _LocalScene(str(scene_json))


def clear_scene() -> None:
    bridge = _load_java_bridge()
    if bridge is not None:
        try:
            bridge.clearScene()
        except Exception:
            pass


def show_image(title: str, data_url: str, *, wait: bool = True) -> None:
    """Show an image in the app.  For cs1media.show(), wait for the viewer."""
    if wait:
        dialog(
            {
                "kind": "image",
                "title": title or "Picture",
                "message": "",
                "buttons": ["Close"],
                "image": data_url,
            }
        )
        return
    payload = json.dumps({"title": title or "Picture", "image": data_url})
    bridge = _load_java_bridge()
    if bridge is not None:
        try:
            bridge.image(payload)
            return
        except Exception:
            pass
    if _LocalImage is not None:
        _LocalImage(payload)


def dialog(spec: dict[str, Any]) -> dict[str, Any]:
    """Show a blocking native dialog and return its JSON result."""
    try:
        spec_json = json.dumps(spec)
    except Exception:
        return {"cancelled": True}
    bridge = _load_java_bridge()
    raw = None
    if bridge is not None:
        try:
            raw = bridge.dialog(spec_json)
        except Exception:
            raw = None
    elif _LocalDialog is not None:
        try:
            raw = _LocalDialog(spec_json)
        except Exception:
            raw = None
    if raw is None:
        _fallback_dialog(spec)
        return {"cancelled": True}
    try:
        result = json.loads(str(raw))
        if isinstance(result, dict):
            return result
    except Exception:
        pass
    return {"cancelled": True}


def _fallback_dialog(spec: dict[str, Any]) -> None:
    """Best-effort output when running outside Android."""
    kind = spec.get("kind")
    title = spec.get("title") or "Python"
    message = spec.get("message") or ""
    if kind == "message":
        post_output("\n[%s] %s\n" % (title, message), False)
    elif kind == "input":
        post_output("\n[%s] %s\n" % (title, message), False)
        post_output("[input dialog unavailable outside Android]\n", True)
    elif kind == "choice":
        post_output("\n[%s] %s\n" % (title, message), False)


def format_exception(exc: BaseException) -> str:
    return "".join(traceback.format_exception(type(exc), exc, exc.__traceback__))
