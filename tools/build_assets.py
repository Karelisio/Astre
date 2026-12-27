#!/usr/bin/env python3
"""Génère app/src/main/assets/ à partir de HYG v4.1, de d3-celestial, de GeoNames et de Stellarium. Déterministe à version de Pillow égale.

Usage : python3 -I tools/build_assets.py [dossier]
Le dossier contient hyg.csv, constellations.json, constellations.lines.json, mw.json, cities500.json (tiré du paquet PyPI
geonamescache 3.0.2), moon.png, mars.png et mercury.png ; sans lui, ils sont téléchargés.
Seule dépendance : Pillow, pour les images.

Fichiers produits (gros-boutistes, lus par Catalog.kt) :
- etoiles.bin : nombre N (int32), puis par colonnes : N x (x, y, z) float32 (vecteur unitaire équatorial J2000,
  position en 2026.5), N magnitudes int16 (centièmes), N indices B-V int16 (millièmes, -32768 si inconnu),
  N distances float32 (parsecs, NaN si inconnue), N constellations int8 (rang dans constellations.txt).
  Tri par magnitude croissante. La luminosité se déduit de la magnitude et de la distance.
- noms.txt : une ligne par étoile, dans le même ordre : nom propre (ou vide), tabulation, désignation.
- constellations.txt : 88 lignes : symbole, nom français, nom latin, rang d'importance (1 à 3), ascension droite et
  déclinaison du nom (degrés), tracés « i,j,k;l,m » en indices d'étoiles ; séparés par des tabulations.
- voie_lactee.webp : intensité en gris, équirectangulaire. Bord gauche à 0 h, ascension droite croissante vers la
  droite ; pôle nord en haut.
- villes.bin : texte compressé par gzip (lu par Cities.kt), une ville par ligne, par population décroissante : nom français,
  pays sur deux lettres suivi en France du code de région, latitude et longitude en centièmes de degré, autre nom ou vide,
  grande ville proche pour départager deux homonymes d'une même région ou vide ; séparés par des tabulations.
- lune.webp, mars.webp, mercure.webp : couleur du sol, équirectangulaire. Méridien d'origine au milieu, est vers la droite,
  nord en haut.
"""
import array
import collections
import csv
import gzip
import io
import json
import math
import random
import re
import sys
import urllib.request
import zipfile
from pathlib import Path

from PIL import Image, ImageChops, ImageDraw, ImageFilter

ASSETS = Path(__file__).resolve().parent.parent / "app/src/main/assets"
D3 = "https://raw.githubusercontent.com/ofrohn/d3-celestial/master/data/"
SOURCES = {
    "hyg.csv": "https://raw.githubusercontent.com/astronexus/HYG-Database/main/hyg/CURRENT/hygdata_v41.csv",
    "constellations.json": D3 + "constellations.json",
    "constellations.lines.json": D3 + "constellations.lines.json",
    "mw.json": D3 + "mw.json",
    "cities500.json": "https://files.pythonhosted.org/packages/py3/g/geonamescache/geonamescache-3.0.2-py3-none-any.whl",
}
MAX_MAGNITUDE = 6.5
YEARS = 26.5  # de J2000 à 2026.5
UNKNOWN_DISTANCE = 100000  # valeur de remplissage de HYG
TOLERANCE = 0.05  # degrés, entre un sommet de tracé et son étoile

STELLARIUM = "https://raw.githubusercontent.com/Stellarium/stellarium/v25.3/textures/"
GLOBES = {"moon.png": ("lune.webp", 1024, 80), "mars.png": ("mars.webp", 512, 88), "mercury.png": ("mercure.webp", 512, 88)}
SOURCES.update((name, STELLARIUM + name) for name in GLOBES)

GREEK = dict(zip(
    "Alp Bet Gam Del Eps Zet Eta The Iot Kap Lam Mu Nu Xi Omi Pi Rho Sig Tau Ups Phi Chi Psi Ome".split(),
    "αβγδεζηθικλμνξοπρστυφχψω"))
SUPERSCRIPT = str.maketrans("0123456789", "⁰¹²³⁴⁵⁶⁷⁸⁹")

