# -*- coding: utf-8 -*-
"""Les elements graphiques de la fiche Play Store, fabriques depuis les sources.

    python tooling/fiche/compose.py --work <dossier> --font <Inter-SemiBold.ttf> \\
        --title-font <SpaceGrotesk-Bold.ttf>

Produit, par langue : huit fiches « Affiche » 1080x1920 (un aplat, un titre, le
telephone penche) et une image de presentation 1024x500. Et une fois : l'icone
512x512.

**Rien n'est recopie a la main.** Les teintes des aplats viennent de
`colors.xml`, l'icone de `ic_launcher_foreground.xml` (que `tooling/icone/`
dessine). Une icone redessinee
dans ce fichier aurait diverge de celle de l'application des la premiere
retouche, et personne ne l'aurait vu avant de comparer les deux sur un
telephone.

**Le telephone deborde du bas, et c'est voulu.** Les deux mots du titre et la
phrase portent le message ; l'ecran en dessous en est la preuve, pas besoin de le
voir jusqu'au bout. La maquette (« Hexavore -- fiches Play Store », jeu C) le
montre ainsi.
"""

from __future__ import annotations

import argparse
import json
import re
import subprocess
import xml.etree.ElementTree as ET
from pathlib import Path

REPO = Path(__file__).resolve().parents[2]
DESIGN = REPO / "core" / "designsystem" / "src" / "main" / "res"
COLORS = DESIGN / "values" / "colors.xml"
MACROS = REPO / "core" / "designsystem" / "src" / "main" / "kotlin" / "app" / "hexavore" / "core" / "designsystem" / "theme" / "MacroColors.kt"
FOREGROUND = DESIGN / "drawable" / "ic_launcher_foreground.xml"
ANDROID_NS = "{http://schemas.android.com/apk/res/android}"

# Le canevas d'une fiche, et le format que la Console accepte.
CANVAS = (1080, 1920)
# La fiche « Affiche » est dessinee au quart (270 x 480) dans la maquette : chaque
# mesure ci-dessous en est le quadruple.
INK = "#08080C"
TITLE_LEFT = 72
TITLE_TOP = 88
TITLE_SIZE = 176
TITLE_LINE = 162
TITLE_KERNING = -6.4
TITLE_WIDTH = 960
PHRASE_LEFT = 80
PHRASE_TOP = 456
PHRASE_SIZE = 44
PHRASE_LINE = 57
PHRASE_WIDTH = 800
# Le telephone : un ecran au cadre noir, penche, qui deborde du bas de la fiche.
PHONE_WIDTH = 824
PHONE_BORDER = 16
PHONE_CORNER = 96
PHONE_TILT = 7
PHONE_LEFT = (88, 176)
PHONE_TOP = 648
# La premiere fiche porte un renvoi : son telephone descend pour lui laisser la place.
PHONE_TOP_WITH_NOTE = 736
SHADOW_OFFSET = 96
SHADOW_BLUR = 100
SHADOW_OPACITY = 0.45

FEATURE = (1024, 500)
# Le cadre de l'icone de la fiche, en unites du vecteur (108) : voir icon().
STORE_SPAN = 80


def palette() -> dict[str, str]:
    """Les couleurs du design system, lues la ou elles sont definies.

    Les fonds dans `colors.xml`, que le systeme lit avant Compose ; les six
    teintes des compteurs dans `MacroColors.kt`, qui est leur seule source
    depuis que l'icone ne les montre plus. Elles gardent ici leur nom de
    ressource, `neon_calories` et les autres.
    """
    tree = ET.parse(COLORS)
    colours = {
        node.get("name"): "#" + (node.text or "").strip().lstrip("#")[2:]
        for node in tree.getroot().findall("color")
        if (node.text or "").strip().startswith("#FF")
    }
    block = MACROS.read_text(encoding="utf-8").split("private object MacroBaseColors {")[1].split("\n}")[0]
    for name, value in re.findall(r"val (\w+) = Color\(0xFF([0-9A-Fa-f]{6})\)", block):
        colours[f"neon_{name.lower()}"] = f"#{value.upper()}"
    return colours


