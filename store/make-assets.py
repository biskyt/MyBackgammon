#!/usr/bin/env python3
"""Makes the Google Play listing's files from the raw pictures that StoreAssetsTest captures.

Run StoreAssetsTest first (see store/README.md). Then, from the repository's root:

    python3 store/make-assets.py

It writes:
- store/graphics/icon-512.png and store/graphics/feature-graphic.png
- store/screenshots/phone/*.png: the folded (cover) screen, with captions, in 1920x1080
- store/screenshots/tablet/*.png: the open screen, with captions, in 2560x1600
- store/video/gameplay.mp4: the gameplay video, 1920x1080 at 30 frames a second (not committed: upload it to YouTube)

It needs Pillow and ffmpeg (with libx264).
"""
import functools
import shutil
import subprocess
import sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT = Path(__file__).resolve().parent.parent
RAW = ROOT / "app/build/store/raw"
STORE = ROOT / "store"
FONTS = ROOT / "app/src/main/res/font"

TOP = (21, 24, 28)
BOTTOM = (38, 43, 50)
TEXT = (244, 241, 235)
SOFT = (176, 180, 188)
GOLD = (224, 179, 84)
FPS = 30

# The caption of each screenshot, by its raw file's name.
CAPTIONS = {
    "1-classic": ("Backgammon for two", "Pass and play on one device"),
    "2-wood": ("A wood board", "Turned checkers, brass hinges"),
    "3-navy": ("Three boards", "Classic, Navy and turquoise, and Wood"),
    "4-double": ("Full match rules", "The doubling cube, gammons and the Crawford rule"),
    "5-gammon": ("Big wins are celebrated", "Confetti for a gammon, fireworks for a backgammon"),
    "6-opening": ("Face to face", "Each player's side of the screen faces them"),
    "7-stats": ("Stats", "For each match, each pair of players and all players"),
    "8-new-match": ("Your kind of match", "1 to 11 points, best of games, or unlimited play"),
}


@functools.lru_cache
def font(name: str, size: int) -> ImageFont.FreeTypeFont:
    return ImageFont.truetype(str(FONTS / name), size)


def serif(size: int) -> ImageFont.FreeTypeFont:
    return font("dm_serif_display.ttf", size)


def sans(size: int, weight: str = "regular") -> ImageFont.FreeTypeFont:
    return font(f"source_sans_3_{weight}.ttf", size)


def background(width: int, height: int) -> Image.Image:
    """A dark gradient from top to bottom, as the app's screen."""
    column = Image.new("RGB", (1, height))
    for y in range(height):
        t = y / max(1, height - 1)
        column.putpixel((0, y), tuple(round(a + (b - a) * t) for a, b in zip(TOP, BOTTOM)))
    return column.resize((width, height))


def shadowed(canvas: Image.Image, shot: Image.Image, at: tuple[int, int], radius: int = 24) -> None:
    """Pastes [shot] at [at] with rounded corners and a soft shadow under it."""
    mask, shadow = corners(shot.size, radius)
    canvas.paste((0, 0, 0), (at[0] - 60, at[1] - 60), shadow)
    canvas.paste(shot, at, mask)


@functools.lru_cache
def corners(size: tuple[int, int], radius: int) -> tuple[Image.Image, Image.Image]:
    """The mask with rounded corners for a picture of [size], and its blurred shadow (60 px larger on each side)."""
    width, height = size
    mask = Image.new("L", size, 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, width, height), radius, fill=255)
    shadow = Image.new("L", (width + 120, height + 120), 0)
    ImageDraw.Draw(shadow).rounded_rectangle((60, 72, 60 + width, 72 + height), radius, fill=170)
    return mask, shadow.filter(ImageFilter.GaussianBlur(28))


def to_height(im: Image.Image, height: int) -> Image.Image:
    return im.resize((round(im.width * height / im.height), height), Image.LANCZOS)


