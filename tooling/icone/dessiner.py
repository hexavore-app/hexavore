# -*- coding: utf-8 -*-
"""L'icone de lancement : une fourchette dans une jauge en anneau.

    python tooling/icone/dessiner.py [--favicon <chemin.svg>]

Ecrit `ic_launcher_foreground.xml`, `ic_launcher_monochrome.xml` et
`ic_notification.xml` dans le design system. Les trois vecteurs sont des
sorties : les retoucher a la main, c'est les perdre au prochain passage. On
change ce fichier, puis on le relance.

**Pourquoi un anneau.** Les triangles disaient un jeu ou un logiciel de
gestion ; les tranches de fruits disaient « manger », mais pas « suivre ». La
fourchette dit le repas, l'anneau dit l'objectif : cinq arcs aux teintes des
compteurs (calories, proteines, fibres, glucides, sucres, de haut en sens
horaire) et un quart de piste encore vide, la journee pas tout a fait finie.
C'est la piste 07 « Anneau » du canevas de decembre 2026, choisie par l'auteur.

**Les proportions sont celles de la maquette.** Elle est dessinee sur 512, la
surface qu'un masque laisse voir ; elle est posee ici sur les 72 du centre des
108 du vecteur (`MOCKUP`). L'anneau sort a 23,5 du centre, loin des 33 que le
systeme garantit visibles sous tous les masques. LauncherIconTest le verifie.

**Les teintes viennent de MacroColors.kt**, lues dans le fichier : il en est la
seule source, et `compose.py` les y lit de la meme facon.

**Que des polygones absolus.** Ni arc, ni courbe, ni coordonnee relative : un
bout arrondi est une suite de points. Le test lit les points des traces sans
interpreter les commandes, et `compose.py` recopie les traces tels quels dans
le SVG de la fiche, sans regle de remplissage : la piste est donc un anneau
dont le bord interieur tourne a l'envers, ce qui le perce avec la regle par
defaut, en SVG comme sous Android.

**La variante monochrome** (icones thematiques d'Android 13) ne garde que
l'opacite : la piste vide y est a 30 %, les arcs et la fourchette pleins. Les
traces sont ceux de l'icone en couleur, dans le meme ordre.

**L'icone de notification** est une simplification deliberee : autour de
dix-huit pixels, les quatre dents et les fentes entre les arcs font moins d'un
pixel. Elle garde la silhouette, une jauge d'un seul tenant et une fourchette a
trois dents plus epaisses.
"""

from __future__ import annotations

import argparse
import math
import re
from pathlib import Path

REPO = Path(__file__).resolve().parents[2]
DESIGN = REPO / "core" / "designsystem" / "src" / "main"
DRAWABLE = DESIGN / "res" / "drawable"
MACROS = DESIGN / "kotlin" / "app" / "hexavore" / "core" / "designsystem" / "theme" / "MacroColors.kt"

VIEWPORT = 108
CENTRE = VIEWPORT / 2
# La maquette (512) couvre les 72 du centre, la surface visible sous un masque.
MOCKUP = 72 / 512

RING = 150 * MOCKUP
STROKE = 34 * MOCKUP
# Le premier arc part a -84 degres (0 = a droite, sens horaire) ; un arc tous les 54.
FIRST_ARC = -84.0
ARC_STEP = 54.0
ARC_SWEEP = 42.0
ARCS = ("Calories", "Protein", "Fiber", "Carbs", "Sugars")

TRACK = "#FF2A2A3A"
FORK = "#FFECEAF6"
# La piste vide, dans l'icone thematique : de l'opacite, pas une couleur.
TRACK_ALPHA = "#4DFFFFFF"
OPAQUE = "#FFFFFFFF"

Point = tuple[float, float]

STEP = 3.0  # degres entre deux points d'un arc


def macro_colours() -> dict[str, str]:
    """Les teintes de reference des compteurs, en `#AARRGGBB`, lues dans MacroColors.kt."""
    block = MACROS.read_text(encoding="utf-8").split("private object MacroBaseColors {")[1].split("\n}")[0]
    return {name: f"#FF{value.upper()}" for name, value in re.findall(r"val (\w+) = Color\(0xFF([0-9A-Fa-f]{6})\)", block)}