def hexagon_svg(size: int, background: str | None, span: float | None = None) -> str:
    """L'icone de la marque, convertie depuis le vecteur Android.

    Le `pathData` d'un VectorDrawable **est** de la syntaxe de chemin SVG : il
    n'y a donc rien a traduire. Une couleur ecrite `#AARRGGBB` perd son alpha ;
    une reference `@color/` est rebranchee sur la valeur que `colors.xml` porte.
    """
    tints = palette()
    tree = ET.parse(FOREGROUND)
    root = tree.getroot()
    viewport = float(root.get(f"{ANDROID_NS}viewportWidth", "108"))

    paths = []
    for node in root.findall("path"):
        data = node.get(f"{ANDROID_NS}pathData")
        fill = node.get(f"{ANDROID_NS}fillColor", "")
        colour = "#" + fill[3:] if fill.startswith("#") else tints.get(fill.removeprefix("@color/"), "#FFFFFF")
        paths.append(f'<path d="{data}" fill="{colour}" />')

    span = span or viewport
    low = (viewport - span) / 2
    plate = f'<rect width="{viewport}" height="{viewport}" fill="{background}" />' if background else ""
    return (
        f'<svg xmlns="http://www.w3.org/2000/svg" width="{size}" height="{size}" '
        f'viewBox="{low} {low} {span} {span}">{plate}{"".join(paths)}</svg>'
    )


def run(*args: str | Path) -> None:
    """Appeler ImageMagick, chemins en barres obliques.

    **Meme sous Windows.** ImageMagick lit `-font C:\\Users\\...` en avalant les
    contre-obliques, et se plaint alors d'une police « C:Userscharl... » que
    personne ne reconnait -- puis continue avec la police par defaut, sans
    echouer. Le piege est le meme que celui de `keystore.properties`.
    """
    normalised = [a.as_posix() if isinstance(a, Path) else a for a in args]
    subprocess.run(["magick", *normalised], check=True)


def icon(out: Path) -> Path:
    """L'icone 512x512 de la fiche : le fond plein, la figure dessus.

    **Sans transparence**, que la Console refuse, et sans masque arrondi : le
    Play Store applique le sien, et en arrondir un second donnerait un bord
    double sur les appareils qui recoupent.

    **Cadree sur les 80 du centre** des 108 du vecteur : l'hexagone y prend
    85 % de la largeur, comme sur un ecran d'accueil ou le masque n'en laisse
    voir que 72, avec un peu d'air sous les coins arrondis du Play Store. Sur
    les 108 entiers, il n'occupait que les deux tiers de la vignette.
    """
    tints = palette()
    source = out.parent / "icone-512.svg"
    source.parent.mkdir(parents=True, exist_ok=True)
    source.write_text(hexagon_svg(512, tints["neon_background"], span=STORE_SPAN), encoding="utf-8")
    run(source, "-background", tints["neon_background"], "-alpha", "remove", "-alpha", "off", out)
    source.unlink()
    return out


def size_of(image: Path) -> tuple[int, int]:
    probe = subprocess.run(
        ["magick", "identify", "-format", "%w %h", str(image)],
        capture_output=True, check=True, text=True,
    ).stdout.split()
    return int(probe[0]), int(probe[1])


def phone(shot: Path, target: Path, tilt: int) -> tuple[int, int]:
    """La capture dans son cadre noir aux coins arrondis, penchee de `tilt` degres.

    La largeur est fixe et la hauteur en decoule : un telephone garde ses
    proportions, sinon l'interface ment sur ses espacements.
    """
    width, height = size_of(shot)
    screen = (PHONE_WIDTH, round(height * PHONE_WIDTH / width))
    outer = (screen[0] + 2 * PHONE_BORDER, screen[1] + 2 * PHONE_BORDER)
    inner = PHONE_CORNER - PHONE_BORDER
    run(
        "-size", f"{outer[0]}x{outer[1]}", "xc:none",
        "-fill", INK, "-draw", f"roundrectangle 0,0,{outer[0] - 1},{outer[1] - 1},{PHONE_CORNER},{PHONE_CORNER}",
        "(", shot, "-resize", f"{screen[0]}x{screen[1]}!",
        "(", "+clone", "-alpha", "transparent", "-background", "none",
        "-fill", "white", "-draw", f"roundrectangle 0,0,{screen[0] - 1},{screen[1] - 1},{inner},{inner}", ")",
        "-compose", "DstIn", "-composite", ")",
        "-compose", "over", "-geometry", f"+{PHONE_BORDER}+{PHONE_BORDER}", "-composite",
        "-background", "none", "-rotate", str(tilt),
        target,
    )
    return outer


