"""A small, Android-friendly stand-in for the parts of tkinter used by
cs1graphics.

Only the canvas primitives matter here.  Drawing operations are recorded in
plain Python objects and published as a JSON scene snapshot.  The Compose UI
in the Android app renders that snapshot with Canvas.  No Tk installation is
required on the device.
"""

from __future__ import annotations

import base64
import io
import json
import os
import struct
import sys
import threading
import time
from typing import Any, Callable, Iterable

TkVersion = 8.6
TclVersion = 8.6

# Geometry / option constants used by cs1graphics, easygui and cs1media.
N = "n"
S = "s"
E = "e"
W = "w"
NW = "nw"
NE = "ne"
SW = "sw"
SE = "se"
CENTER = "center"
NORMAL = "normal"
DISABLED = "disabled"
ACTIVE = "active"
HIDDEN = "hidden"
BOTH = "both"
X = "x"
Y = "y"
TOP = "top"
BOTTOM = "bottom"
LEFT = "left"
RIGHT = "right"
YES = "yes"
NO = "no"
TRUE = "true"
FALSE = "false"
NONE = "none"
RIDGE = "ridge"
GROOVE = "groove"
RAISED = "raised"
SUNKEN = "sunken"
FLAT = "flat"
SOLID = "solid"
HORIZONTAL = "horizontal"
VERTICAL = "vertical"
INSERT = "insert"
END = "end"


class TclError(Exception):
    pass


class Tcl:
    def __init__(self, screenName=None, baseName=None, className="Tk", useTk=True, sync=False, use=None):
        self._name = "pymob"

    def call(self, *args, **kwargs):
        return ""


_SCENES_LOCK = threading.RLock()
_WINDOWS: list["_Window"] = []
_CANVASES: list["Canvas"] = []
_SCENE_SINK: Callable[[str], None] | None = None
_LAST_SCENE: str | None = None


def set_scene_sink(sink: Callable[[str], None] | None) -> None:
    """Install the callback used to publish rendered canvas snapshots."""
    global _SCENE_SINK, _LAST_SCENE
    with _SCENES_LOCK:
        _SCENE_SINK = sink
        _LAST_SCENE = None


def reset() -> None:
    """Discard every simulated window and canvas (used between runs)."""
    global _WINDOWS, _CANVASES, _LAST_SCENE
    with _SCENES_LOCK:
        for window in list(_WINDOWS):
            try:
                window._destroyed = True
            except Exception:
                pass
        _WINDOWS = []
        _CANVASES = []
        _LAST_SCENE = None


def _flatten(values: Iterable[Any]) -> list[Any]:
    result: list[Any] = []
    for value in values:
        if isinstance(value, (tuple, list)):
            result.extend(_flatten(value))
        else:
            result.append(value)
    return result


def _numbers(coords: Iterable[Any]) -> list[float]:
    numbers: list[float] = []
    for value in coords:
        try:
            numbers.append(float(value))
        except (TypeError, ValueError):
            numbers.append(0.0)
    return numbers


def _normalize_color(value: Any) -> str | None:
    if value is None:
        return None
    if isinstance(value, (tuple, list)):
        try:
            r, g, b = [int(float(v)) for v in value[:3]]
            return "#%02x%02x%02x" % (max(0, min(255, r)), max(0, min(255, g)), max(0, min(255, b)))
        except Exception:
            return None
    text = str(value).strip()
    if not text:
        return None
    if text.startswith("#"):
        digits = text[1:]
        if len(digits) in (3, 6, 9, 12) and all(c in "0123456789abcdefABCDEF" for c in digits):
            return "#" + digits
        return None
    aliases = {
        "white": "#ffffff",
        "black": "#000000",
        "red": "#ff0000",
        "green": "#00ff00",
        "blue": "#0000ff",
        "gray": "#bebebe",
        "grey": "#bebebe",
        "light gray": "#d3d3d3",
        "light grey": "#d3d3d3",
        "dark red": "#8b0000",
        "yellow": "#ffff00",
        "orange": "#ffa500",
        "transparent": "",
        "systembuttonface": "#d9d9d9",
        "systemwindow": "#ffffff",
    }
    return aliases.get(text.lower(), text)