def polar(centre: Point, radius: float, degrees: float) -> Point:
    angle = math.radians(degrees)
    return (centre[0] + radius * math.cos(angle), centre[1] + radius * math.sin(angle))


def sweep(start: float, end: float) -> list[float]:
    """Les angles de start a end inclus, tous les STEP degres au plus (end < start : a rebours)."""
    count = max(2, math.ceil(abs(end - start) / STEP))
    return [start + (end - start) * i / count for i in range(count + 1)]


def arc(centre: Point, radius: float, width: float, start: float, end: float) -> list[Point]:
    """Un trait d'arc a bouts ronds : le bord exterieur, un bout, le bord interieur a rebours, l'autre bout."""
    outer, inner, half = radius + width / 2, radius - width / 2, width / 2
    points = [polar(centre, outer, a) for a in sweep(start, end)]
    points += [polar(polar(centre, radius, end), half, a) for a in sweep(end, end + 180)][1:-1]
    points += [polar(centre, inner, a) for a in sweep(end, start)]
    points += [polar(polar(centre, radius, start), half, a) for a in sweep(start + 180, start + 360)][1:-1]
    return points


def annulus(centre: Point, radius: float, width: float) -> list[list[Point]]:
    """Un anneau complet : le cercle exterieur, puis l'interieur dans l'autre sens, qui le perce."""
    outer = [polar(centre, radius + width / 2, a) for a in sweep(0, 360)[:-1]]
    inner = [polar(centre, radius - width / 2, a) for a in sweep(360, 0)[:-1]]
    return [outer, inner]


def stadium(x: float, top: float, width: float, height: float) -> list[Point]:
    """Une dent : un rectangle aux deux bouts ronds."""
    r = width / 2
    up, down = (x + r, top + r), (x + r, top + height - r)
    return [polar(up, r, a) for a in sweep(180, 360)] + [polar(down, r, a) for a in sweep(0, 180)]


def quadratic(p0: Point, control: Point, p1: Point, steps: int = 8) -> list[Point]:
    """Une courbe de Bezier quadratique en points, sans le premier."""
    out = []
    for i in range(1, steps + 1):
        t = i / steps
        out.append(tuple((1 - t) ** 2 * a + 2 * (1 - t) * t * c + t ** 2 * b for a, c, b in zip(p0, control, p1)))
    return out


def fork(origin: Point, scale: float, tines: int, tine_width: float, pitch: float, body: float) -> list[list[Point]]:
    """La fourchette de la maquette, en unites de la maquette, posee a origin (le haut des dents, a gauche).

    Les dents (tines, de largeur tine_width, une tous les pitch) descendent sur 54,4 ; la tete, large de toutes
    les dents, se resserre en manche de largeur body jusqu'a 178 sous le haut des dents.
    """
    def at(x: float, y: float) -> Point:
        return (origin[0] + x * scale, origin[1] + y * scale)

    span = (tines - 1) * pitch + tine_width
    mid = span / 2
    shapes = [
        [at(x, y) for x, y in stadium(i * pitch, 0, tine_width, 54.4)]
        for i in range(tines)
    ]
    left, right = mid - body / 2, mid + body / 2
    head = [(0, 47.6), (span, 47.6), (span, 57.8)]
    head += quadratic((span, 57.8), (span, 74.8), (right, 78.2))
    head += [(right, 170)]
    head += quadratic((right, 170), (mid, 178.4), (left, 170))
    head += [(left, 78.2)]
    head += quadratic((left, 78.2), (0, 74.8), (0, 57.8))
    shapes.append([at(x, y) for x, y in head])
    return shapes


def trace(points: list[Point]) -> str:
    head, *rest = points
    return f"M{head[0]:.2f},{head[1]:.2f} " + " ".join(f"L{x:.2f},{y:.2f}" for x, y in rest) + " Z"


def figure() -> list[tuple[str, str]]:
    """L'icone, du fond vers l'avant : (trace, couleur). La piste, les cinq arcs, la fourchette."""
    centre = (CENTRE, CENTRE)
    colours = macro_colours()
    shapes = [(" ".join(trace(ring) for ring in annulus(centre, RING, STROKE)), TRACK)]
    for index, name in enumerate(ARCS):
        start = FIRST_ARC + index * ARC_STEP
        shapes.append((trace(arc(centre, RING, STROKE, start, start + ARC_SWEEP)), colours[name]))
    # Dans la maquette, la fourchette commence a (221, 170) sur 512.
    origin = (CENTRE + (221 - 256) * MOCKUP, CENTRE + (170 - 256) * MOCKUP)
    for shape in fork(origin, MOCKUP, tines=4, tine_width=10, pitch=20, body=16.8):
        shapes.append((trace(shape), FORK))
    return shapes


