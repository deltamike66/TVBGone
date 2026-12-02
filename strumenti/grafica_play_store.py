"""Genera la grafica per la scheda del Play Store in play-store/grafica/.
Generates the Play Store listing graphics in play-store/grafica/.

- grafica_in_evidenza.png: feature graphic 1024x500
- screenshot_N.png: gli screenshot di docs/screenshots allargati a 9:16
  (il Play Store rifiuta immagini col lato lungo più del doppio di quello corto)
  the docs/screenshots images widened to 9:16
  (the Play Store rejects images whose long side is more than twice the short one)

L'icona 512x512 si ottiene con inkscape dall'icona vettoriale dell'app.
The 512x512 icon is rendered with inkscape from the app's vector icon.
"""
import sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

RADICE = Path(__file__).resolve().parent.parent
USCITA = RADICE / "play-store" / "grafica"
FONT = "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf"
FONT_NORMALE = "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf"

# colori dello sfondo dell'app (blu notte sfumato)
# app background colors (night-blue gradient)
ALTO = (0x1E, 0x28, 0x50)
BASSO = (0x05, 0x07, 0x0D)
ROSSO = (0xFF, 0x3B, 0x3B)


def sfumatura(larghezza, altezza):
    im = Image.new("RGB", (larghezza, altezza))
    d = ImageDraw.Draw(im)
    for y in range(altezza):
        t = y / (altezza - 1)
        d.line([(0, y), (larghezza, y)], fill=tuple(round(a + (b - a) * t) for a, b in zip(ALTO, BASSO)))
    return im


def grafica_in_evidenza(sottotitolo):
    im = sfumatura(1024, 500)
    d = ImageDraw.Draw(im)
    titolo = ImageFont.truetype(FONT, 76)
    sotto = ImageFont.truetype(FONT_NORMALE, 30)
    d.text((60, 165), "TV-B-GONE", font=titolo, fill="white")
    d.rounded_rectangle([60, 270, 150, 278], radius=4, fill=ROSSO)
    d.text((60, 300), sottotitolo, font=sotto, fill=(0xC8, 0xCE, 0xE0))
    illustrazione = Image.open(RADICE / "app/src/main/res/drawable-nodpi/illustrazione.webp").convert("RGBA")
    illustrazione.thumbnail((470, 440))
    im.paste(illustrazione, (1024 - illustrazione.width - 30, (500 - illustrazione.height) // 2), illustrazione)
    return im


def allarga_screenshot(percorso):
    """Allarga a 9:16 ripetendo il colore del bordo di ogni riga.
    Widens to 9:16 by repeating each row's edge color."""
    s = Image.open(percorso).convert("RGB")
    larghezza = round(s.height * 9 / 16)
    im = Image.new("RGB", (larghezza, s.height))
    d = ImageDraw.Draw(im)
    for y in range(s.height):
        d.line([(0, y), (larghezza, y)], fill=s.getpixel((0, y)))
    im.paste(s, ((larghezza - s.width) // 2, 0))
    return im


if __name__ == "__main__":
    USCITA.mkdir(parents=True, exist_ok=True)
    grafica_in_evidenza("Switch off the TVs around you").save(USCITA / "grafica_in_evidenza_en.png")
    grafica_in_evidenza("Spegni i televisori intorno a te").save(USCITA / "grafica_in_evidenza_it.png")
    for i, f in enumerate(sorted((RADICE / "docs/screenshots").glob("*.jpg")), 1):
        allarga_screenshot(f).save(USCITA / f"screenshot_{i}.png")
    sys.exit(0)
