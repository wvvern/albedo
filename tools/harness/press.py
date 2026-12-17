"""press.py KEY: presses a key of the keyboard in the game of this X display for 250 ms, as a player does.

The harness starts it inside the hidden display.
"""

import ctypes
import os
import sys
import time

x11, xtest = ctypes.CDLL("libX11.so.6"), ctypes.CDLL("libXtst.so.6")
x11.XOpenDisplay.restype = x11.XDefaultRootWindow.restype = ctypes.c_void_p
x11.XStringToKeysym.restype = ctypes.c_ulong
pointer, window = ctypes.c_void_p, ctypes.c_ulong
display = pointer(x11.XOpenDisplay(os.environ["DISPLAY"].encode()))
root = window(x11.XDefaultRootWindow(display))


def children():
    a, b, found, count = window(), window(), ctypes.POINTER(window)(), ctypes.c_uint()
    x11.XQueryTree(display, root, ctypes.byref(a), ctypes.byref(b), ctypes.byref(found), ctypes.byref(count))
    return [found[i] for i in range(count.value)]


def title(child):
    name = ctypes.c_char_p()
    x11.XFetchName(display, window(child), ctypes.byref(name))
    return name.value or b""


focus, revert = window(), ctypes.c_int()
x11.XGetInputFocus(display, ctypes.byref(focus), ctypes.byref(revert))
games = [child for child in children() if title(child).startswith(b"Minecraft")]
if games and focus.value not in games:
    x11.XSetInputFocus(display, window(games[0]), 1, window(0))
    x11.XSync(display, 0)
    time.sleep(0.2)
code = x11.XKeysymToKeycode(display, window(x11.XStringToKeysym(sys.argv[1].encode())))
for down in (1, 0):
    xtest.XTestFakeKeyEvent(display, code, down, window(0))
    x11.XSync(display, 0)
    time.sleep(0.25)
