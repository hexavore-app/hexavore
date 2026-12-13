# -*- coding: utf-8 -*-
"""L'icone de lancement : six tranches de fruits rangees en hexagone.

    python tooling/icone/dessiner.py [--favicon <chemin.svg>]

Ecrit `ic_launcher_foreground.xml` et `ic_launcher_monochrome.xml` dans le design
system. Les deux vecteurs sont des sorties : les retoucher a la main, c'est les
perdre au prochain passage. On change ce fichier, puis on le relance.

**Pourquoi des fruits.** L'ancienne icone, six triangles aux couleurs des
compteurs, disait bien l'interieur de l'application mais, vue dans une liste du
Play Store par quelqu'un qui ne la connait pas, elle evoquait un jeu ou un
logiciel de gestion. Chaque quartier est maintenant une tranche vue en coupe, la
peau posee sur le bord exterieur : on lit « manger » avant de lire « hexagone ».
De haut en sens horaire : citron, pasteque, kiwi, figue, pomme, orange.

**La geometrie ne bouge pas.** Les six triangles sont ceux de l'ancienne icone :
rayon 33,8 sur 108, fente de 1,6 de chaque cote, sommets a 32,92 du centre, sous
les 33 que le systeme garantit visibles sous tous les masques. Tout le reste est
pose a l'interieur d'un triangle, en coordonnees relatives (u depuis l'apex vers
la peau, v d'un sommet exterieur a l'autre), et ne peut donc pas deborder.
LauncherIconTest le verifie.

**Que des polygones absolus.** Ni arc ni coordonnee relative : un pepin est un
octogone. Le test lit les points des traces sans interpreter les commandes, et
`compose.py` recopie les traces tels quels dans le SVG de la fiche.

**La variante monochrome** (icones thematiques d'Android 13) ne garde que
l'opacite. Chaque tranche y devient un triangle plein perce, en pair-impair, de
ce qui la fait reconnaitre : la ligne entre peau et chair, les pepins, les
quartiers d'agrume.
"""

from __future__ import annotations

import argparse
import math
from pathlib import Path

REPO = Path(__file__).resolve().parents[2]
DRAWABLE = REPO / "core" / "designsystem" / "src" / "main" / "res" / "drawable"
VIEWPORT = 108
CENTRE = VIEWPORT / 2
RADIUS = 33.8
INSET = 1.6
SEED = "#FF1A1A1A"

Point = tuple[float, float]
Triangle = tuple[Point, Point, Point]


def triangles() -> list[Triangle]:
    """Les six triangles, le premier en haut, puis dans le sens horaire.

    Chaque triangle est rentre de INSET de ses deux cotes radiaux : son apex
    recule de 2 x INSET le long de la bissectrice, et ses deux sommets glissent
    sur l'arete de l'hexagone.
    """
    out = []
    for index in range(6):
        middle = math.radians(-90 + 60 * index)
        apex = (CENTRE + 2 * INSET * math.cos(middle), CENTRE + 2 * INSET * math.sin(middle))
        corners = []
        for side in (-1, 1):
            # Sommet de l'hexagone, puis decale de INSET perpendiculairement au cote radial.
            angle = middle + side * math.radians(30)
            vertex = (CENTRE + RADIUS * math.cos(angle), CENTRE + RADIUS * math.sin(angle))
            normal = middle + side * math.radians(30) - side * math.radians(90)
            shifted = (vertex[0] + INSET * math.cos(normal), vertex[1] + INSET * math.sin(normal))
            corners.append(along_edge(shifted, vertex, angle, side))
        out.append((apex, corners[1], corners[0]))
    return out


def along_edge(shifted: Point, vertex: Point, angle: float, side: int) -> Point:
    """Ramener le sommet decale sur l'arete de l'hexagone qui borde le triangle."""
    edge = angle - side * math.radians(120)
    direction = (math.cos(edge), math.sin(edge))
    # Le decalage est perpendiculaire au cote radial ; l'arete fait 60 degres avec lui.
    distance = INSET / math.sin(math.radians(60))
    return (vertex[0] + direction[0] * distance, vertex[1] + direction[1] * distance)