# Noms d'usage en français, quand ils diffèrent du nom de l'UAI.
FRENCH_STARS = {
    "Polaris": "Étoile polaire", "Vega": "Véga", "Betelgeuse": "Bételgeuse", "Altair": "Altaïr", "Deneb": "Déneb",
    "Aldebaran": "Aldébaran", "Antares": "Antarès", "Regulus": "Régulus", "Rigil Kentaurus": "Alpha du Centaure",
    "Denebola": "Dénébola", "Albireo": "Albiréo", "Albireo B": "Albiréo B", "Alkaid": "Alkaïd", "Merak": "Mérak",
    "Megrez": "Mégrez", "Alpheratz": "Alphératz", "Algenib": "Algénib", "Schedar": "Schédar", "Sheratan": "Shératan",
    "Saiph": "Saïph", "Vindemiatrix": "Vindémiatrix", "Deneb Algedi": "Déneb Algédi", "Algedi": "Algédi",
    "Electra": "Électre", "Maia": "Maïa", "Merope": "Mérope", "Taygeta": "Taygète", "Asterope": "Astérope",
    "Celaeno": "Célaéno", "Pleione": "Pléioné", "Copernicus": "Copernic",
}
# Corrections des noms français de d3-celestial ; les autres passent seulement en casse de phrase.
FRENCH_CONSTELLATIONS = {
    "Eri": "Éridan", "Hya": "Hydre", "Hyi": "Hydre mâle", "Cru": "Croix du Sud", "Sct": "Écu de Sobieski",
    "Com": "Chevelure de Bérénice", "Ant": "Machine pneumatique", "Aps": "Oiseau de paradis", "CVn": "Chiens de chasse",
    "CrA": "Couronne australe", "CrB": "Couronne boréale", "PsA": "Poisson austral", "TrA": "Triangle austral",
    "Vol": "Poisson volant",
}


def unit(ra, dec):
    """Vecteur unitaire, angles en degrés."""
    ra, dec = math.radians(ra), math.radians(dec)
    return math.cos(dec) * math.cos(ra), math.cos(dec) * math.sin(ra), math.sin(dec)


def separation(a, b):
    return math.degrees(2 * math.asin(min(1, math.dist(a, b) / 2)))


def moved(star):
    """Position en 2026.5 : le mouvement propre est appliqué dans le plan tangent."""
    ra, dec = math.radians(float(star["ra"]) * 15), math.radians(float(star["dec"]))
    mas = math.radians(YEARS / 3.6e6)
    east, north = float(star["pmra"] or 0) * mas, float(star["pmdec"] or 0) * mas
    x, y, z = unit(math.degrees(ra), math.degrees(dec))
    x += -math.sin(ra) * east - math.sin(dec) * math.cos(ra) * north
    y += math.cos(ra) * east - math.sin(dec) * math.sin(ra) * north
    z += math.cos(dec) * north
    norm = math.hypot(x, y, z)
    return x / norm, y / norm, z / norm


def designation(star, genitives):
    genitive = genitives[star["con"]]
    if star["bayer"]:
        letter, _, number = star["bayer"].partition("-")
        return f"{GREEK[letter]}{number.translate(SUPERSCRIPT)} {genitive}"
    if star["flam"]:
        return f"{star['flam']} {genitive}"
    for column in ("hr", "hd", "hip"):
        if star[column]:
            return f"{column.upper()} {star[column]}"
    return None


def build_stars(hyg, symbols, genitives):
    stars = [s for s in csv.DictReader(io.StringIO(hyg)) if s["proper"] != "Sol" and float(s["mag"]) <= MAX_MAGNITUDE]
    stars.sort(key=lambda s: (float(s["mag"]), int(s["id"])))
    data = {"xyz": array.array("f"), "mag": array.array("h"), "ci": array.array("h"), "dist": array.array("f"), "con": array.array("b")}
    names, labels = [], {}
    for star in stars:
        distance = float(star["dist"])
        data["xyz"].extend(moved(star))
        data["mag"].append(round(float(star["mag"]) * 100))
        data["ci"].append(round(float(star["ci"]) * 1000) if star["ci"] else -32768)
        data["dist"].append(distance if 0 < distance < UNKNOWN_DISTANCE else math.nan)
        data["con"].append(symbols.index(star["con"]))
        # Un compagnon d'étoile double, plus faible donc placé après, reprend la désignation de l'étoile principale.
        label = designation(star, genitives) or labels[star["comp_primary"]]
        if label in labels.values():
            label += " " + chr(64 + max(2, int(star["comp"])))
        labels[star["id"]] = label
        names.append(f"{FRENCH_STARS.get(star['proper'], star['proper'])}\t{label}\n")
    blob = array.array("i", [len(stars)])
    out = b""
    for column in (blob, *data.values()):
        if sys.byteorder == "little":
            column.byteswap()
        out += column.tobytes()
    (ASSETS / "etoiles.bin").write_bytes(out)
    (ASSETS / "noms.txt").write_text("".join(names), encoding="utf-8", newline="\n")
    return stars


