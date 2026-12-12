"""Color chooser shim.  The Android runtime replaces this with a native dialog."""


def askcolor(color=None, **options):
    # The fallback mirrors Tk's return shape: (rgb-tuple, "#rrggbb").
    if isinstance(color, (tuple, list)) and len(color) >= 3:
        rgb = tuple(int(v) for v in color[:3])
    else:
        rgb = (24, 160, 120)
    return rgb, "#%02x%02x%02x" % rgb
