#!/usr/bin/env python3
"""Build Feather server-list background (1009x202) and Minecraft server-icon (64x64)."""
from __future__ import annotations

import os
import sys
from pathlib import Path

from PIL import Image, ImageFilter, ImageOps

ROOT = Path(__file__).resolve().parents[1]
ASSETS = Path(
    os.environ.get(
        "BRANDING_ASSETS",
        r"C:\Users\Sigma\.cursor\projects\c-Users-Sigma-Downloads-RarUtils-main\assets",
    )
)
OUT_DIR = Path(os.environ.get("BRANDING_OUT", "/tmp" if os.name != "nt" else str(ROOT / "build" / "branding")))

TARGET_W, TARGET_H = 1009, 202
ICON_SIZE = 64
BLUR_RADIUS = 5.5
SUPERSAMPLE = 2.0
SCALE_MULTIPLIER = 1.0
BRIGHTNESS = 0.90


def resolve_asset(name_fragment: str) -> Path:
    matches = [
        p for p in ASSETS.glob(f"*{name_fragment}*")
        if p.is_file()
    ]
    matches.sort(key=lambda p: p.stat().st_mtime, reverse=True)
    if not matches:
        raise FileNotFoundError(f"No asset matching {name_fragment!r} in {ASSETS}")
    return matches[0]


def build_background(src: Path, dest: Path) -> None:
    img = Image.open(src).convert("RGB")
    work_w = round(TARGET_W * SUPERSAMPLE)
    work_h = round(TARGET_H * SUPERSAMPLE)
    scale = max(work_w / img.width, work_h / img.height) * SCALE_MULTIPLIER
    resized = img.resize(
        (max(1, round(img.width * scale)), max(1, round(img.height * scale))),
        Image.Resampling.LANCZOS,
    )
    left = (resized.width - work_w) // 2
    top = max(0, (resized.height - work_h) // 2)
    banner = resized.crop((left, top, left + work_w, top + work_h))
    banner = banner.filter(ImageFilter.GaussianBlur(radius=BLUR_RADIUS))
    if BRIGHTNESS < 0.999:
        banner = Image.eval(banner, lambda px: int(px * BRIGHTNESS))
    banner = banner.resize((TARGET_W, TARGET_H), Image.Resampling.LANCZOS)
    dest.parent.mkdir(parents=True, exist_ok=True)
    banner.save(dest, "PNG", optimize=True, compress_level=6)
    size = dest.stat().st_size
    if size > 512 * 1024:
        banner.save(dest, "PNG", optimize=True, compress_level=9)
        size = dest.stat().st_size
    print(f"background: {banner.size} -> {dest} ({size} bytes)")


def build_icon(src: Path, dest: Path) -> None:
    img = Image.open(src).convert("RGBA")
    pixels = img.load()
    w, h = img.size
    for y in range(h):
        for x in range(w):
            r, g, b, a = pixels[x, y]
            if r < 42 and g < 42 and b < 42:
                pixels[x, y] = (r, g, b, 0)
    bbox = img.getbbox()
    if bbox:
        img = img.crop(bbox)
    img = ImageOps.contain(img, (ICON_SIZE, ICON_SIZE), Image.Resampling.LANCZOS)
    canvas = Image.new("RGBA", (ICON_SIZE, ICON_SIZE), (0, 0, 0, 0))
    ox = (ICON_SIZE - img.width) // 2
    oy = (ICON_SIZE - img.height) // 2
    canvas.paste(img, (ox, oy), img)
    dest.parent.mkdir(parents=True, exist_ok=True)
    canvas.save(dest, "PNG", optimize=True)
    print(f"icon: {canvas.size} -> {dest} ({dest.stat().st_size} bytes)")


def resolve_icon_source() -> Path:
    for fragment in ("ChatGPT_Image_Jun_2", "rarsmp-logo-source"):
        try:
            return resolve_asset(fragment)
        except FileNotFoundError:
            continue
    raise FileNotFoundError(f"No logo source in {ASSETS}")


def main() -> int:
    try:
        bg_src = resolve_asset("2026-07-06_14.06.33")
        icon_src = resolve_icon_source()
    except FileNotFoundError as ex:
        print(ex, file=sys.stderr)
        return 1
    build_background(bg_src, OUT_DIR / "server-background.png")
    build_icon(icon_src, OUT_DIR / "server-icon.png")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