def _parse_rgb(text: Any) -> tuple[int, int, int, int]:
    color = _normalize_color(text)
    if not color:
        return (0, 0, 0, 0)
    if not color.startswith("#"):
        return (128, 128, 128, 255)
    digits = color[1:]
    try:
        if len(digits) == 3:
            r, g, b = [int(c * 2, 16) for c in digits]
            return (r, g, b, 255)
        if len(digits) == 6:
            return (int(digits[0:2], 16), int(digits[2:4], 16), int(digits[4:6], 16), 255)
        if len(digits) == 9:
            return (int(digits[0:3], 16) >> 4, int(digits[3:6], 16) >> 4, int(digits[6:9], 16) >> 4, 255)
        if len(digits) == 12:
            return (int(digits[0:4], 16) >> 8, int(digits[4:8], 16) >> 8, int(digits[8:12], 16) >> 8, 255)
    except ValueError:
        pass
    return (128, 128, 128, 255)


def _image_size_from_header(data: bytes) -> tuple[int, int] | None:
    """Read dimensions from a PNG when Pillow is unavailable."""
    if data.startswith(b"\x89PNG\r\n\x1a\n") and len(data) >= 24:
        try:
            return struct.unpack(">II", data[16:24])
        except struct.error:
            return None
    if data.startswith(b"GIF") and len(data) >= 10:
        return struct.unpack("<HH", data[6:10])
    return None


try:
    from PIL import Image as _PILImage
except Exception:  # pragma: no cover - Pillow is bundled in the Android build
    _PILImage = None


class PhotoImage:
    """A compact Tk PhotoImage work-alike backed by Pillow when available."""

    _counter = 0

    def __init__(self, name=None, cnf=None, master=None, **kw):
        if isinstance(cnf, dict):
            kw = {**cnf, **kw}
        if isinstance(name, dict):
            kw = {**name, **kw}
            name = None
        PhotoImage._counter += 1
        self.name = str(name or ("pyimage%d" % PhotoImage._counter))
        self.tk = master if isinstance(master, Tk) else _get_root()
        self._pil = None
        self._raw = None
        self._data_url_cache: str | None = None
        self._width = int(kw.get("width", 0) or 0)
        self._height = int(kw.get("height", 0) or 0)

        file_name = kw.get("file")
        data = kw.get("data")
        if file_name:
            with open(file_name, "rb") as stream:
                self._raw = stream.read()
            self._load_pil(self._raw)
        elif data:
            if isinstance(data, str):
                data = data.encode("latin1")
            self._raw = bytes(data)
            self._load_pil(self._raw)
        elif _PILImage is not None and self._width and self._height:
            self._pil = _PILImage.new("RGBA", (self._width, self._height), (0, 0, 0, 0))

    def _load_pil(self, raw: bytes) -> None:
        if _PILImage is None:
            size = _image_size_from_header(raw)
            if size:
                self._width, self._height = size
            return
        try:
            image = _PILImage.open(io.BytesIO(raw))
            image.load()
            self._pil = image.convert("RGBA")
            self._width, self._height = self._pil.size
        except Exception:
            size = _image_size_from_header(raw)
            if size:
                self._width, self._height = size

    def _invalidate(self) -> None:
        self._data_url_cache = None

    def width(self) -> int:
        return int(self._width)

    def height(self) -> int:
        return int(self._height)

    def get(self, x, y):
        if self._pil is None:
            return (0, 0, 0, 0)
        try:
            return self._pil.getpixel((int(x), int(y)))
        except Exception:
            return (0, 0, 0, 0)

    def blank(self) -> None:
        if _PILImage is not None:
            self._pil = _PILImage.new("RGBA", (self._width, self._height), (0, 0, 0, 0))
            self._invalidate()

    def put(self, data, to=None):
        if _PILImage is None or self._pil is None:
            return
        target = self._normalize_to(to)
        if target is None:
            return
        flat_to = _flatten(to if isinstance(to, (tuple, list)) else [to]) if to is not None else []
        if isinstance(data, str) and len(flat_to) == 2:
            # Tk treats a scalar colour at (x, y) as a single-pixel write.
            x0, y0 = int(float(flat_to[0])), int(float(flat_to[1]))
            x1, y1 = x0 + 1, y0 + 1
        elif isinstance(data, (list, tuple)) and len(flat_to) == 2:
            rows = list(data)
            height = len(rows)
            width = len(rows[0]) if rows and isinstance(rows[0], (list, tuple)) else 1
            x0, y0 = int(float(flat_to[0])), int(float(flat_to[1]))
            x1, y1 = x0 + width, y0 + height
        else:
            x0, y0, x1, y1 = target
        if isinstance(data, str):
            color = _parse_rgb(data)
            for y in range(y0, y1):
                for x in range(x0, x1):
                    if 0 <= x < self._width and 0 <= y < self._height:
                        self._pil.putpixel((x, y), color)
        elif isinstance(data, (list, tuple)):
            rows = list(data)
            for y, row in enumerate(rows):
                if isinstance(row, (str, tuple)):
                    row = [row]
                for x, color in enumerate(row):
                    if x0 + x < self._width and y0 + y < self._height:
                        self._pil.putpixel((x0 + x, y0 + y), _parse_rgb(color))
        self._invalidate()

    def _normalize_to(self, to):
        if to is None:
            return (0, 0, self._width, self._height)
        values = [int(float(v)) for v in _flatten(to if isinstance(to, (tuple, list)) else [to])]
        if len(values) == 1:
            return (values[0], values[0], self._width, self._height)
        if len(values) == 2:
            return (values[0], values[1], self._width, self._height)
        if len(values) >= 4:
            return (values[0], values[1], values[2], values[3])
        return None

    def data_url(self) -> str | None:
        if self._data_url_cache is not None:
            return self._data_url_cache
        if self._pil is None and not self._raw:
            return None
        try:
            if self._pil is not None:
                buffer = io.BytesIO()
                self._pil.save(buffer, format="PNG")
                raw = buffer.getvalue()
            else:
                raw = self._raw
            self._data_url_cache = "data:image/png;base64," + base64.b64encode(raw).decode("ascii")
        except Exception:
            self._data_url_cache = None
        return self._data_url_cache

    def __str__(self) -> str:
        return self.name


