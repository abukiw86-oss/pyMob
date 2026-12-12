"""Native-dialog replacements for the parts of easygui used by the course
modules.  The public API follows easygui 0.83 closely enough for student
programs, while the dialogs are rendered by PyMob's Compose UI.
"""

from __future__ import annotations

import os
import sys
from typing import Iterable

import pymob_bridge as _bridge


def _result(spec):
    return _bridge.dialog(spec)


def _button_box(msg="", title=" ", choices=("Button1", "Button2", "Button3"), image=None):
    choices = [str(choice) for choice in choices] or ["OK"]
    result = _result(
        {
            "kind": "message",
            "title": str(title or " "),
            "message": str(msg or ""),
            "buttons": choices,
        }
    )
    button = result.get("button")
    return button if button in choices else choices[0]


def msgbox(msg="(Your message goes here)", title=" ", ok_button="OK", image=None):
    return _button_box(msg, title, [ok_button], image)


def buttonbox(msg="", title=" ", choices=("Button1", "Button2", "Button3"), image=None):
    return _button_box(msg, title, choices, image)


def boolbox(msg="Shall I continue?", title=" ", choices=("Yes", "No"), image=None):
    return 1 if _button_box(msg, title, choices, image) == choices[0] else 0


def ynbox(msg="Shall I continue?", title=" ", choices=("Yes", "No"), image=None):
    return boolbox(msg, title, choices, image)


def ccbox(msg="Shall I continue?", title=" ", choices=("Continue", "Cancel"), image=None):
    return boolbox(msg, title, choices, image)


def indexbox(msg="Shall I continue?", title=" ", choices=("Yes", "No"), image=None):
    reply = _button_box(msg, title, choices, image)
    try:
        return list(choices).index(reply)
    except ValueError:
        return -1


def integerbox(msg="", title=" ", default="", argLowerBound=0, argUpperBound=99, **kwargs):
    lower = kwargs.get("lowerbound", kwargs.get("lower", argLowerBound))
    upper = kwargs.get("upperbound", kwargs.get("upper", argUpperBound))
    value = default or ""
    while True:
        result = _result(
            {
                "kind": "input",
                "title": title or " ",
                "message": msg or "",
                "default": str(value),
                "password": False,
                "buttons": ["OK", "Cancel"],
            }
        )
        if result.get("cancelled"):
            return None
        text = result.get("value", "")
        try:
            number = int(text)
        except (TypeError, ValueError):
            value = text
            _bridge.post_output("\nPlease enter a whole number.\n", True)
            continue
        if lower is not None and number < int(lower):
            value = text
            _bridge.post_output("\nNumber is below the allowed range.\n", True)
            continue
        if upper is not None and number > int(upper):
            value = text
            _bridge.post_output("\nNumber is above the allowed range.\n", True)
            continue
        return number


def enterbox(msg="Enter something.", title=" ", default="", strip=True, **kwargs):
    result = _result(
        {
            "kind": "input",
            "title": title or " ",
            "message": msg or "",
            "default": str(default or ""),
            "password": False,
            "buttons": ["OK", "Cancel"],
        }
    )
    if result.get("cancelled"):
        return None
    value = str(result.get("value", ""))
    return value.strip() if strip else value


def passwordbox(msg="Enter your password.", title=" ", default="", **kwargs):
    result = _result(
        {
            "kind": "input",
            "title": title or " ",
            "message": msg or "",
            "default": str(default or ""),
            "password": True,
            "buttons": ["OK", "Cancel"],
        }
    )
    if result.get("cancelled"):
        return None
    return str(result.get("value", ""))


def multenterbox(msg="Fill in values for the fields.", title=" ", fields=(), values=()):
    fields = [str(field) for field in fields]
    values = list(values or [])
    entered = []
    for index, field in enumerate(fields):
        default = str(values[index]) if index < len(values) else ""
        value = enterbox("%s\n\n%s" % (msg, field), title, default, strip=False)
        if value is None:
            return None
        entered.append(value)
    return entered


def multpasswordbox(msg="Fill in values for the fields.", title=" ", fields=(), values=()):
    fields = [str(field) for field in fields]
    values = list(values or [])
    entered = []
    for index, field in enumerate(fields):
        default = str(values[index]) if index < len(values) else ""
        value = passwordbox("%s\n\n%s" % (msg, field), title, default)
        if value is None:
            return None
        entered.append(value)
    return entered


def choicebox(msg="Pick something.", title=" ", choices=(), buttons=(), **kwargs):
    choices = [str(choice) for choice in choices]
    if not choices:
        return None
    result = _result(
        {
            "kind": "choice",
            "title": title or " ",
            "message": msg or "",
            "choices": choices,
            "multiple": False,
            "buttons": ["OK", "Cancel"],
        }
    )
    if result.get("cancelled"):
        return None
    value = result.get("value")
    return value if value in choices else choices[0]


