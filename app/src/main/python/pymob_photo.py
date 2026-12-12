"""PIL.ImageTk replacement used by cs1graphics on Android.

Pillow's stock PhotoImage talks to a native Tk interpreter.  cs1graphics only
needs an in-memory image wrapper which can be drawn by the Compose scene
renderer, so this class keeps the same small public surface and stores a PNG
data URL for the UI.
"""

from __future__ import annotations

import io

from PIL import Image as _Image
from tkinter import PhotoImage as _TkPhotoImage


class PhotoImage(_TkPhotoImage):
    def __init__(self, image=None, size=None, **kw):
        if image is None:
            super().__init__(**kw)
            return
        if isinstance(image, str):
            if size is None:
                raise ValueError("If first argument is mode, size is required")
            mode = image.upper()
            if mode not in ("1", "L", "RGB", "RGBA"):
                mode = "RGBA"
            width, height = size
            super().__init__(width=width, height=height)
            self._pil = _Image.new(mode, (int(width), int(height)))
            self._pil = self._pil.convert("RGBA")
            return
        try:
            converted = image.convert("RGBA")
        except Exception:
            converted = image
        super().__init__(width=converted.width, height=converted.height)
        self._pil = converted.copy()
        self._width, self._height = self._pil.size
        self._invalidate()

    def paste(self, image):
        if image is None:
            return
        self._pil = image.convert("RGBA")
        self._width, self._height = self._pil.size
        self._invalidate()

    @classmethod
    def from_pil(cls, image):
        return cls(image)


def patch_pillow() -> None:
    """Install the Android PhotoImage class into PIL.ImageTk."""
    try:
        from PIL import ImageTk  # type: ignore

        ImageTk.PhotoImage = PhotoImage
    except Exception:
        pass


def pil_to_png_data_url(image) -> str:
    buffer = io.BytesIO()
    image.save(buffer, format="PNG")
    import base64

    return "data:image/png;base64," + base64.b64encode(buffer.getvalue()).decode("ascii")
