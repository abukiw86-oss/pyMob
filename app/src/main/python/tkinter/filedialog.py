"""File dialog shim.  PyMob supplies its own native file picker instead."""

from . import TclError


def _unavailable(*args, **kwargs):
    return ""


askopenfilename = _unavailable
askopenfilenames = _unavailable
asksaveasfilename = _unavailable
askdirectory = _unavailable
