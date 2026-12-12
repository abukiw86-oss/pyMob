"""Minimal font helper for code which imports tkinter.font."""


class Font:
    def __init__(self, root=None, font=None, name=None, exists=False, **options):
        self.root = root
        self.name = name or "TkDefaultFont"
        self._options = dict(options)
        if isinstance(font, Font):
            self._options.update(font.actual())
        elif isinstance(font, (tuple, list)):
            if len(font) >= 2:
                self._options["family"] = font[0]
                self._options["size"] = font[1]
        elif isinstance(font, str) and font:
            self._options["family"] = font

    def actual(self, option=None, **kwargs):
        values = {
            "family": self._options.get("family", "Helvetica"),
            "size": int(self._options.get("size", 12)),
            "weight": self._options.get("weight", "normal"),
            "slant": self._options.get("slant", "roman"),
            "underline": 0,
            "overstrike": 0,
        }
        if option:
            return values.get(option)
        return values

    def configure(self, **kwargs):
        self._options.update(kwargs)

    config = configure

    def cget(self, key):
        return self._options.get(key, self.actual().get(key))

    def measure(self, text):
        return int(len(str(text)) * self.actual()["size"] * 0.6)

    def metrics(self, option=None):
        size = self.actual()["size"]
        values = {"ascent": int(size * 0.8), "descent": int(size * 0.2), "linespace": int(size * 1.2)}
        return values.get(option) if option else values
