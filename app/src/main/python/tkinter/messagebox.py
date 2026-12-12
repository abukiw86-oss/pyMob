"""Non-blocking messagebox shim used only when the native bridge is absent."""


def showinfo(title=None, message=None, **options):
    print("[%s] %s" % (title or "Info", message or ""), flush=True)
    return "ok"


def showwarning(title=None, message=None, **options):
    print("[%s] %s" % (title or "Warning", message or ""), flush=True)
    return "ok"


def showerror(title=None, message=None, **options):
    print("[%s] %s" % (title or "Error", message or ""), flush=True)
    return "ok"


def askyesno(title=None, message=None, **options):
    return True


def askokcancel(title=None, message=None, **options):
    return True


def askretrycancel(title=None, message=None, **options):
    return False