def wrap(draw: ImageDraw.ImageDraw, text: str, face: ImageFont.FreeTypeFont, width: int) -> list[str]:
    lines, line = [], ""
    for word in text.split():
        trial = f"{line} {word}".strip()
        if draw.textlength(trial, font=face) <= width or not line:
            line = trial
        else:
            lines.append(line)
            line = word
    return lines + [line] if line else lines


def text_block(draw, xy, title, line, width, title_size, line_size, fill=TEXT, align="left"):
    """Draws a title and a line under it, wrapped to [width]. Gives the block's height."""
    x, y = xy
    rows = [(t, serif(title_size), fill) for t in wrap(draw, title, serif(title_size), width)]
    rows += [(t, sans(line_size), SOFT if fill == TEXT else fill) for t in wrap(draw, line, sans(line_size), width)]
    top = y
    for i, (t, face, colour) in enumerate(rows):
        left = x + (width - draw.textlength(t, font=face)) / 2 if align == "center" else x
        draw.text((left, y), t, font=face, fill=colour)
        y += round(face.size * (1.18 if face.size == title_size else 1.35))
        if i + 1 < len(rows) and rows[i + 1][1].size != face.size:
            y += round(line_size * 0.6)
    return y - top


def icon(size: int = 512) -> Image.Image:
    """The launcher icon, as the test drew it from the app's own drawable."""
    return Image.open(RAW / "icon.png").convert("RGBA").resize((size, size), Image.LANCZOS)


def feature_graphic() -> Image.Image:
    """1024x500: the name and a line on the left, the Wood board on the right."""
    im = background(1024, 500)
    raw = Image.open(RAW / "open/2-wood.png").convert("RGB")
    # The board without the panels, from point 10 to the tray, faded in from the left.
    board = raw.crop((560, 185, raw.width - 20, raw.height - 185))
    height = 440
    board = to_height(board, height)
    fade = Image.new("L", board.size, 255)
    for x in range(160):
        ImageDraw.Draw(fade).line((x, 0, x, height), fill=round(255 * x / 160))
    im.paste(board, (1024 - board.width - 30, 30), fade)
    d = ImageDraw.Draw(im)
    left = 48
    d.text((left, 150), "MyBackgammon", font=serif(54), fill=TEXT)
    d.text((left, 228), "Backgammon for two,", font=sans(30), fill=SOFT)
    d.text((left, 266), "on one device.", font=sans(30), fill=SOFT)
    d.text((left, 330), "Free · No ads · No tracking", font=sans(24, "semibold"), fill=GOLD)
    return im