def at(triangle: Triangle, u: float, v: float) -> Point:
    """Le point a la fraction u de l'apex vers la peau, et v d'un sommet a l'autre."""
    apex, first, second = triangle
    edge = (first[0] + v * (second[0] - first[0]), first[1] + v * (second[1] - first[1]))
    return (apex[0] + u * (edge[0] - apex[0]), apex[1] + u * (edge[1] - apex[1]))


def trace(points: list[Point]) -> str:
    head, *rest = points
    return f"M{head[0]:.2f},{head[1]:.2f} " + " ".join(f"L{x:.2f},{y:.2f}" for x, y in rest) + " Z"


def flesh(triangle: Triangle, depth: float) -> list[Point]:
    """Le triangle coupe a la profondeur depth : ce qui reste quand on retire la peau."""
    return [triangle[0], at(triangle, depth, 0), at(triangle, depth, 1)]


def band(triangle: Triangle, inner: float, outer: float) -> list[Point]:
    return [at(triangle, inner, 0), at(triangle, outer, 0), at(triangle, outer, 1), at(triangle, inner, 1)]


def seed(triangle: Triangle, u: float, v: float, size: float) -> list[Point]:
    """Un pepin : un octogone allonge, pointe vers la peau."""
    x, y = at(triangle, u, v)
    apex, first, second = triangle
    toward = math.atan2((first[1] + second[1]) / 2 - apex[1], (first[0] + second[0]) / 2 - apex[0])
    out = []
    for step in range(8):
        a = math.radians(45 * step)
        dx, dy = size * 0.55 * math.cos(a), size * math.sin(a)
        out.append((x + dx * math.sin(toward) + dy * math.cos(toward), y - dx * math.cos(toward) + dy * math.sin(toward)))
    return out


def segment(triangle: Triangle, v: float, width: float) -> list[Point]:
    """Une cloison d'agrume : un trait fin sur un rayon partant de l'apex."""
    half = width / RADIUS / 2
    return [at(triangle, 0.3, v - half * 3), at(triangle, 0.8, v - half), at(triangle, 0.8, v + half), at(triangle, 0.3, v + half * 3)]


class Fruit:
    """Une tranche : sa peau (le triangle entier), ses couches, ses details."""

    def __init__(self, peel: str, layers: list[tuple[float, str]], details: list[tuple[str, list[list[Point]]]], holes):
        self.peel = peel
        self.layers = layers
        self.details = details
        self.holes = holes


def citrus(triangle: Triangle, peel: str, pith: str, pulp: str) -> Fruit:
    walls = [segment(triangle, v, 0.75) for v in (0.25, 0.5, 0.75)]
    return Fruit(peel, [(0.87, pith), (0.82, pulp)], [(pith, walls)], [band(triangle, 0.82, 0.87), *walls])


def watermelon(triangle: Triangle) -> Fruit:
    pips = [seed(triangle, u, v, RADIUS * 0.035) for u, v in ((0.4, 0.5), (0.58, 0.3), (0.58, 0.7), (0.72, 0.18), (0.72, 0.5), (0.72, 0.82))]
    return Fruit("#FF2E8B3A", [(0.86, "#FFBFF0A8"), (0.8, "#FFFF3B5C")], [(SEED, pips)], [band(triangle, 0.8, 0.86), *pips])


def kiwi(triangle: Triangle) -> Fruit:
    pips = [seed(triangle, 0.45, v, RADIUS * 0.028) for v in (0.15, 0.38, 0.62, 0.85)]
    return Fruit("#FF7A5230", [(0.87, "#FF8BD13A"), (0.3, "#FFF2F7D9")], [(SEED, pips)], [band(triangle, 0.84, 0.87), *pips])


def fig(triangle: Triangle) -> Fruit:
    dots = [seed(triangle, u, v, RADIUS * 0.02) for u, v in ((0.35, 0.5), (0.5, 0.3), (0.5, 0.7), (0.62, 0.5), (0.66, 0.2), (0.66, 0.8))]
    return Fruit("#FF6D2A8C", [(0.85, "#FFF6E7C8"), (0.72, "#FFC8215A")], [("#FFFFD9A0", dots)], [band(triangle, 0.82, 0.85), *dots])