def build_constellations(features, lines, stars):
    catalogue = [unit(float(s["ra"]) * 15, float(s["dec"])) for s in stars]  # J2000, comme les tracés
    distances, misses, figures = [], [], {}
    for feature in lines["features"]:
        for path in feature["geometry"]["coordinates"]:
            indices = []
            for vertex in path:
                target = unit(*vertex)
                gap, index = min((separation(target, star), i) for i, star in enumerate(catalogue))
                # Étoile double : le tracé passe par la composante la plus brillante, donc la première du catalogue.
                index = next((i for i in range(index) if separation(catalogue[i], catalogue[index]) < 0.01), index)
                distances.append(gap)
                if gap > TOLERANCE:
                    misses.append((feature["id"], vertex, gap))
                elif index not in indices[-1:]:
                    indices.append(index)
            figures.setdefault(feature["id"], []).append(",".join(map(str, indices)))
    rows = []
    for symbol, feature in features.items():
        p, (ra, dec) = feature["properties"], feature["geometry"]["coordinates"]
        name = FRENCH_CONSTELLATIONS.get(symbol, p["fr"].replace("\u2005", " "))
        rows.append("\t".join((symbol, name, LATIN.get(symbol, p["la"]), p["rank"], f"{ra % 360:g}", f"{dec:g}", ";".join(figures[symbol]))))
    (ASSETS / "constellations.txt").write_text("\n".join(rows) + "\n", encoding="utf-8", newline="\n")
    print(f"{len(distances)} sommets, écart maximal {max(distances):.4f}°, {len(misses)} sans étoile {misses}")


# Orthographe de l'UAI, là où d3-celestial s'en écarte.
LATIN = {"CMa": "Canis Major", "UMa": "Ursa Major", "Boo": "Boötes"}
GENITIVES = {"Cru": "Crucis", "CrA": "Coronae Australis"}

# Lignes : directions galactiques (centre, l = 90°, pôle) en équatorial J2000.
GALACTIC = (
    (-0.0548755604, -0.8734370902, -0.4838350155),
    (0.4941094279, -0.4448296300, 0.7469822445),
    (-0.8676661490, -0.1980763734, 0.4559837762),
)
WIDTH, HEIGHT = 2048, 1024
PAD = 128  # débord recopié de l'autre côté, pour flouter sans raccord


def wrapped(image):
    wide = Image.new(image.mode, (WIDTH + 2 * PAD, HEIGHT))
    for x in (PAD - WIDTH, PAD, PAD + WIDTH):
        wide.paste(image, (x, 0))
    return wide


def fill(rings):
    """Remplit des contours en coordonnées galactiques, règle pair-impair."""
    mask = Image.new("1", (WIDTH, HEIGHT))
    for ring in rings:
        points, previous = [], None
        for ra, dec in ring:
            v = unit(ra, dec)
            x, y, z = (sum(a * b for a, b in zip(axis, v)) for axis in GALACTIC)
            longitude = math.degrees(math.atan2(y, x))
            if previous is not None:
                longitude += 360 * round((previous - longitude) / 360)
            previous = longitude
            points.append((longitude, math.degrees(math.asin(z))))
        if abs(points[-1][0] - points[0][0]) > 180:  # le contour fait le tour du ciel : fermé par le pôle
            points += [(points[-1][0], 90), (points[0][0], 90)]
        layer = Image.new("1", (WIDTH, HEIGHT))
        draw = ImageDraw.Draw(layer)
        for turn in range(-2, 3):
            draw.polygon([((l / 360 + turn) * WIDTH, (0.5 - b / 180) * HEIGHT) for l, b in points], fill=1)
        mask = ImageChops.logical_xor(mask, layer)
    return mask