def multchoicebox(msg="Pick as many items as you like.", title=" ", choices=(), **kwargs):
    choices = [str(choice) for choice in choices]
    if not choices:
        return None
    result = _result(
        {
            "kind": "choice",
            "title": title or " ",
            "message": msg or "",
            "choices": choices,
            "multiple": True,
            "buttons": ["OK", "Cancel"],
        }
    )
    if result.get("cancelled"):
        return None
    values = result.get("values")
    if isinstance(values, list):
        return [str(value) for value in values]
    value = result.get("value")
    return [value] if value is not None else []


def textbox(msg="", title=" ", text="", codebox=0):
    _bridge.dialog(
        {
            "kind": "message",
            "title": title or " ",
            "message": (str(msg or "") + "\n\n" + str(text or "")).strip(),
            "buttons": ["OK"],
        }
    )
    return None


def codebox(msg="", title=" ", text=""):
    return textbox(msg, title, text, codebox=1)


def _file_choices(extensions=None):
    root = os.getcwd()
    found = []
    for current, dirs, files in os.walk(root):
        dirs[:] = sorted(d for d in dirs if not d.startswith(".") and d != "__pycache__")[:80]
        for name in sorted(files):
            if name.startswith("."):
                continue
            if extensions and not any(name.lower().endswith(ext.lower()) for ext in extensions):
                continue
            relative = os.path.relpath(os.path.join(current, name), root)
            found.append(relative.replace(os.sep, "/"))
            if len(found) >= 400:
                return found
    return found


def _extensions_from_args(*args, **kwargs):
    candidates = list(args) + list(kwargs.values())
    extensions = []
    for value in candidates:
        if isinstance(value, (list, tuple)):
            for item in value:
                if isinstance(item, str) and item.strip().startswith("*."):
                    extensions.append(item.strip().lstrip("*"))
                elif isinstance(item, (list, tuple)):
                    for nested in item:
                        if isinstance(nested, str) and nested.strip().startswith("*."):
                            extensions.append(nested.strip().lstrip("*"))
    return extensions or None


def fileopenbox(msg=None, title=None, default=None, *args, **kwargs):
    extensions = _extensions_from_args(args, kwargs)
    choices = _file_choices(extensions)
    if not choices:
        return None
    result = _result(
        {
            "kind": "choice",
            "title": str(title or "Open file"),
            "message": str(msg or "Choose a file"),
            "choices": choices,
            "multiple": False,
            "buttons": ["Open", "Cancel"],
        }
    )
    if result.get("cancelled"):
        return None
    value = result.get("value")
    if value not in choices:
        return None
    return os.path.normpath(str(value))


def filesavebox(msg=None, title=None, default=None, *args, **kwargs):
    result = _result(
        {
            "kind": "input",
            "title": str(title or "Save file"),
            "message": str(msg or "Enter a file name"),
            "default": str(default or "untitled.py"),
            "password": False,
            "buttons": ["Save", "Cancel"],
        }
    )
    if result.get("cancelled"):
        return None
    value = str(result.get("value", "")).strip()
    return os.path.normpath(value) if value else None


def diropenbox(msg=None, title=None, default=None, **kwargs):
    return os.getcwd()


def exceptionbox(msg=None, title=None):
    detail = ""
    try:
        import traceback

        detail = traceback.format_exc()
    except Exception:
        pass
    _bridge.dialog(
        {
            "kind": "message",
            "title": str(title or "Exception"),
            "message": (str(msg or "") + "\n\n" + detail).strip(),
            "buttons": ["Close"],
        }
    )
    return None


def abouteasygui():
    _bridge.dialog(
        {
            "kind": "message",
            "title": "About dialogs",
            "message": "PyMob uses native Android dialogs for the easygui API.",
            "buttons": ["OK"],
        }
    )
    return None


def denyWindowManagerClose():
    return None


def _test():
    msgbox("PyMob dialogs are working.")


def patch_easygui(module) -> None:
    """Replace the Tk-backed dialog functions with native ones."""
    replacements = {
        "msgbox": msgbox,
        "buttonbox": buttonbox,
        "boolbox": boolbox,
        "ynbox": ynbox,
        "ccbox": ccbox,
        "indexbox": indexbox,
        "integerbox": integerbox,
        "enterbox": enterbox,
        "passwordbox": passwordbox,
        "multenterbox": multenterbox,
        "multpasswordbox": multpasswordbox,
        "choicebox": choicebox,
        "multchoicebox": multchoicebox,
        "textbox": textbox,
        "codebox": codebox,
        "fileopenbox": fileopenbox,
        "filesavebox": filesavebox,
        "diropenbox": diropenbox,
        "exceptionbox": exceptionbox,
        "abouteasygui": abouteasygui,
        "denyWindowManagerClose": denyWindowManagerClose,
    }
    for name, function in replacements.items():
        setattr(module, name, function)
