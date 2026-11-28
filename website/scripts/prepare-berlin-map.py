import json
import math
import urllib.request
from concurrent.futures import ThreadPoolExecutor
from io import BytesIO
from pathlib import Path
from PIL import Image, ImageDraw

site = Path(__file__).resolve().parents[1]
media_dir = site / "public" / "media"
geojson_path = Path(r"E:\Aventyr\Untitled.geojson")

ZOOM = 15
TILE_SIZE = 256
W_LOGICAL, H_LOGICAL = 880, 560


def lonlat_to_tile_px(lon, lat, z=ZOOM):
    n = 2 ** z
    x = (lon + 180.0) / 360.0 * n * TILE_SIZE
    lat_rad = math.radians(lat)
    y = (1.0 - math.log(math.tan(lat_rad) + 1.0 / math.cos(lat_rad)) / math.pi) / 2.0 * n * TILE_SIZE
    return x, y


def haversine_m(a, b):
    R = 6371000.0
    la1, la2 = math.radians(a[1]), math.radians(b[1])
    dl = math.radians(b[1] - a[1])
    dn = math.radians(b[0] - a[0])
    h = math.sin(dl / 2) ** 2 + math.cos(la1) * math.cos(la2) * math.sin(dn / 2) ** 2
    return 2.0 * R * math.asin(math.sqrt(h))


def line_km(coords):
    return round(sum(haversine_m(coords[i - 1], coords[i]) for i in range(1, len(coords))) / 1000.0, 1)


# Tight Central Berlin bounding box covering all of Untitled.geojson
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
    def fetch_tile(coord):
        tx, ty = coord
        url = f"https://services.arcgisonline.com/ArcGIS/rest/services/Canvas/World_Light_Gray_Base/MapServer/tile/{ZOOM}/{ty}/{tx}"
        req = urllib.request.Request(url, headers={"User-Agent": "Aventyr-Berlin-Demo/1.0"})
        with urllib.request.urlopen(req, timeout=20) as resp:
            return coord, Image.open(BytesIO(resp.read())).convert("RGB")

    print(f"Fetching {len(tiles_coords)} Esri World Light Gray tiles (z={ZOOM})...")
    stitched = Image.new("RGB", ((x1_tile - x0_tile + 1) * TILE_SIZE, (y1_tile - y0_tile + 1) * TILE_SIZE), (238, 242, 240))
    with ThreadPoolExecutor(max_workers=8) as pool:
        for (tx, ty), tile_im in pool.map(fetch_tile, tiles_coords):
            stitched.paste(tile_im, ((tx - x0_tile) * TILE_SIZE, (ty - y0_tile) * TILE_SIZE))

    crop_box = (
        left_g - x0_tile * TILE_SIZE,
        top_g - y0_tile * TILE_SIZE,
        right_g - x0_tile * TILE_SIZE,
        bottom_g - y0_tile * TILE_SIZE,
    )
    basemap = stitched.crop(crop_box).resize((W_LOGICAL * 2, H_LOGICAL * 2), Image.Resampling.LANCZOS)
    basemap.save(out_img, format="JPEG", quality=86, optimize=True)
    print(f"Saved {out_img} ({out_img.stat().st_size // 1024} KB)")


def project(lon, lat):
    gx, gy = lonlat_to_tile_px(lon, lat)
    x = (gx - left_g) / span_x * W_LOGICAL
    y = (gy - top_g) / span_y * H_LOGICAL
    return [round(x, 1), round(y, 1)]


# Load exact scenario features from E:\Aventyr\Untitled.geojson
gj = json.loads(geojson_path.read_text(encoding="utf-8"))
by_id = {}
for ft in gj["features"]:
    fid = ft.get("properties", {}).get("@id")
    if fid in {
        "start_point",
        "finish_point",
        "r1",
        "r2",
        "r3",
        "bridge_collapse",
        "flooding",
        "victory_column",
        "brandenburg_gate",
        "st_marys_church",
        "gnss_denied_area",
    }:
        by_id[fid] = ft

r1_ll = by_id["r1"]["geometry"]["coordinates"]
r2_ll = by_id["r2"]["geometry"]["coordinates"]
r3_ll = by_id["r3"]["geometry"]["coordinates"]

r1_pts = [project(lon, lat) for lon, lat in r1_ll]
r2_pts = [project(lon, lat) for lon, lat in r2_ll]
r3_pts = [project(lon, lat) for lon, lat in r3_ll]
r1_km, r2_km, r3_km = line_km(r1_ll), line_km(r2_ll), line_km(r3_ll)
print(f"Loaded from Untitled.geojson: R1={r1_km} km ({len(r1_pts)} pts), R2={r2_km} km ({len(r2_pts)} pts), R3={r3_km} km ({len(r3_pts)} pts)")

gnss_center_ll = by_id["gnss_denied_area"]["properties"]["@circle"]["center"]
gnss_center_px = project(*gnss_center_ll)
gnss_ring_px = [project(lon, lat) for lon, lat in by_id["gnss_denied_area"]["geometry"]["coordinates"][0]]
gnss_radius_px = round(
    sum(math.hypot(px - gnss_center_px[0], py - gnss_center_px[1]) for px, py in gnss_ring_px[:-1]) / (len(gnss_ring_px) - 1),
    1,
)
print(f"GNSS denied zone: center={gnss_center_px}, radius={gnss_radius_px}px")