def tablet_shot(raw: Image.Image, title: str, line: str) -> Image.Image:
    """2560x1600: the caption on the left, the open screen on the right."""
    im = background(2560, 1600)
    shot = to_height(raw, 1480)
    x = 2560 - shot.width - 60
    shadowed(im, shot, (x, 60))
    d = ImageDraw.Draw(im)
    width = x - 160
    block = measure(title, line, width, 92, 44)
    text_block(d, (80, (1600 - block) // 2), title, line, width, 92, 44)
    return im


def phone_shot(raw: Image.Image, title: str, line: str) -> Image.Image:
    """1920x1080: the caption over the folded screen."""
    im = background(1920, 1080)
    width = 1920 - 120
    shot = raw.resize((width, round(raw.height * width / raw.width)), Image.LANCZOS)
    y = 1080 - shot.height - 50
    shadowed(im, shot, (60, y), radius=18)
    d = ImageDraw.Draw(im)
    block = measure(title, line, 1700, 76, 38)
    text_block(d, (110, (y - block) // 2), title, line, 1700, 76, 38, align="center")
    return im


def measure(title, line, width, title_size, line_size) -> int:
    scratch = ImageDraw.Draw(Image.new("RGB", (1, 1)))
    return text_block(scratch, (0, 0), title, line, width, title_size, line_size)


def screenshots() -> None:
    for kind, size, make in (("phone", "folded", phone_shot), ("tablet", "open", tablet_shot)):
        out = STORE / "screenshots" / kind
        shutil.rmtree(out, ignore_errors=True)
        out.mkdir(parents=True)
        for path in sorted((RAW / size).glob("*.png")):
            title, line = CAPTIONS[path.stem]
            make(Image.open(path).convert("RGB"), title, line).save(out / f"{path.stem}.png", optimize=True)


def card(title: str, line: str, logo: bool = False) -> Image.Image:
    """A 1920x1080 title card: the start and the end of the video."""
    im = background(1920, 1080)
    d = ImageDraw.Draw(im)
    top = 330
    if logo:
        mark = icon(200)
        mask = Image.new("L", mark.size, 0)
        ImageDraw.Draw(mask).rounded_rectangle((0, 0, 200, 200), 44, fill=255)
        im.paste(mark, (860, 200), mask)
        top = 440
    text_block(d, (260, top), title, line, 1400, 110, 50, align="center")
    return im


def video() -> None:
    frames = RAW / "video"
    captions = []
    for row in (frames / "captions.txt").read_text().splitlines():
        at, text = row.split("\t")
        captions.append((int(at), text))
    paths = sorted(frames.glob("f*.png"))
    out = STORE / "video"
    out.mkdir(parents=True, exist_ok=True)
    encoder = subprocess.Popen(
        [
            "ffmpeg", "-y", "-loglevel", "error", "-f", "rawvideo", "-pix_fmt", "rgb24", "-s", "1920x1080",
            "-r", str(FPS), "-i", "-", "-c:v", "libx264", "-preset", "slow", "-crf", "18", "-pix_fmt", "yuv420p",
            "-movflags", "+faststart", str(out / "gameplay.mp4"),
        ],
        stdin=subprocess.PIPE,
    )

    def send(im: Image.Image, count: int = 1) -> None:
        data = im.tobytes()
        for _ in range(count):
            encoder.stdin.write(data)

    def fade(a: Image.Image, b: Image.Image, count: int) -> None:
        for i in range(1, count + 1):
            send(Image.blend(a, b, i / count))

    start = card("MyBackgammon", "Backgammon for two, on one device", logo=True)
    end = card("MyBackgammon", "Free · No ads · No tracking", logo=True)
    base = background(1920, 1080)
    height = 1000
    panel_x = 70
    send(start, FPS * 2)
    last = None
    for n, path in enumerate(paths):
        raw = Image.open(path).convert("RGB")
        shot = to_height(raw, height)
        im = base.copy()
        x = 1920 - shot.width - 40
        shadowed(im, shot, (x, 40))
        # The caption in use, faded in over its first 10 frames.
        current = [c for c in captions if c[0] <= n]
        at, text = current[-1] if current else (0, "")
        layer = im.copy()
        d = ImageDraw.Draw(layer)
        width = x - panel_x - 60
        lines = wrap(d, text, serif(76), width)
        y = (1080 - len(lines) * 92) // 2
        d.rectangle((panel_x, y - 40, panel_x + 90, y - 34), fill=GOLD)
        for row in lines:
            d.text((panel_x, y), row, font=serif(76), fill=TEXT)
            y += 92
        alpha = min(1.0, (n - at + 1) / 10)
        frame = Image.blend(im, layer, alpha) if alpha < 1 else layer
        if n == 0:
            fade(start, frame, 15)
        send(frame)
        last = frame
    fade(last, end, 15)
    send(end, FPS * 3)
    encoder.stdin.close()
    if encoder.wait() != 0:
        sys.exit("ffmpeg failed")


def main() -> None:
    graphics = STORE / "graphics"
    graphics.mkdir(parents=True, exist_ok=True)
    icon().save(graphics / "icon-512.png", optimize=True)
    feature_graphic().save(graphics / "feature-graphic.png", optimize=True)
    screenshots()
    if "--no-video" not in sys.argv:
        video()


if __name__ == "__main__":
    main()