class _Window:
    def __init__(self, master=None, cnf=None, **kw):
        self._title = "Tk"
        self._visible = True
        self._destroyed = False
        self._width = 640
        self._height = 480
        self._background = "#d9d9d9"
        with _SCENES_LOCK:
            _WINDOWS.append(self)

    def title(self, text=None):
        if text is not None:
            self._title = str(text)
        return self._title

    def protocol(self, *args, **kwargs):
        return None

    def iconname(self, *args, **kwargs):
        return None

    def resizable(self, *args, **kwargs):
        return None

    def withdraw(self):
        self._visible = False

    def deiconify(self):
        self._visible = True

    def state(self, *args, **kwargs):
        return "normal" if self._visible else "withdrawn"

    def geometry(self, *args, **kwargs):
        return "%dx%d" % (self._width, self._height)

    def minsize(self, *args, **kwargs):
        return None

    def maxsize(self):
        return (1080, 1920)

    def config(self, cnf=None, **kw):
        if isinstance(cnf, dict):
            kw = {**cnf, **kw}
        if "bg" in kw or "background" in kw:
            self._background = _normalize_color(kw.get("bg", kw.get("background"))) or self._background
        if "width" in kw:
            try:
                self._width = int(float(kw["width"]))
            except Exception:
                pass
        if "height" in kw:
            try:
                self._height = int(float(kw["height"]))
            except Exception:
                pass

    configure = config

    def destroy(self):
        self._destroyed = True
        self._visible = False
        with _SCENES_LOCK:
            if self in _WINDOWS:
                _WINDOWS.remove(self)

    def quit(self, *args, **kwargs):
        self._visible = False

    def bell(self, *args, **kwargs):
        return None

    def focus_force(self, *args, **kwargs):
        return None

    def wait_window(self, *args, **kwargs):
        return None

    def after(self, delay, callback=None, *args):
        if callback:
            timer = threading.Timer(max(0, int(delay)) / 1000.0, callback, args)
            timer.daemon = True
            timer.start()
        return None

    def update(self):
        _publish_scene()

    def update_idletasks(self):
        _publish_scene()

    def mainloop(self, n=0):
        # Widgets are simulated by the Compose UI.  Do not block the Python
        # thread; the app remains responsive and scripts can finish cleanly.
        _publish_scene()
        return None

    def winfo_screenwidth(self):
        return 1080

    def winfo_screenheight(self):
        return 1920

    def winfo_width(self):
        return self._width

    def winfo_height(self):
        return self._height

    def tk(self):
        return None


