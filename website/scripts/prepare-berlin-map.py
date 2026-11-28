import json
import urllib.parse
import urllib.request
from collections import defaultdict
from pathlib import Path

site = Path(__file__).resolve().parents[1]

width, height = 880, 560
west, east = 13.342, 13.416
south, north = 52.508, 52.525


def project(lon, lat):
    return [
        round((lon - west) * width / (east - west), 1),
        round((north - lat) * height / (north - south), 1),
    ]


def fetch_osrm(coords):
    coord_str = ";".join(f"{lon},{lat}" for lon, lat in coords)
    url = f"https://router.project-osrm.org/route/v1/driving/{coord_str}?overview=full&geometries=geojson"
    try:
        req = urllib.request.Request(url, headers={"User-Agent": "AventyrBerlinSite/1.0"})
        with urllib.request.urlopen(req, timeout=12) as resp:
            data = json.loads(resp.read().decode("utf-8"))
        pts = data["routes"][0]["geometry"]["coordinates"]
        print(f"OSRM route ok ({len(pts)} pts)")
        return [project(lon, lat) for lon, lat in pts]
    except Exception as exc:
        print(f"OSRM fallback ({exc})")
        return [project(lon, lat) for lon, lat in coords]


groups = defaultdict(list)
water = []

# Lightweight Overpass query using `out geom;` (no massive node expansion)
query = f"""[out:json][timeout:18];
(
  way["highway"~"^(trunk|primary|secondary|tertiary)$"]({south},{west},{north},{east});
  way["waterway"~"^(river|canal)$"]({south},{west},{north},{east});
);
out geom;"""

for url in [
    "https://overpass-api.de/api/interpreter",
    "https://overpass.private.coffee/api/interpreter",
    "https://overpass.kumi.systems/api/interpreter",
]:
    try:
        req = urllib.request.Request(
            url,
            data=("data=" + urllib.parse.quote(query)).encode("utf-8"),
            headers={"User-Agent": "AventyrBerlinSite/1.0"},
        )
        with urllib.request.urlopen(req, timeout=18) as resp:
            raw = json.loads(resp.read().decode("utf-8"))
        for el in raw.get("elements", []):
            geom = el.get("geometry")
            if not geom or len(geom) < 2:
                continue
            pts = [project(p["lon"], p["lat"]) for p in geom]
            tags = el.get("tags", {})
            if tags.get("waterway") in {"river", "canal"}:
                water.append(pts)
            elif tags.get("highway") in {"trunk", "primary", "secondary"}:
                groups["major"].append(pts)
            else:
                groups["local"].append(pts)
        if groups["major"]:
            print(f"Overpass OK from {url}: major={len(groups['major'])}, local={len(groups['local'])}, water={len(water)}")
            break
    except Exception as exc:
        print(f"Overpass {url} failed: {exc}")

# If all public Overpass servers are momentarily overloaded, synthesize accurate real WGS84 Central Berlin arterials & Spree geometry
if not groups["major"]:
    print("Using accurate WGS84 Central Berlin cartographic geometry fallback")
    spree = [
        (13.4160, 52.5110), (13.4105, 52.5138), (13.4059, 52.5150), (13.4032, 52.5174),
        (13.4013, 52.5186), (13.3982, 52.5210), (13.3945, 52.5226), (13.3905, 52.5218),
        (13.3886, 52.5206), (13.3845, 52.5215), (13.3792, 52.5208), (13.3752, 52.5192),
        (13.3720, 52.5200), (13.3688, 52.5222), (13.3635, 52.5215), (13.3565, 52.5192),
        (13.3490, 52.5202), (13.3420, 52.5214),
    ]
    kupfergraben = [
        (13.4048, 52.5142), (13.4018, 52.5152), (13.3992, 52.5173), (13.3968, 52.5198), (13.3945, 52.5226),
    ]
    landwehr = [
        (13.3420, 52.5092), (13.3520, 52.5082), (13.3645, 52.5068),
    ]
    water = [[project(lo, la) for lo, la in line] for line in (spree, kupfergraben, landwehr)]

    major_wgs84 = [
        [(13.3420, 52.5141), (13.3501, 52.5145), (13.3777, 52.5163), (13.3972, 52.5174), (13.4032, 52.5194), (13.4130, 52.5225)],  # Str. des 17. Juni -> Unter den Linden -> Karl-Liebknecht
        [(13.3887, 52.5080), (13.3886, 52.5250)],  # Friedrichstrasse
        [(13.3775, 52.5080), (13.3775, 52.5180), (13.3758, 52.5238)],  # Ebertstrasse / Scheidemannstr.
        [(13.3501, 52.5145), (13.3470, 52.5248)],  # Altonaer Str.
        [(13.3501, 52.5145), (13.3545, 52.5125), (13.3580, 52.5080)],  # Hofjaegerallee
        [(13.3501, 52.5145), (13.3635, 52.5190), (13.3740, 52.5190)],  # John-Foster-Dulles-Allee
        [(13.3501, 52.5145), (13.3420, 52.5112)],  # Spreeweg / Bellevue
        [(13.3775, 52.5096), (13.3886, 52.5105), (13.4012, 52.5117), (13.4059, 52.5144), (13.4135, 52.5168)],  # Leipziger Str. -> Muehlendamm -> Grunerstr.
        [(13.3775, 52.5096), (13.3680, 52.5116), (13.3545, 52.5125)],  # Tiergartenstrasse
        [(13.3976, 52.5248), (13.4036, 52.5223), (13.4071, 52.5206), (13.4130, 52.5175)],  # Spandauer / Alexanderplatz
        [(13.3887, 52.5245), (13.3976, 52.5230), (13.4140, 52.5248)],  # Oranienburger / Torstr.
        [(13.3710, 52.5250), (13.3710, 52.5195), (13.3726, 52.5159), (13.3720, 52.5080)],  # Entlastungsstrasse / Yitzhak-Rabin
    ]
    local_wgs84 = [
        [(13.3775, 52.5179), (13.3886, 52.5177), (13.3965, 52.5180)],  # Dorotheenstrasse
        [(13.3775, 52.5146), (13.3886, 52.5148), (13.3985, 52.5150)],  # Behrenstrasse
        [(13.3820, 52.5080), (13.3820, 52.5230)],  # Wilhelmstrasse
        [(13.3935, 52.5080), (13.3935, 52.5225)],  # Charlottenstrasse
        [(13.3975, 52.5080), (13.3976, 52.5235)],  # Markgrafenstrasse / Monbijou
        [(13.4032, 52.5080), (13.4036, 52.5245)],  # Breite / Spandauer
        [(13.3886, 52.5130), (13.4012, 52.5132)],  # Franzoesische Str.
        [(13.3775, 52.5122), (13.3980, 52.5124)],  # Mohrenstrasse
        [(13.3620, 52.5152), (13.3620, 52.5112)],  # Grosser Weg Tiergarten
        [(13.3560, 52.5149), (13.3560, 52.5192)],  # Bellevueallee
        [(13.3755, 52.5186), (13.3845, 52.5198), (13.3924, 52.5218)],  # Reichstagufer / Am Weidendamm
    ]
    groups["major"] = [[project(lo, la) for lo, la in line] for line in major_wgs84]
    groups["local"] = [[project(lo, la) for lo, la in line] for line in local_wgs84]

