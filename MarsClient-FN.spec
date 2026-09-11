# -*- mode: python ; coding: utf-8 -*-

EXCLUDES = [
    "ssl",
    "webbrowser",
    "hashlib",
    "_hashlib",
    "unittest",
    "test",
    "pydoc",
    "doctest",
    "difflib",
    "email",
    "html",
    "http",
    "urllib",
    "xml",
    "xmlrpc",
    "asyncio",
    "multiprocessing",
    "concurrent",
    "sqlite3",
    "curses",
    "readline",
    "pdb",
    "ftplib",
    "poplib",
    "imaplib",
    "nntplib",
    "smtplib",
    "telnetlib",
    "socketserver",
    "tkinter.test",
    "tkinter.scrolledtext",
    "idlelib",
    "lib2to3",
]

KEEP_ENCODINGS = {"ascii.enc", "cp1252.enc", "utf-8.enc", "iso8859-1.enc"}


def trim_datas(datas):
    trimmed = []
    for dest, src, kind in datas:
        norm = dest.replace("\\", "/").lower()
        if "/encoding/" in norm:
            if norm.rsplit("/", 1)[-1] not in KEEP_ENCODINGS:
                continue
        if "/tzdata/" in norm or "/msgs/" in norm:
            continue
        trimmed.append((dest, src, kind))
    return trimmed


a = Analysis(
    [r"C:\Users\Sigma\Downloads\CheatCLientrarsmp-MarsClient-MadebyMars-MadeByHim.py"],
    pathex=[],
    binaries=[],
    datas=[],
    hiddenimports=[],
    hookspath=[],
    hooksconfig={},
    runtime_hooks=[],
    excludes=EXCLUDES,
    noarchive=False,
    optimize=2,
)
a.datas = trim_datas(a.datas)

pyz = PYZ(a.pure)

exe = EXE(
    pyz,
    a.scripts,
    a.binaries,
    a.datas,
    [],
    name="MarsClient-FN",
    debug=False,
    bootloader_ignore_signals=False,
    strip=True,
    upx=True,
    upx_exclude=[],
    runtime_tmpdir=None,
    console=False,
    disable_windowed_traceback=False,
    argv_emulation=False,
    target_arch=None,
    codesign_identity=None,
    entitlements_file=None,
)