class Tk(_Window):
    def __init__(self, *args, **kwargs):
        super().__init__()
        self._title = "Tk"
        self.withdraw()

    def call(self, *args, **kwargs):
        return ""

    def interpaddr(self):
        return 0


class Toplevel(_Window):
    pass


class Canvas(_Window):
    def __init__(self, master=None, cnf=None, **kw):
        if isinstance(cnf, dict):
            kw = {**cnf, **kw}
        if isinstance(master, dict):
            kw = {**master, **kw}
            master = None
        self._master = master
        self._items: dict[str, dict[str, Any]] = {}
        self._order: list[str] = []
        self._next_id = 1
        self._canvas_width = int(float(kw.get("width", 200) or 200))
        self._canvas_height = int(float(kw.get("height", 200) or 200))
        self._background = _normalize_color(kw.get("background", kw.get("bg", "#d9d9d9"))) or "#d9d9d9"
        self._title = getattr(master, "_title", "Graphics")
        self._visible = getattr(master, "_visible", True)
        self._bindings: dict[str, Any] = {}
        with _SCENES_LOCK:
            _CANVASES.append(self)

    def _new_id(self) -> str:
        value = "item%d" % self._next_id
        self._next_id += 1
        return value

    def _add(self, kind: str, coords, options: dict[str, Any]) -> str:
        item_id = self._new_id()
        item = {"kind": kind, "coords": _numbers(coords)}
        item.update({str(k).replace("_", " "): v for k, v in options.items() if v is not None})
        if kind == "image":
            image = options.get("image")
            if image is not None:
                item["image"] = image
        self._items[item_id] = item
        self._order.append(item_id)
        return item_id

    def create_polygon(self, *coords, **kw):
        return self._add("polygon", _flatten(coords), kw)

    def create_line(self, *coords, **kw):
        return self._add("line", _flatten(coords), kw)

    def create_rectangle(self, *coords, **kw):
        return self._add("rectangle", _flatten(coords), kw)

    def create_oval(self, *coords, **kw):
        return self._add("oval", _flatten(coords), kw)

    def create_text(self, *coords, **kw):
        return self._add("text", _flatten(coords), kw)

    def create_image(self, *coords, **kw):
        return self._add("image", _flatten(coords), kw)

    def itemconfigure(self, item_id, cnf=None, **kw):
        self.itemconfig(item_id, cnf, **kw)

    def itemconfig(self, item_id, cnf=None, **kw):
        if isinstance(cnf, dict):
            kw = {**cnf, **kw}
        item = self._items.get(str(item_id))
        if item is None:
            return
        for key, value in kw.items():
            key = str(key).replace("_", " ")
            item[key] = value
            if key == "image":
                item["image"] = value

    def coords(self, item_id, *args):
        item = self._items.get(str(item_id))
        if item is None:
            return ()
        if args:
            item["coords"] = _numbers(_flatten(args))
            return item["coords"]
        return tuple(item["coords"])

    def delete(self, *item_ids):
        for raw in _flatten(item_ids):
            item_id = str(raw)
            if item_id == "all":
                self._items.clear()
                self._order.clear()
                continue
            self._items.pop(item_id, None)
            if item_id in self._order:
                self._order.remove(item_id)

    def lift(self, item_id, above=None):
        item_id = str(item_id)
        if item_id not in self._order:
            return
        self._order.remove(item_id)
        if above is not None and str(above) in self._order:
            self._order.insert(self._order.index(str(above)) + 1, item_id)
        else:
            self._order.append(item_id)

    tag_raise = lift

    def lower(self, item_id, below=None):
        item_id = str(item_id)
        if item_id not in self._order:
            return
        self._order.remove(item_id)
        if below is not None and str(below) in self._order:
            self._order.insert(self._order.index(str(below)), item_id)
        else:
            self._order.insert(0, item_id)

    tag_lower = lower

    def find_overlapping(self, x1, y1, x2, y2):
        return list(self._order)

    def bbox(self, item_id=None):
        if item_id is None:
            items = self._order
        else:
            items = [str(item_id)]
        if not items:
            return None
        xs: list[float] = []
        ys: list[float] = []
        for key in items:
            item = self._items.get(key)
            if not item:
                continue
            coords = item.get("coords", [])
            xs.extend(coords[0::2])
            ys.extend(coords[1::2])
            if item["kind"] == "text" and len(coords) >= 2:
                size = _font_size(item.get("font", 12))
                text = str(item.get("text", ""))
                xs.extend([coords[0] - len(text) * size * 0.3, coords[0] + len(text) * size * 0.3])
                ys.extend([coords[1] - size * 0.6, coords[1] + size * 0.6])
        if not xs or not ys:
            return None
        return (min(xs), min(ys), max(xs), max(ys))

    def config(self, cnf=None, **kw):
        if isinstance(cnf, dict):
            kw = {**cnf, **kw}
        if "width" in kw:
            try:
                self._canvas_width = int(float(kw["width"]))
            except Exception:
                pass
        if "height" in kw:
            try:
                self._canvas_height = int(float(kw["height"]))
            except Exception:
                pass
        if "background" in kw or "bg" in kw:
            self._background = _normalize_color(kw.get("background", kw.get("bg"))) or self._background
        if "scrollregion" in kw or "xscrollcommand" in kw or "yscrollcommand" in kw:
            return

    configure = config

    def pack(self, *args, **kwargs):
        return None

    def grid(self, *args, **kwargs):
        return None

    def place(self, *args, **kwargs):
        return None

    def bind(self, sequence=None, func=None, add=None):
        self._bindings[str(sequence)] = func

    def unbind(self, sequence, funcid=None):
        self._bindings.pop(str(sequence), None)

    def focus_set(self, *args, **kwargs):
        return None

    def focus_force(self, *args, **kwargs):
        return None

    def postscript(self, *args, **kwargs):
        return None

    def xview(self, *args, **kwargs):
        return None

    def yview(self, *args, **kwargs):
        return None

    def canvasx(self, value):
        return value

    def canvasy(self, value):
        return value

    def winfo_width(self):
        return self._canvas_width

    def winfo_height(self):
        return self._canvas_height

    def destroy(self):
        with _SCENES_LOCK:
            if self in _CANVASES:
                _CANVASES.remove(self)
        super().destroy()