hazards = {
    "bridge": project(*by_id["bridge_collapse"]["geometry"]["coordinates"]),
    "flood": project(*by_id["flooding"]["geometry"]["coordinates"]),
    "gnss": gnss_center_px,
    "gnssRadius": gnss_radius_px,
}

landmarks = [
    {
        "id": "MARIENKIRCHE",
        "icon": "church",
        "uk": "Церква Святої Марії (Marienkirche)",
        "en": "St. Mary’s Church (Marienkirche)",
        "p": project(*by_id["st_marys_church"]["geometry"]["coordinates"]),
        "seg": "B01",
        "conf": 0.865,
        "degraded": False,
    },
    {
        "id": "BRANDENBURG_GATE",
        "icon": "gate",
        "uk": "Бранденбурзькі ворота (Brandenburger Tor)",
        "en": "Brandenburg Gate (Brandenburger Tor)",
        "p": project(*by_id["brandenburg_gate"]["geometry"]["coordinates"]),
        "seg": "B03",
        "conf": 0.748,
        "degraded": True,
    },
    {
        "id": "VICTORY_COLUMN",
        "icon": "column",
        "uk": "Колонна Перемоги (Siegessäule)",
        "en": "Victory Column (Siegessäule)",
        "p": project(*by_id["victory_column"]["geometry"]["coordinates"]),
        "seg": "B05",
        "conf": 0.776,
        "degraded": False,
    },
]

# Auxiliary Berlin visual orientation objects along the exact corridors
pois = [
    {"id": "FERNSEHTURM", "icon": "tower", "uk": "Телевежа", "en": "TV Tower", "p": project(13.4094, 52.5208)},
    {"id": "NEUE_SYNAGOGE", "icon": "dome", "uk": "Neue Synagoge", "en": "Neue Synagoge", "p": project(13.3944, 52.5247)},
    {"id": "REICHSTAG", "icon": "parliament", "uk": "Рейхстаг", "en": "Reichstag", "p": project(13.3761, 52.5186)},
    {"id": "BERLINER_DOM", "icon": "cathedral", "uk": "Berliner Dom", "en": "Berlin Cathedral", "p": project(13.4010, 52.5191)},
    {"id": "POTSDAMER_PLATZ", "icon": "towers", "uk": "Potsdamer Platz", "en": "Potsdamer Platz", "p": project(13.3764, 52.5096)},
]

# Find exact R1 progress closest to gnss center (Brandenburg Gate)
cum = [0.0]
for i in range(1, len(r1_pts)):
    cum.append(cum[-1] + math.hypot(r1_pts[i][0] - r1_pts[i - 1][0], r1_pts[i][1] - r1_pts[i - 1][1]))

best_dist = 1e9
best_along = 0.0
gx, gy = gnss_center_px
for i in range(1, len(r1_pts)):
    x0, y0 = r1_pts[i - 1]
    x1, y1 = r1_pts[i]
    dx, dy = x1 - x0, y1 - y0
    ls = dx * dx + dy * dy or 1.0
    u = max(0.0, min(1.0, ((gx - x0) * dx + (gy - y0) * dy) / ls))
    d = math.hypot(gx - (x0 + u * dx), gy - (y0 + u * dy))
    if d < best_dist:
        best_dist = d
        best_along = cum[i - 1] + u * math.sqrt(ls)
gnss_progress = round(best_along / cum[-1], 3)
print(f"R1 closest to GNSS center: dist={best_dist:.1f}px at progress={gnss_progress}")

map_data = {
    "width": W_LOGICAL,
    "height": H_LOGICAL,
    "start": project(*by_id["start_point"]["geometry"]["coordinates"]),
    "finish": project(*by_id["finish_point"]["geometry"]["coordinates"]),
    "routes": [r1_pts, r2_pts, r3_pts],
    "routeKm": [r1_km, r2_km, r3_km],
    "gnssProgress": gnss_progress,
    "hazards": hazards,
    "landmarks": landmarks,
    "pois": pois,
}

out = site / "src" / "map-data.json"
out.write_text(json.dumps(map_data, ensure_ascii=False, separators=(",", ":")) + "\n", encoding="utf-8")
print(f"Wrote {out} ({out.stat().st_size / 1024:.1f} KB)")

# Diagnostic visual preview
diag = basemap.copy()
dr = ImageDraw.Draw(diag)
for r, col in zip([r3_pts, r2_pts, r1_pts], [(166, 94, 0), (184, 50, 39), (13, 110, 66)]):
    dr.line([(x * 2, y * 2) for x, y in r], fill=col, width=7)
for x, y in [hazards["bridge"], hazards["flood"], hazards["gnss"]]:
    dr.ellipse((x * 2 - 14, y * 2 - 14, x * 2 + 14, y * 2 + 14), outline=(17, 22, 20), width=4)
diag_path = Path(r"C:\Users\Пользователь\.gemini\antigravity\brain\7fc0ae42-8874-4469-a545-da7ab91d9b1b\scratch\berlin-routes-check.jpg")
diag.save(diag_path, quality=88)
print(f"Saved diagnostic preview: {diag_path}")