# Street-snapped routes via OSRM (falls back cleanly to accurate waypoints if offline)
r1_waypoints = [
    (13.4071, 52.5206),  # Marienkirche
    (13.4036, 52.5223),  # Hackescher Markt
    (13.3976, 52.5230),  # Monbijoubruecke
    (13.3887, 52.5204),  # Friedrichstrasse
    (13.3820, 52.5179),  # Dorotheenstrasse
    (13.3775, 52.5163),  # Brandenburger Tor
    (13.3640, 52.5153),  # Strasse des 17. Juni
    (13.3501, 52.5145),  # Siegessaeule
]
r2_waypoints = [
    (13.4071, 52.5206),  # Marienkirche
    (13.4013, 52.5186),  # Liebknechtbruecke / Berliner Dom (HAZ001)
    (13.3886, 52.5167),  # Unter den Linden
    (13.3775, 52.5163),  # Brandenburger Tor
    (13.3501, 52.5145),  # Siegessaeule
]
r3_waypoints = [
    (13.4071, 52.5206),  # Marienkirche
    (13.4059, 52.5144),  # Muehlendammbruecke (HAZ002)
    (13.3886, 52.5105),  # Leipziger Strasse
    (13.3775, 52.5096),  # Potsdamer Platz
    (13.3545, 52.5125),  # Hofjaegerallee
    (13.3501, 52.5145),  # Siegessaeule
]

routes = [fetch_osrm(r1_waypoints), fetch_osrm(r2_waypoints), fetch_osrm(r3_waypoints)]

hazards = {
    "bridge": project(13.4013, 52.5186),
    "flood": project(13.4059, 52.5144),
    "gnss": project(13.3777, 52.5163),
}

landmarks = [
    {
        "id": "MARIENKIRCHE",
        "uk": "Церква Святої Марії (Marienkirche)",
        "en": "St. Mary’s Church (Marienkirche)",
        "p": project(13.4071, 52.5206),
        "seg": "B01",
        "conf": 0.865,
        "degraded": False,
    },
    {
        "id": "BRANDENBURG_GATE",
        "uk": "Бранденбурзькі ворота (Brandenburger Tor)",
        "en": "Brandenburg Gate (Brandenburger Tor)",
        "p": project(13.3777, 52.5163),
        "seg": "B03",
        "conf": 0.748,
        "degraded": True,
    },
    {
        "id": "VICTORY_COLUMN",
        "uk": "Колонна Перемоги (Siegessäule)",
        "en": "Victory Column (Siegessäule)",
        "p": project(13.3501, 52.5145),
        "seg": "B05",
        "conf": 0.776,
        "degraded": False,
    },
]

map_data = {
    "width": width,
    "height": height,
    "groups": groups,
    "water": water,
    "routes": routes,
    "hazards": hazards,
    "landmarks": landmarks,
}

out = site / "src" / "map-data.json"
out.write_text(json.dumps(map_data, ensure_ascii=False, separators=(",", ":")) + "\n", encoding="utf-8")
print(f"Wrote Berlin map-data.json ({out.stat().st_size} bytes)")