def path(data: str, colour: str) -> str:
    return f'    <path android:pathData="{data}" android:fillColor="{colour}" />'


def vector(comment: str, paths: list[str], size: int = VIEWPORT) -> str:
    return (
        '<?xml version="1.0" encoding="utf-8"?>\n'
        f"<!--\n{comment}\n-->\n"
        '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
        f'    android:width="{size}dp"\n    android:height="{size}dp"\n'
        f'    android:viewportWidth="{size}"\n    android:viewportHeight="{size}">\n'
        + "\n".join(paths) + "\n</vector>\n"
    )


GENERATED = "  Genere par tooling/icone/dessiner.py, qui explique le dessin : ne pas retoucher a la main."


def foreground(shapes: list[tuple[str, str]]) -> str:
    return vector(
        "  Une fourchette dans une jauge en anneau : l'icone de lancement.\n" + GENERATED,
        [path(data, colour) for data, colour in shapes],
    )


def monochrome(shapes: list[tuple[str, str]]) -> str:
    """Les memes traces, dans le meme ordre : la piste a demi effacee, le reste plein."""
    paths = [path(data, TRACK_ALPHA if colour == TRACK else OPAQUE) for data, colour in shapes]
    comment = (
        "  La meme figure pour les icones thematiques : seul l'alpha survit a la reteinte.\n"
        "  La piste vide y est a 30 %, les arcs et la fourchette pleins.\n" + GENERATED
    )
    return vector(comment, paths)


def notification() -> str:
    """La silhouette sur 24 : une jauge d'un tenant, ouverte en haut a gauche, et trois dents epaisses."""
    size = 24
    centre = (size / 2, size / 2)
    gauge = arc(centre, 9.6, 2.6, FIRST_ARC, FIRST_ARC + 4 * ARC_STEP + ARC_SWEEP)
    # Les memes proportions de fourchette, ramenees a trois dents et grossies pour 18 pixels.
    scale = 0.075
    tines, tine_width, pitch = 3, 14, 26
    span = (tines - 1) * pitch + tine_width
    origin = (centre[0] - span / 2 * scale, centre[1] - 89 * scale)
    shapes = [gauge, *fork(origin, scale, tines=tines, tine_width=tine_width, pitch=pitch, body=24)]
    comment = (
        "  La marque, reduite a ce qui survit dans une barre d'etat. Android ne garde que\n"
        "  l'alpha d'une icone de notification : le blanc est une opacite.\n"
        "  Simplification deliberee de l'icone de lancement (voir le generateur).\n" + GENERATED
    )
    return vector(comment, [path(trace(shape), OPAQUE) for shape in shapes], size=size)


def favicon(shapes: list[tuple[str, str]]) -> str:
    """Le meme dessin en SVG, pour le site, recadre sur l'anneau : les traces Android sont du SVG."""
    parts = [f'<path d="{data}" fill="#{colour[3:]}"/>' for data, colour in shapes]
    half = RING + STROKE / 2 + 1
    low, size = CENTRE - half, 2 * half
    return (
        f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="{low:.2f} {low:.2f} {size:.2f} {size:.2f}">\n'
        "  <!-- Genere par tooling/icone/dessiner.py dans le depot de l'application. -->\n  "
        + "\n  ".join(parts) + "\n</svg>\n"
    )


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--favicon", type=Path, help="Ecrire aussi le favicon SVG du site.")
    options = parser.parse_args()

    shapes = figure()
    (DRAWABLE / "ic_launcher_foreground.xml").write_text(foreground(shapes), encoding="utf-8")
    (DRAWABLE / "ic_launcher_monochrome.xml").write_text(monochrome(shapes), encoding="utf-8")
    (DRAWABLE / "ic_notification.xml").write_text(notification(), encoding="utf-8")
    if options.favicon:
        options.favicon.write_text(favicon(shapes), encoding="utf-8")


if __name__ == "__main__":
    main()