def title_lines(title: str, font: Path, work: Path) -> list[Path]:
    """Le titre, une image par ligne : l'interligne serre de la maquette (0,92) se pose
    a la main, ImageMagick n'en connait pas d'aussi court."""
    lines = []
    for index, text in enumerate(title.split("\n")):
        line = work.with_suffix(f".title{index}.png")
        run(
            "-background", "none", "-fill", INK, "-font", font, "-pointsize", str(TITLE_SIZE),
            "-kerning", str(TITLE_KERNING), f"label:{text}", "-trim", "+repage", line,
        )
        if size_of(line)[0] > TITLE_WIDTH:
            raise SystemExit(f"Titre trop large pour la fiche : {text!r}")
        lines.append(line)
    return lines


def poster(
    shot: Path, fiche: dict[str, str], fonts: tuple[Path, Path], out: Path, background: str, index: int,
) -> Path:
    """Une fiche « Affiche » : un aplat d'une teinte de compteur, deux mots en tres
    grand, une phrase, et le telephone penche qui deborde du bas.

    **Le renvoi est sur l'image, et non dans la description seule** : une fiche se
    voit sans la description, et « gratuite* » sans son renvoi dirait plus que ce
    que l'offre gratuite de Google tient.
    """
    title_font, font = fonts
    phrase = fiche["phrase"]
    note = fiche.get("renvoi")
    if ("*" in phrase) != (note is not None):
        raise SystemExit(f"Un asterisque sans renvoi, ou l'inverse : {phrase!r}")

    work = out.parent / f".{out.stem}"
    tilt = PHONE_TILT if index % 2 else -PHONE_TILT
    device = work.with_suffix(".device.png")
    outer = phone(shot, device, tilt)
    rotated = size_of(device)
    # La maquette penche le telephone autour de son centre : on garde ce centre.
    top = PHONE_TOP_WITH_NOTE if note else PHONE_TOP
    centre = (PHONE_LEFT[index % 2] + outer[0] // 2, top + outer[1] // 2)
    at = (centre[0] - rotated[0] // 2, centre[1] - rotated[1] // 2)

    layer = work.with_suffix(".layer.png")
    run(
        "-size", f"{CANVAS[0]}x{CANVAS[1]}", "xc:none",
        device, "-geometry", f"+{at[0]}+{at[1]}", "-composite", layer,
    )
    # L'ombre, floutee sur une image reduite : le meme rendu, en une seconde au lieu
    # d'une minute.
    shadow = work.with_suffix(".shadow.png")
    run(
        layer, "-fill", "black", "-colorize", "100",
        "-channel", "A", "-evaluate", "multiply", str(SHADOW_OPACITY), "+channel",
        "-resize", "25%", "-blur", f"0x{SHADOW_BLUR // 4}", "-resize", f"{CANVAS[0]}x{CANVAS[1]}!",
        shadow,
    )

    words = title_lines(fiche["titre"], title_font, work)
    text = work.with_suffix(".phrase.png")
    run(
        "-background", "none", "-fill", INK, "-font", font, "-pointsize", str(PHRASE_SIZE),
        "-interline-spacing", str(PHRASE_LINE - round(PHRASE_SIZE * 1.21)),
        "-size", f"{PHRASE_WIDTH}x", f"caption:{phrase}" + (f"\n{note}" if note else ""),
        text,
    )

    layers: list[str | Path] = [
        "-size", f"{CANVAS[0]}x{CANVAS[1]}", f"xc:{background}",
        shadow, "-geometry", f"+0+{SHADOW_OFFSET}", "-composite",
        layer, "-geometry", "+0+0", "-composite",
    ]
    for row, word in enumerate(words):
        # Chaque ligne centree dans sa hauteur d'interligne, comme le fait CSS.
        height = size_of(word)[1]
        layers += [word, "-geometry", f"+{TITLE_LEFT}+{TITLE_TOP + row * TITLE_LINE + (TITLE_LINE - height) // 2}",
                   "-composite"]
    layers += [text, "-geometry", f"+{PHRASE_LEFT}+{PHRASE_TOP}", "-composite"]
    run(*layers, "-crop", f"{CANVAS[0]}x{CANVAS[1]}+0+0", "+repage", out)
    for temporary in (device, layer, shadow, text, *words):
        temporary.unlink(missing_ok=True)
    return out


def feature_graphic(tagline: str, font: Path, out: Path) -> Path:
    """L'image de presentation 1024x500 : la figure, le nom, une phrase.

    Le Play Store recadre cette image selon les surfaces et pose parfois ses
    propres elements dessus : rien d'essentiel ne touche les bords.
    """
    tints = palette()
    work = out.parent / f".{out.stem}"
    mark_svg = work.with_suffix(".mark.svg")
    mark = work.with_suffix(".mark.png")
    mark_svg.write_text(hexagon_svg(340, None), encoding="utf-8")
    run("-background", "none", mark_svg, "-resize", "340x340", mark)

    background = work.with_suffix(".bg.png")
    run("-size", f"{FEATURE[0]}x{FEATURE[1]}", f"gradient:#161622-{tints['neon_background']}", background)

    glow = work.with_suffix(".glow.png")
    run(
        "-size", f"{FEATURE[0]}x{FEATURE[1]}", "xc:none",
        "-fill", tints["neon_calories"], "-draw", "circle 250,250 250,110",
        "-blur", "0x60", "-channel", "A", "-evaluate", "multiply", "0.35", "+channel", glow,
    )

    name = work.with_suffix(".name.png")
    run(
        "-background", "none", "-fill", "#EDEDF5", "-font", font, "-pointsize", "92",
        f"label:Hexavore", name,
    )
    line = work.with_suffix(".line.png")
    run(
        "-background", "none", "-fill", "#9A9AB0", "-font", font, "-pointsize", "36",
        "-size", "520x140", "-gravity", "west", f"caption:{tagline}", line,
    )

    run(
        background,
        glow, "-geometry", "+0+0", "-composite",
        mark, "-geometry", "+80+80", "-composite",
        name, "-geometry", "+470+150", "-composite",
        line, "-geometry", "+474+260", "-composite",
        out,
    )
    for temporary in (mark_svg, mark, background, glow, name, line):
        temporary.unlink(missing_ok=True)
    return out


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--work", required=True, type=Path)
    parser.add_argument("--font", required=True, type=Path, help="Inter SemiBold : les phrases.")
    parser.add_argument("--title-font", required=True, type=Path, help="Space Grotesk Bold : les titres.")
    parser.add_argument("--captions", type=Path, default=Path(__file__).resolve().parent / "captions.json")
    options = parser.parse_args()

    captions = json.loads(options.captions.read_text(encoding="utf-8"))
    tints = palette()
    # Les aplats suivent les teintes des compteurs, dans l'ordre des captures :
    # analyse, validation, pousse, accueil, quartier, journee, recherche, poids.
    backgrounds = [
        tints["neon_calories"], tints["neon_fiber"], tints["neon_fat"], tints["neon_protein"],
        tints["neon_sugars"], tints["neon_calories"], tints["neon_fat"], tints["neon_fiber"],
    ]

    store = options.work / "store"
    store.mkdir(parents=True, exist_ok=True)
    print(icon(store / "icone-512.png"))

    for language, texts in captions.items():
        shots = sorted((options.work / "shots" / language).glob("*.png"))
        out = store / language
        out.mkdir(parents=True, exist_ok=True)
        fonts = (options.title_font, options.font)
        for index, shot in enumerate(shots):
            fiche = texts["fiches"][index]
            print(poster(shot, fiche, fonts, out / f"{shot.stem}.png", backgrounds[index], index))
        print(feature_graphic(texts["tagline"], options.font, out / "presentation-1024x500.png"))


if __name__ == "__main__":
    main()
