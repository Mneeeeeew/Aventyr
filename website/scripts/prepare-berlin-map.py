import json
import math
import urllib.request
from concurrent.futures import ThreadPoolExecutor
from io import BytesIO
from pathlib import Path
from PIL import Image, ImageDraw

site = Path(__file__).resolve().parents[1]
media_dir = site / "public" / "media"

ZOOM = 15
TILE_SIZE = 256
W_LOGICAL, H_LOGICAL = 880, 560


def lonlat_to_tile_px(lon, lat, z=ZOOM):
    n = 2 ** z
    x = (lon + 180.0) / 360.0 * n * TILE_SIZE
    lat_rad = math.radians(lat)
    y = (1.0 - math.log(math.tan(lat_rad) + 1.0 / math.cos(lat_rad)) / math.pi) / 2.0 * n * TILE_SIZE
    return x, y


# Tight Central Berlin bounding box: Siegessaeule (west) -> Marienkirche / Breite Str. (east)
left_g, top_g = lonlat_to_tile_px(13.341, 52.5275)
right_g, bottom_g = lonlat_to_tile_px(13.414, 52.5065)

cx_g = (left_g + right_g) / 2.0
cy_g = (top_g + bottom_g) / 2.0
span_x = right_g - left_g
span_y = span_x * (H_LOGICAL / W_LOGICAL)
left_g, right_g = cx_g - span_x / 2.0, cx_g + span_x / 2.0
top_g, bottom_g = cy_g - span_y / 2.0, cy_g + span_y / 2.0

x0_tile = int(math.floor(left_g / TILE_SIZE))
x1_tile = int(math.floor(right_g / TILE_SIZE))
y0_tile = int(math.floor(top_g / TILE_SIZE))
y1_tile = int(math.floor(bottom_g / TILE_SIZE))

tiles_coords = [(tx, ty) for tx in range(x0_tile, x1_tile + 1) for ty in range(y0_tile, y1_tile + 1)]
out_img = media_dir / "berlin-map.jpg"
if out_img.exists() and out_img.stat().st_size > 100_000:
    basemap = Image.open(out_img).convert("RGB")
    print(f"Reusing crisp Esri Central Berlin basemap: {out_img}")
else:
    print(f"Fetching {len(tiles_coords)} Esri World Light Gray Base tiles (z={ZOOM})...")
    mosaic = Image.new("RGB", ((x1_tile - x0_tile + 1) * TILE_SIZE, (y1_tile - y0_tile + 1) * TILE_SIZE), (238, 241, 240))
    with ThreadPoolExecutor(max_workers=8) as pool:
        for (tx, ty), img in pool.map(fetch_tile, tiles_coords):
            mosaic.paste(img, ((tx - x0_tile) * TILE_SIZE, (ty - y0_tile) * TILE_SIZE))
    crop_box = (
        int(round(left_g - x0_tile * TILE_SIZE)),
        int(round(top_g - y0_tile * TILE_SIZE)),
        int(round(right_g - x0_tile * TILE_SIZE)),
        int(round(bottom_g - y0_tile * TILE_SIZE)),
    )
    basemap = mosaic.crop(crop_box).resize((W_LOGICAL * 2, H_LOGICAL * 2), Image.Resampling.LANCZOS)
    basemap.save(out_img, "JPEG", quality=90, optimize=True)
    print(f"Saved real Esri Central Berlin basemap: {out_img} ({out_img.stat().st_size} bytes)")


def project(lon, lat):
    gx, gy = lonlat_to_tile_px(lon, lat)
    px = (gx - left_g) * W_LOGICAL / (right_g - left_g)
    py = (gy - top_g) * H_LOGICAL / (bottom_g - top_g)
    return [round(px, 1), round(py, 1)]


def fetch_osrm(name, coords):
    coord_str = ";".join(f"{lon},{lat}" for lon, lat in coords)
    url = f"https://router.project-osrm.org/route/v1/driving/{coord_str}?overview=full&geometries=geojson"
    req = urllib.request.Request(url, headers={"User-Agent": "AventyrBerlinDemo/1.0"})
    with urllib.request.urlopen(req, timeout=20) as resp:
        data = json.loads(resp.read().decode("utf-8"))
    route = data["routes"][0]
    pts = [project(lon, lat) for lon, lat in route["geometry"]["coordinates"]]
    dist_km = round(route["distance"] / 1000.0, 1)
    print(f"{name}: {dist_km} km, {len(pts)} pts")
    return pts, dist_km


# Common Start: Karl-Liebknecht-Str. westbound right in front of Marienkirche (zero turnaround loops!)
START = (13.4058, 52.5213)
FINISH = (13.3501, 52.5145)  # Grosser Stern / Siegessaeule

# R1: Clean Northern Verified Detour (zero crossing of Liebknechtbruecke or Breite Str.!)
r1_pts, r1_km = fetch_osrm("R1 (detour)", [
    START,
    (13.3945, 52.5244),  # Oranienburger Strasse
    (13.3822, 52.5216),  # Reinhardtstrasse / Kronprinzenbruecke
    (13.3765, 52.5163),  # Ebertstrasse at Brandenburger Tor (B03!)
    FINISH,
])

# R2: Direct Blocked Corridor over Liebknechtbruecke (Berliner Dom HAZ001) -> Unter den Linden -> Siegessaeule
r2_pts, r2_km = fetch_osrm("R2 (bridge)", [
    START,
    (13.4024, 52.5191),  # Liebknechtbruecke next to Berliner Dom (HAZ001)
    (13.3925, 52.5170),  # Unter den Linden (westbound)
    (13.3765, 52.5163),  # Brandenburger Tor / Ebertstrasse
    FINISH,
])