def noise(rng):
    """Bruit fractal qui se raccorde en longitude, autour de 0."""
    total = [0.0] * (WIDTH * HEIGHT)
    for columns, weight in ((32, 0.8), (64, 0.7), (128, 0.6), (256, 0.45), (512, 0.3)):
        cell = WIDTH // columns
        grid = Image.new("L", (columns, HEIGHT // cell))
        grid.putdata([rng.randrange(256) for _ in range(columns * (HEIGHT // cell))])
        wide = Image.new("L", (3 * columns, grid.height))
        for turn in range(3):
            wide.paste(grid, (turn * columns, 0))
        big = wide.resize((3 * WIDTH, HEIGHT), Image.Resampling.BICUBIC).crop((WIDTH, 0, 2 * WIDTH, HEIGHT))
        total = [t + weight * (v / 127.5 - 1) for t, v in zip(total, big.tobytes())]
    return total


def build_milky_way(levels):
    # Peinte en coordonnées galactiques, où la bande est droite, puis rééchantillonnée en équatorial.
    light = [0.0] * (WIDTH * HEIGHT)
    for feature, (weight, degrees) in zip(levels["features"], ((0.17, 3.2), (0.2, 1.7), (0.23, 1.0), (0.22, 0.7), (0.18, 0.5))):
        mask = fill([ring for polygon in feature["geometry"]["coordinates"] for ring in polygon]).convert("L")
        soft = wrapped(mask).filter(ImageFilter.GaussianBlur(degrees * WIDTH / 360)).crop((PAD, 0, PAD + WIDTH, HEIGHT))
        light = [a + weight * b / 255 for a, b in zip(light, soft.tobytes())]
    grain = noise(random.Random(2026))
    light = [v * max(0.0, 1 + 0.42 * n) if v > 0.002 else 0.0 for v, n in zip(light, grain)]

    pixels = bytearray(WIDTH * HEIGHT)
    turns = [(math.cos(a), math.sin(a)) for a in (2 * math.pi * (i + 0.5) / WIDTH for i in range(WIDTH))]
    (xx, xy, xz), (yx, yy, yz), (zx, zy, zz) = GALACTIC
    at = 0
    for row in range(HEIGHT):
        dec = math.pi * (0.5 - (row + 0.5) / HEIGHT)
        c, s = math.cos(dec), math.sin(dec)
        for ca, sa in turns:
            x, y = c * ca, c * sa
            v = (0.5 - math.asin(max(-1.0, min(1.0, zx * x + zy * y + zz * s))) / math.pi) * HEIGHT - 0.5
            if HEIGHT * 0.15 < v < HEIGHT * 0.85:
                u = (math.atan2(yx * x + yy * y + yz * s, xx * x + xy * y + xz * s) / (2 * math.pi) % 1) * WIDTH - 0.5
                i, j = math.floor(u), int(v)
                fu, fv = u - i, v - j
                left, right = i % WIDTH, (i + 1) % WIDTH
                top, bottom = j * WIDTH, (j + 1) * WIDTH
                value = ((light[top + left] * (1 - fu) + light[top + right] * fu) * (1 - fv)
                         + (light[bottom + left] * (1 - fu) + light[bottom + right] * fu) * fv)
                pixels[at] = min(255, round(235 * value))
            at += 1
    Image.frombytes("L", (WIDTH, HEIGHT), bytes(pixels)).save(ASSETS / "voie_lactee.webp", quality=92, method=6)


FRANCE = "FR GP MQ GF RE YT PM BL MF NC PF WF".split()
# Population minimale : France, voisins francophones, Québec, reste du monde.
SMALLEST = dict.fromkeys(FRANCE, 500) | dict.fromkeys("BE CH LU MC".split(), 2000)

# GeoNames compte aussi des quartiers : autour de Paris et de Marseille, seules ces communes sont gardées.
SUBURBS = {
    (48.857, 2.345, 6.3): "Paris,Bagnolet,Charenton-le-Pont,Clichy,Gentilly,Ivry-sur-Seine,Le Kremlin-Bicêtre,Le Pré-Saint-Gervais,"
    "Les Lilas,Levallois-Perret,Malakoff,Montrouge,Neuilly-sur-Seine,Pantin,Saint-Mandé,Saint-Ouen,Vanves".split(","),
    (43.297, 5.38, 9): ["Marseille", "Plan-de-Cuques", "Allauch"],
}

# Noms d'usage en français, quand ils diffèrent. Le nom de GeoNames reste cherchable.
FRENCH_CITIES = {
    "FR": "Dunkirk=Dunkerque",
    "BE": "Brussels=Bruxelles,Antwerp=Anvers,Gent=Gand,Brugge=Bruges,Leuven=Louvain,Mechelen=Malines,Kortrijk=Courtrai,Ieper=Ypres,"
    "Ostend=Ostende,Aalst=Alost,Dendermonde=Termonde,Tienen=Tirlemont,Tongeren=Tongres,Halle=Hal,Vilvoorde=Vilvorde,"
    "Oudenaarde=Audenarde,Ronse=Renaix,Geraardsbergen=Grammont,Lier=Lierre,Diksmuide=Dixmude,Roeselare=Roulers,Menen=Menin,"
    "Veurne=Furnes,Sint-Truiden=Saint-Trond,Sint-Niklaas=Saint-Nicolas-Waes,De Panne=La Panne,Koksijde=Coxyde,Nieuwpoort=Nieuport,"
    "Sint-Genesius-Rode=Rhode-Saint-Genèse",
    "CH": "Geneva=Genève,Bern=Berne,Basel=Bâle,Luzern=Lucerne,Zürich=Zurich,Solothurn=Soleure,Sitten=Sion,Sankt Gallen=Saint-Gall,"
    "Schaffhausen=Schaffhouse,Chur=Coire,Biel/Bienne=Bienne,Thun=Thoune,Winterthur=Winterthour,Zug=Zoug,Burgdorf=Berthoud,"
    "Martigny-Ville=Martigny,Schwyz=Schwytz,Murten/Morat=Morat",
    "GB": "London=Londres,Edinburgh=Édimbourg",
    "DE": "Köln=Cologne,Frankfurt am Main=Francfort-sur-le-Main,Hamburg=Hambourg,Dresden=Dresde,Bremen=Brême,"
    "Hannover=Hanovre,Aachen=Aix-la-Chapelle,Mainz=Mayence,Freiburg=Fribourg-en-Brisgau,Braunschweig=Brunswick,Magdeburg=Magdebourg,"
    "Trier=Trèves,Saarbrücken=Sarrebruck,Augsburg=Augsbourg,Duisburg=Duisbourg,Regensburg=Ratisbonne,"
    "Koblenz=Coblence",
    "AT": "Vienna=Vienne,Salzburg=Salzbourg",
    "IT": "Genoa=Gênes,Bologna=Bologne,Venice=Venise,Verona=Vérone,Messina=Messine,Padua=Padoue,"
    "Taranto=Tarente,Parma=Parme,Modena=Modène,Livorno=Livourne,Ferrara=Ferrare,Salerno=Salerne,Siracusa=Syracuse,Bergamo=Bergame,"
    "Trento=Trente,Perugia=Pérouse,Vicenza=Vicence,Pisa=Pise,Ravenna=Ravenne,Ancona=Ancône,Palermo=Palerme,Catania=Catane",
    "ES": "Barcelona=Barcelone,Valencia=Valence,Zaragoza=Saragosse,Sevilla=Séville,Málaga=Malaga,Murcia=Murcie,Córdoba=Cordoue,"
    "Granada=Grenade,Cartagena=Carthagène,Pamplona=Pampelune,A Coruña=La Corogne,Cádiz=Cadix,Salamanca=Salamanque,"
    "Gasteiz / Vitoria=Vitoria,Donostia / San Sebastián=Saint-Sébastien,Castelló de la Plana=Castellón de la Plana,Lleida=Lérida,"
    "Tarragona=Tarragone,Girona=Gérone",
    "PT": "Lisbon=Lisbonne",
    "NL": "The Hague=La Haye,Groningen=Groningue,Nijmegen=Nimègue,'s-Hertogenbosch=Bois-le-Duc,Leiden=Leyde",
    "DK": "Copenhagen=Copenhague,Århus=Aarhus", "SE": "Gothenburg=Göteborg",
    "PL": "Warsaw=Varsovie,Kraków=Cracovie", "CZ": "Pilsen=Plzeň", "RO": "Bucharest=Bucarest,Iaşi=Iași",
    "GR": "Athens=Athènes,Thessaloníki=Thessalonique,Pátra=Patras,Piraeus=Le Pirée,Irákleion=Héraklion,Lárisa=Larissa",
    "UA": "Kyiv=Kiev,Odesa=Odessa,Sevastopol=Sébastopol,Mykolayiv=Mykolaïv,Zaporizhzhya=Zaporijjia",
    "RU": "Moscow=Moscou,Saint Petersburg=Saint-Pétersbourg,Novosibirsk=Novossibirsk,Yekaterinburg=Iekaterinbourg,"
    "Nizhniy Novgorod=Nijni Novgorod,Chelyabinsk=Tcheliabinsk,Rostov-on-Don=Rostov-sur-le-Don,Ufa=Oufa,Krasnoyarsk=Krasnoïarsk,"
    "Voronezh=Voronej,Irkutsk=Irkoutsk,Yakutsk=Iakoutsk,Murmansk=Mourmansk,Tyumen=Tioumen,Yaroslavl=Iaroslavl,"
    "Arkhangel’sk=Arkhangelsk",
    "TR": "İzmir=Izmir,Diyarbakır=Diyarbakir",
    "EG": "Cairo=Le Caire,Alexandria=Alexandrie,Giza=Gizeh,Port Said=Port-Saïd,Luxor=Louxor,Aswān=Assouan,Al Mansurah=Mansourah,"
    "Ismailia=Ismaïlia,Assiut=Assiout",
    "MA": "Fes=Fès,Tangier=Tanger,Marrakesh=Marrakech,Meknes=Meknès,Kenitra=Kénitra",
    "DZ": "Algiers=Alger,Sidi Bel Abbes=Sidi Bel Abbès", "TN": "Aryanah=Ariana,Sukrah=La Soukra",
    "LB": "Beirut=Beyrouth,Sidon=Saïda,Tyre=Tyr", "SY": "Aleppo=Alep,Damascus=Damas,Latakia=Lattaquié,Ḩamāh=Hama,Ţarţūs=Tartous",
    "IL": "Jerusalem=Jérusalem,Haifa=Haïfa,Tel Aviv=Tel-Aviv",
    "IQ": "Baghdad=Bagdad,Mosul=Mossoul,Basrah=Bassora,Kirkuk=Kirkouk,Sulaymaniyah=Souleimaniye,Najaf=Nadjaf,Karbala=Kerbala",
    "IR": "Tehran=Téhéran,Isfahan=Ispahan,Shiraz=Chiraz,Mashhad=Machhad",
    "SA": "Riyadh=Riyad,Jeddah=Djeddah,Makkah=La Mecque,Madinah=Médine", "AE": "Dubai=Dubaï,Abu Dhabi=Abou Dabi,Sharjah=Charjah",
    "KW": "Kuwait City=Koweït", "AF": "Kabul=Kaboul",
    "IN": "Mumbai=Bombay,Kolkata=Calcutta,Chennai=Madras,Puducherry=Pondichéry,Varanasi=Bénarès,Bengaluru=Bangalore",
    "NP": "Kathmandu=Katmandou", "BD": "Dhaka=Dacca", "MM": "Yangon=Rangoun",
    "VN": "Ho Chi Minh City=Hô Chi Minh-Ville,Hanoi=Hanoï,Haiphong=Haïphong,Huế=Hué",
    "CN": "Beijing=Pékin,Guangzhou=Canton,Nanjing=Nankin",
    "KR": "Seoul=Séoul", "SG": "Singapore=Singapour", "MN": "Ulan Bator=Oulan-Bator",
    "UZ": "Tashkent=Tachkent,Samarkand=Samarcande,Bukhara=Boukhara", "GE": "Tbilisi=Tbilissi", "AM": "Yerevan=Erevan",
    "AZ": "Baku=Bakou", "KG": "Bishkek=Bichkek", "TM": "Ashgabat=Achgabat", "TJ": "Dushanbe=Douchanbé",
    "MX": "Mexico City=Mexico", "CU": "Havana=La Havane", "DO": "Santo Domingo=Saint-Domingue", "GT": "Guatemala City=Guatemala",
    "PA": "Panamá=Panama", "US": "New York City=New York,Philadelphia=Philadelphie,New Orleans=La Nouvelle-Orléans,The Bronx=Bronx",
    "BR": "Brasília=Brasilia", "PY": "Asunción=Asuncion", "CO": "Bogotá=Bogota,Cartagena=Carthagène",
    "ZA": "Cape Town=Le Cap", "ET": "Addis Ababa=Addis-Abeba", "SO": "Mogadishu=Mogadiscio",
    "TD": "N'Djamena=N'Djaména", "TZ": "Dar es Salaam=Dar es Salam",
    "PH": "Manila=Manille", "CY": "Nicosia=Nicosie",
    "MD": "Chisinau=Chișinău", "MT": "Valletta=La Valette",
}


def build_cities(cities):
    french = {(country, name): new for country, pairs in FRENCH_CITIES.items()
              for name, _, new in (pair.partition("=") for pair in pairs.split(",") if pair)}
    kept = []
    for city in sorted(cities.values(), key=lambda c: (-c["population"], c["geonameid"])):
        country, name = city["countrycode"], city["name"]
        smallest = 5000 if country == "CA" and city["admin1code"] == "10" else SMALLEST.get(country, 100000)
        if city["population"] < smallest:
            continue
        new = french.get((country, name), name)
        if country in SMALLEST and new == name and re.search(r"[/(]|^(Paris|Lyon|Marseille|Plaine) \d", name):
            continue
        place = city["latitude"], city["longitude"]
        if country == "FR" and any(distance(place, (lat, lon)) < radius and name not in names for (lat, lon, radius), names in SUBURBS.items()):
            continue
        area = country + (city["admin1code"] if country == "FR" else "")
        kept.append((new, area, place, name if new != name else "", city["population"]))
    homonyms = collections.Counter((name, area) for name, area, *_ in kept)
    rows = []
    for name, area, place, other, _ in kept:
        near = ""
        if homonyms[name, area] > 1 and area[:2] in FRANCE:
            near = min((c for c in kept if c[4] >= 15000 and c[1][:2] == area[:2] and c[0] != name), key=lambda c: distance(place, c[2]), default=("",))[0]
        rows.append("\t".join((name, area, str(round(place[0] * 100)), str(round(place[1] * 100)), other, near)))
    (ASSETS / "villes.bin").write_bytes(gzip.compress("\n".join(rows).encode("utf-8"), 9, mtime=0))
    print(f"{len(rows)} villes")


def distance(a, b):
    """Kilomètres, à plat : assez juste entre voisins."""
    return math.hypot(a[0] - b[0], (a[1] - b[1]) * math.cos(math.radians(a[0]))) * 111.2


def build_globes(load):
    for source, (name, width, quality) in GLOBES.items():
        image = Image.open(io.BytesIO(load(source))).convert("RGB").resize((width, width // 2), Image.Resampling.LANCZOS)
        image.save(ASSETS / name, "WEBP", quality=quality, method=6)


def main():
    def load(name):
        if len(sys.argv) > 1:
            return (Path(sys.argv[1]) / name).read_bytes()
        with urllib.request.urlopen(SOURCES[name], timeout=120) as response:
            data = response.read()
        if SOURCES[name].endswith(".whl"):
            data = zipfile.ZipFile(io.BytesIO(data)).read("geonamescache/data/" + name)
        return data

    def read(name):
        return load(name).decode("utf-8")

    # Le Serpent est en deux parties : la première, la Tête, donne la place du nom.
    features = {}
    for feature in json.loads(read("constellations.json"))["features"]:
        features.setdefault(feature["id"], feature)
    genitives = {symbol: GENITIVES.get(symbol, feature["properties"]["gen"]) for symbol, feature in features.items()}
    stars = build_stars(read("hyg.csv"), list(features), genitives)
    build_constellations(features, json.loads(read("constellations.lines.json")), stars)
    build_milky_way(json.loads(read("mw.json")))
    build_cities(json.loads(read("cities500.json")))
    build_globes(load)
    for name in ("etoiles.bin", "noms.txt", "constellations.txt", "voie_lactee.webp", "villes.bin", *(name for name, _, _ in GLOBES.values())):
        print(f"{name} : {(ASSETS / name).stat().st_size} octets")


if __name__ == "__main__":
    main()