def apple(triangle: Triangle) -> Fruit:
    pips = [seed(triangle, 0.38, v, RADIUS * 0.05) for v in (0.38, 0.62)]
    return Fruit("#FFE5263B", [(0.85, "#FFFFF4D6")], [("#FF6B3E1E", pips)], [band(triangle, 0.82, 0.85), *pips])


def fruits() -> list[tuple[Triangle, Fruit]]:
    shapes = triangles()
    makers = [
        lambda t: citrus(t, "#FFF5C400", "#FFFFF8D0", "#FFFFE45C"),
        watermelon,
        kiwi,
        fig,
        apple,
        lambda t: citrus(t, "#FFFF8A00", "#FFFFE9CC", "#FFFFA929"),
    ]
    return [(t, make(t)) for t, make in zip(shapes, makers)]


def path(data: str, colour: str, even_odd: bool = False) -> str:
    rule = ' android:fillType="evenOdd"' if even_odd else ""
    return f'    <path android:pathData="{data}" android:fillColor="{colour}"{rule} />'


def vector(comment: str, paths: list[str]) -> str:
    return (
        '<?xml version="1.0" encoding="utf-8"?>\n'
        f"<!--\n{comment}\n-->\n"
        '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
        '    android:width="108dp"\n    android:height="108dp"\n'
        '    android:viewportWidth="108"\n    android:viewportHeight="108">\n'
        + "\n".join(paths) + "\n</vector>\n"
    )


GENERATED = "  Genere par tooling/icone/dessiner.py, qui explique le dessin : ne pas retoucher a la main."


def foreground(slices: list[tuple[Triangle, Fruit]]) -> str:
    """Les six peaux d'abord, dans l'ordre : LauncherIconTest les retrouve en tete de fichier."""
    paths = [path(trace(list(t)), f.peel) for t, f in slices]
    for t, f in slices:
        paths += [path(trace(flesh(t, depth)), colour) for depth, colour in f.layers]
        paths += [path(trace(shape), colour) for colour, shapes in f.details for shape in shapes]
    return vector("  Six tranches de fruits en hexagone : l'icone de lancement.\n" + GENERATED, paths)


def monochrome(slices: list[tuple[Triangle, Fruit]]) -> str:
    paths = [
        path(" ".join([trace(list(t)), *(trace(hole) for hole in f.holes)]), "#FFFFFFFF", even_odd=True)
        for t, f in slices
    ]
    comment = (
        "  La meme figure pour les icones thematiques : seul l'alpha survit a la reteinte.\n"
        "  Chaque tranche est un triangle plein, perce de ses pepins et de sa ligne de peau.\n" + GENERATED
    )
    return vector(comment, paths)


def favicon(slices: list[tuple[Triangle, Fruit]]) -> str:
    """Le meme dessin en SVG, pour le site : les traces Android sont du SVG."""
    def svg_colour(argb: str) -> str:
        return "#" + argb[3:]

    shapes = [f'<path d="{trace(list(t))}" fill="{svg_colour(f.peel)}"/>' for t, f in slices]
    for t, f in slices:
        shapes += [f'<path d="{trace(flesh(t, d))}" fill="{svg_colour(c)}"/>' for d, c in f.layers]
        shapes += [f'<path d="{trace(s)}" fill="{svg_colour(c)}"/>' for c, ss in f.details for s in ss]
    # Le favicon n'a pas de masque : on recadre sur l'hexagone.
    low, size = CENTRE - RADIUS, 2 * RADIUS
    return (
        f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="{low:.2f} {low:.2f} {size:.2f} {size:.2f}">\n'
        "  <!-- Genere par tooling/icone/dessiner.py dans le depot de l'application. -->\n  "
        + "\n  ".join(shapes) + "\n</svg>\n"
    )


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--favicon", type=Path, help="Ecrire aussi le favicon SVG du site.")
    options = parser.parse_args()

    slices = fruits()
    (DRAWABLE / "ic_launcher_foreground.xml").write_text(foreground(slices), encoding="utf-8")
    (DRAWABLE / "ic_launcher_monochrome.xml").write_text(monochrome(slices), encoding="utf-8")
    if options.favicon:
        options.favicon.write_text(favicon(slices), encoding="utf-8")


if __name__ == "__main__":
    main()