# R3: Southern Blocked Corridor through Breite Strasse / DIHK (HAZ002) -> Leipziger Str. -> Potsdamer Platz -> Tiergartenstr. -> Siegessaeule
r3_pts, r3_km = fetch_osrm("R3 (flood)", [
    START,
    (13.4036, 52.5155),  # Breite Strasse right at DIHK (HAZ002)
    (13.3950, 52.5108),  # Leipziger Strasse (straight!)
    (13.3768, 52.5096),  # Potsdamer Platz
    (13.3620, 52.5108),  # Tiergartenstrasse
    FINISH,
])

hazards = {
    "bridge": project(13.4024, 52.5191),  # Liebknechtbruecke / Berliner Dom (HAZ001)
    "flood": project(13.4036, 52.5155),   # Breite Strasse / DIHK (HAZ002)
    "gnss": project(13.3765, 52.5163),    # Brandenburger Tor / Ebertstrasse (B03)
}

min_d_bridge = min(math.hypot(x - hazards["bridge"][0], y - hazards["bridge"][1]) for x, y in r1_pts)
min_d_flood = min(math.hypot(x - hazards["flood"][0], y - hazards["flood"][1]) for x, y in r1_pts)
print(f"R1 clearance: bridge={min_d_bridge:.1f}px, flood={min_d_flood:.1f}px")

landmarks = [
    {
        "id": "MARIENKIRCHE",
        "icon": "church",
        "uk": "Церква Святої Марії (Marienkirche)",
        "en": "St. Mary’s Church (Marienkirche)",
        "p": project(13.4063, 52.5207),
        "seg": "B01",
        "conf": 0.865,
        "degraded": False,
    },
    {
        "id": "BRANDENBURG_GATE",
        "icon": "gate",
        "uk": "Бранденбурзькі ворота (Brandenburger Tor)",
        "en": "Brandenburg Gate (Brandenburger Tor)",
        "p": project(13.3777, 52.5163),
        "seg": "B03",
        "conf": 0.748,
        "degraded": True,
    },
    {
        "id": "VICTORY_COLUMN",
        "icon": "column",
        "uk": "Колонна Перемоги (Siegessäule)",
        "en": "Victory Column (Siegessäule)",
        "p": project(13.3501, 52.5145),
        "seg": "B05",
        "conf": 0.776,
        "degraded": False,
    },
]

# Auxiliary Berlin visual orientation objects along the corridors
pois = [
    {"id": "FERNSEHTURM", "icon": "tower", "uk": "Телевежа", "en": "TV Tower", "p": project(13.4094, 52.5208)},
    {"id": "NEUE_SYNAGOGE", "icon": "dome", "uk": "Neue Synagoge", "en": "Neue Synagoge", "p": project(13.3944, 52.5247)},
    {"id": "REICHSTAG", "icon": "parliament", "uk": "Рейхстаг", "en": "Reichstag", "p": project(13.3761, 52.5186)},
    {"id": "BERLINER_DOM", "icon": "cathedral", "uk": "Berliner Dom", "en": "Berlin Cathedral", "p": project(13.4008, 52.5191)},
    {"id": "POTSDAMER_PLATZ", "icon": "towers", "uk": "Potsdamer Platz", "en": "Potsdamer Platz", "p": project(13.3764, 52.5096)},
]

cum = [0.0]
for i in range(1, len(r1_pts)):
    cum.append(cum[-1] + math.hypot(r1_pts[i][0] - r1_pts[i - 1][0], r1_pts[i][1] - r1_pts[i - 1][1]))
best_idx = min(range(len(r1_pts)), key=lambda i: math.hypot(r1_pts[i][0] - hazards["gnss"][0], r1_pts[i][1] - hazards["gnss"][1]))
gnss_progress = round(cum[best_idx] / cum[-1], 3)
print(f"Brandenburg Gate R1 progress={gnss_progress}")

map_data = {
    "width": W_LOGICAL,
    "height": H_LOGICAL,
    "routes": [r1_pts, r2_pts, r3_pts],
    "routeKm": [r1_km, r2_km, r3_km],
    "gnssProgress": gnss_progress,
    "hazards": hazards,
    "landmarks": landmarks,
    "pois": pois,
}

out = site / "src" / "map-data.json"
out.write_text(json.dumps(map_data, ensure_ascii=False, separators=(",", ":")) + "\n", encoding="utf-8")

# Diagnostic visual check image
diag = basemap.copy()
dr = ImageDraw.Draw(diag)
for r, col in zip([r3_pts, r2_pts, r1_pts], [(166, 94, 0), (184, 50, 39), (13, 110, 66)]):
    dr.line([(x * 2, y * 2) for x, y in r], fill=col, width=7)
for k, (x, y) in hazards.items():
    dr.ellipse((x * 2 - 14, y * 2 - 14, x * 2 + 14, y * 2 + 14), outline=(17, 22, 20), width=4)
diag_path = Path(r"C:\Users\Пользователь\.gemini\antigravity\brain\7fc0ae42-8874-4469-a545-da7ab91d9b1b\scratch\berlin-routes-check.jpg")
diag.save(diag_path, quality=88)
print(f"Saved diagnostic preview: {diag_path}")