def _font_size(font) -> int:
    if isinstance(font, (tuple, list)):
        try:
            return int(float(font[1]))
        except Exception:
            return 12
    try:
        return int(float(font))
    except Exception:
        return 12


def _font_family(font) -> str:
    if isinstance(font, (tuple, list)) and font:
        return str(font[0])
    return "Helvetica"


_LIGHT_FALLBACKS = {
    "systembuttonface": "#d9d9d9",
    "systemwindow": "#ffffff",
    "white": "#ffffff",
    "black": "#000000",
}


def _color_for_json(value) -> str | None:
    if value is None:
        return None
    text = str(value).strip()
    if not text:
        return None
    if text.startswith("#"):
        return text
    if text.lower() in _LIGHT_FALLBACKS:
        return _LIGHT_FALLBACKS[text.lower()]
    return _normalize_color(text)


def _item_json(item: dict[str, Any]) -> dict[str, Any] | None:
    kind = item["kind"]
    coords = item.get("coords", [])
    result: dict[str, Any] = {"type": kind}
    if kind in ("polygon", "line", "rectangle", "oval"):
        if len(coords) < 2:
            return None
        result["coords"] = coords
        result["fill"] = _color_for_json(item.get("fill"))
        result["outline"] = _color_for_json(item.get("outline"))
        result["width"] = float(item.get("width", 1) or 0)
        result["smooth"] = bool(item.get("smooth", False))
        if item.get("arrow"):
            result["arrow"] = str(item.get("arrow"))
        if kind == "rectangle":
            result["type"] = "rectangle"
        elif kind == "oval":
            result["type"] = "oval"
        return result
    if kind == "text":
        if len(coords) < 2:
            return None
        font = item.get("font", ("Helvetica", 12, "normal"))
        result.update(
            {
                "type": "text",
                "x": coords[0],
                "y": coords[1],
                "text": str(item.get("text", "")),
                "fill": _color_for_json(item.get("fill")) or "#000000",
                "fontSize": _font_size(font),
                "fontFamily": _font_family(font),
                "anchor": str(item.get("anchor", "center")),
                "justify": str(item.get("justify", "left")),
            }
        )
        return result
    if kind == "image":
        if len(coords) < 2:
            return None
        image = item.get("image")
        data_url = image.data_url() if hasattr(image, "data_url") else None
        if not data_url:
            return None
        result.update(
            {
                "type": "image",
                "x": coords[0],
                "y": coords[1],
                "anchor": str(item.get("anchor", "center")),
                "data": data_url,
                "width": image.width() if hasattr(image, "width") else 0,
                "height": image.height() if hasattr(image, "height") else 0,
            }
        )
        return result
    return None


