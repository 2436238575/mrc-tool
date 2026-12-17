"""Build an Android adaptive-icon foreground from a square avatar or a full-body sprite.

Usage:
    python tools/process_icon.py <source-image> <output-dir> [--mode avatar|sprite]

Adaptive icon geometry: the 108dp layer has a 72dp visible viewport in the centre, so
previews crop the central 2/3 before applying the launcher mask. The source image is
treated as untrusted input; this script only decodes it with Pillow.
"""

from __future__ import annotations

import argparse
from collections import deque
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

CANVAS_SIZE = 432
VIEWPORT_RATIO = 2 / 3  # 72dp visible area of the 108dp adaptive-icon layer


def background_mask(rgb: np.ndarray, threshold: int = 232) -> np.ndarray:
    """Flood-fill near-white pixels connected to the image border."""
    height, width, _ = rgb.shape
    near_white = (
        (rgb.min(axis=2) >= threshold)
        & ((rgb.max(axis=2).astype(np.int16) - rgb.min(axis=2).astype(np.int16)) <= 18)
    )
    visited = np.zeros((height, width), dtype=bool)
    queue: deque[tuple[int, int]] = deque()

    def push(y: int, x: int) -> None:
        if near_white[y, x] and not visited[y, x]:
            visited[y, x] = True
            queue.append((y, x))

    for x in range(width):
        push(0, x)
        push(height - 1, x)
    for y in range(height):
        push(y, 0)
        push(y, width - 1)

    while queue:
        y, x = queue.popleft()
        if y > 0:
            push(y - 1, x)
        if y + 1 < height:
            push(y + 1, x)
        if x > 0:
            push(y, x - 1)
        if x + 1 < width:
            push(y, x + 1)

    return visited


def cutout(source: Path) -> Image.Image:
    image = Image.open(source).convert("RGB")
    rgb = np.asarray(image)
    background = background_mask(rgb)

    alpha = np.where(background, 0, 255).astype(np.uint8)
    # Erode by ~2px to cut away the anti-aliased white sticker outline, then soften.
    alpha_image = (
        Image.fromarray(alpha, "L")
        .filter(ImageFilter.MinFilter(5))
        .filter(ImageFilter.GaussianBlur(0.9))
    )

    rgba = image.convert("RGBA")
    rgba.putalpha(alpha_image)
    return rgba.crop(rgba.getbbox())


def load_avatar_source(source: Path) -> Image.Image:
    """Transparent avatars are used as-is; opaque ones get their white background removed."""
    image = Image.open(source).convert("RGBA")
    alpha = np.asarray(image.getchannel("A"))
    if alpha.min() < 250:
        return image
    return cutout(source)


def build_avatar_foreground(
    image: Image.Image,
    canvas_size: int = CANVAS_SIZE,
    overscan: int = 0,
) -> Image.Image:
    """Fill the 72dp visible viewport with the square avatar (whole image, circular-crop ready)."""
    viewport = round(canvas_size * VIEWPORT_RATIO) + overscan
    scale = viewport / max(image.width, image.height)
    resized = image.resize(
        (max(1, round(image.width * scale)), max(1, round(image.height * scale))),
        Image.Resampling.LANCZOS,
    )
    canvas = Image.new("RGBA", (canvas_size, canvas_size), (0, 0, 0, 0))
    canvas.alpha_composite(
        resized,
        ((canvas_size - resized.width) // 2, (canvas_size - resized.height) // 2),
    )
    return canvas


def build_sprite_foreground(
    cut: Image.Image,
    canvas_size: int = CANVAS_SIZE,
    safe_ratio: float = 0.62,
    offset_x: int = 0,
    offset_y: int = 0,
) -> Image.Image:
    target = int(canvas_size * safe_ratio)
    scale = target / max(cut.width, cut.height)
    resized = cut.resize(
        (max(1, round(cut.width * scale)), max(1, round(cut.height * scale))),
        Image.Resampling.LANCZOS,
    )

    # 按 alpha 质心而不是外接框居中：右侧耳机天线拉长了外接框，按质心可避免
    # 角色脸部视觉上偏左。
    alpha = np.asarray(resized.getchannel("A"), dtype=np.float64)
    total = alpha.sum()
    if total > 0:
        yy, xx = np.indices(alpha.shape)
        centroid_x = float((xx * alpha).sum() / total)
        centroid_y = float((yy * alpha).sum() / total)
    else:
        centroid_x = resized.width / 2.0
        centroid_y = resized.height / 2.0

    left = round(canvas_size / 2 - centroid_x + offset_x)
    top = round(canvas_size / 2 - centroid_y + offset_y)

    canvas = Image.new("RGBA", (canvas_size, canvas_size), (0, 0, 0, 0))
    canvas.alpha_composite(resized, (left, top))
    return canvas


def visible_viewport(foreground: Image.Image) -> Image.Image:
    margin = round(foreground.width * (1 - VIEWPORT_RATIO) / 2)
    return foreground.crop(
        (margin, margin, foreground.width - margin, foreground.height - margin)
    )


def preview(foreground: Image.Image, background: str, size: int = 512) -> Image.Image:
    """Simulate the launcher: crop the 72dp viewport, composite on the icon background, mask to a circle."""
    visible = visible_viewport(foreground).resize((size, size), Image.Resampling.LANCZOS)
    image = Image.new("RGBA", (size, size), background)
    image.alpha_composite(visible)

    mask = Image.new("L", (size, size), 0)
    ImageDraw.Draw(mask).ellipse((0, 0, size - 1, size - 1), fill=255)
    result = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    result.paste(image, (0, 0), mask)
    return result


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("source", type=Path)
    parser.add_argument("output", type=Path)
    parser.add_argument("--mode", choices=["avatar", "sprite"], default="avatar")
    parser.add_argument("--background", default="#CDEDE8")
    parser.add_argument("--background-dark", default="#173534")
    parser.add_argument("--overscan", type=int, default=0, help="avatar: extra pixels beyond the 72dp viewport")
    parser.add_argument("--safe-ratio", type=float, default=0.62, help="sprite: max subject size relative to 108dp")
    parser.add_argument("--offset-x", type=int, default=0, help="sprite: horizontal shift in layer pixels")
    parser.add_argument("--offset-y", type=int, default=0, help="sprite: vertical shift in layer pixels")
    args = parser.parse_args()

    args.output.mkdir(parents=True, exist_ok=True)
    if args.mode == "avatar":
        foreground = build_avatar_foreground(load_avatar_source(args.source), overscan=args.overscan)
    else:
        foreground = build_sprite_foreground(
            cutout(args.source),
            safe_ratio=args.safe_ratio,
            offset_x=args.offset_x,
            offset_y=args.offset_y,
        )

    foreground.save(args.output / "foreground.png")
    preview(foreground, args.background).save(args.output / "preview.png")
    preview(foreground, args.background_dark).save(args.output / "preview-dark.png")
    print(f"foreground: {foreground.width}x{foreground.height}")


if __name__ == "__main__":
    main()