def _scene_for_canvas(canvas: Canvas) -> dict[str, Any]:
    master = canvas._master
    title = getattr(master, "_title", None) or canvas._title
    visible = getattr(master, "_visible", True) if master is not None else True
    if not visible:
        return {}
    items = []
    for item_id in canvas._order:
        item = canvas._items.get(item_id)
        if not item:
            continue
        encoded = _item_json(item)
        if encoded:
            items.append(encoded)
    return {
        "id": id(canvas),
        "title": str(title),
        "width": canvas._canvas_width,
        "height": canvas._canvas_height,
        "background": canvas._background,
        "items": items,
    }


def _publish_scene() -> None:
    global _LAST_SCENE
    with _SCENES_LOCK:
        scenes = []
        for canvas in _CANVASES:
            master = canvas._master
            if master is not None and not getattr(master, "_visible", True):
                continue
            if getattr(canvas, "_destroyed", False):
                continue
            scene = _scene_for_canvas(canvas)
            if scene:
                scenes.append(scene)
        if not scenes and _LAST_SCENE is None:
            return
        payload = json.dumps({"scenes": scenes}, separators=(",", ":"))
        if payload == _LAST_SCENE:
            return
        _LAST_SCENE = payload
        sink = _SCENE_SINK
    if sink is not None:
        try:
            sink(payload)
        except Exception:
            pass


def _get_root() -> Tk | None:
    for window in reversed(_WINDOWS):
        if isinstance(window, Tk):
            return window
    return None


# A few widget shells keep older libraries (notably easygui) importable.
# Their calls are replaced by the app's native dialog layer at runtime.
class Widget:
    def __init__(self, master=None, cnf=None, **kw):
        self.master = master

    def pack(self, *args, **kwargs):
        return None

    def grid(self, *args, **kwargs):
        return None

    def place(self, *args, **kwargs):
        return None

    def config(self, cnf=None, **kw):
        return None

    configure = config

    def bind(self, *args, **kwargs):
        return None

    def focus_set(self, *args, **kwargs):
        return None

    def destroy(self):
        return None


class Frame(Widget):
    pass


class Label(Widget):
    pass


class Message(Widget):
    pass


class Button(Widget):
    pass


class Entry(Widget):
    pass


class Text(Widget):
    pass


class Listbox(Widget):
    pass


class Scrollbar(Widget):
    pass


class Menu(Widget):
    def add_command(self, *args, **kwargs):
        return None

    def add_cascade(self, *args, **kwargs):
        return None

    def add_separator(self, *args, **kwargs):
        return None


class StringVar:
    def __init__(self, value=""):
        self._value = value

    def get(self):
        return self._value

    def set(self, value):
        self._value = value


class IntVar(StringVar):
    pass


class BooleanVar(StringVar):
    pass


class DoubleVar(StringVar):
    pass


class PhotoImageWidget(PhotoImage):
    pass


def mainloop(*args, **kwargs):
    return None


def update(*args, **kwargs):
    _publish_scene()


def update_idletasks(*args, **kwargs):
    _publish_scene()


def _noop(*args, **kwargs):
    return None


def __getattr__(name):
    # Keep the wildcard import in easygui happy without pretending to provide
    # a functional widget toolkit.
    if name.startswith("__"):
        raise AttributeError(name)
    return _noop
