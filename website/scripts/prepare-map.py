import json
from collections import defaultdict
from pathlib import Path

site = Path(__file__).resolve().parents[1]
demo_dir = site.parent / "Ivano_Frankivsk_Demo_Package.zip" / "Demo_Package"
source = demo_dir / "road_network" / "final_map.geojson.geojson"
catalogue_path = demo_dir / "landmark_catalogue.json.json"
cam_events_path = demo_dir / "events" / "camera_events.json"

features = json.loads(source.read_text(encoding="utf-8-sig"))["features"]
catalogue = json.loads(catalogue_path.read_text(encoding="utf-8-sig"))["landmarks"]
cam_events = {
    e["landmark_id"]: e
    for e in json.loads(cam_events_path.read_text(encoding="utf-8-sig"))["events"]
}

width, height = 880, 560
west, east = 24.652, 24.772
south, north = 48.886, 48.936

major = {"primary", "secondary", "trunk", "primary_link", "secondary_link", "trunk_link"}
local = {"tertiary", "residential", "living_street", "unclassified", "tertiary_link"}
minor = {"service", "track", "footway", "path", "cycleway", "pedestrian", "steps"}


def project(point):
    lon, lat = point[:2]
    return [
        round((lon - west) * width / (east - west), 1),
        round((north - lat) * height / (north - south), 1),
    ]


groups = defaultdict(list)
routes = {}
hazards = {}

for feature in features:
    prop = feature["properties"]
    geometry = feature["geometry"]
    fid = prop.get("@id")
    if geometry["type"] == "Point":
        if fid == "Simulated Flooding (R2)":
            hazards["flood"] = project(geometry["coordinates"])
        elif fid == "Simulated Road Accident (R3)":
            hazards["accident"] = project(geometry["coordinates"])
        elif fid == "GNSS Degradation":
            hazards["gnss"] = project(geometry["coordinates"])
        continue
    if geometry["type"] != "LineString":
        continue
    coord = [project(point) for point in geometry["coordinates"]]
    if fid in {"R1", "R2", "R3"}:
        routes[fid] = coord
    road = prop.get("highway")
    kind = (
        "major"
        if road in major
        else "local"
        if road in local
        else "minor"
        if road in minor
        else None
    )
    if kind is None:
        continue
    if not any(-30 <= x <= width + 30 and -30 <= y <= height + 30 for x, y in coord):
        continue
    groups[kind].append(coord)

uk_names = {
    "LM01": "Пам’ятник С. Ленкавському",
    "LM02": "Будівля характерної форми",
    "LM03": "Міст · Бистриця Надвірнянська",
    "LM04": "Прикарпаттятрансгаз",
    "LM05": "ДП «Документ»",
    "LM06": "Виставкова зала",
    "LM07": "ТЦ «Екстрім Сіті»",
    "LM08": "КЗ «Дім воїна»",
    "LM09": "Історичний житловий дім",
    "LM10": "New York Street Pizza",
    "LM11": "Будинок з балконами",
    "LM12": "TechHub",
    "LM13": "Супермаркет",
    "LM14": "Ресторан «Колібрі»",
    "LM15": "АЗС Stels 15",
    "LM16": "Новий житловий квартал",
    "LM17": "Пам’ятник Т. Шевченку",
    "LM18": "Синій приватний будинок",
    "LM19": "Пам’ятка свободи народів",
}

landmarks = []
for lm in catalogue:
    lid = lm["landmark_id"]
    ev = cam_events.get(lid, {})
    px, py = project([lm["longitude"], lm["latitude"]])
    landmarks.append(
        {
            "id": lid,
            "uk": uk_names.get(lid, lm["landmark_name"]),
            "en": lm["landmark_name"],
            "p": [px, py],
            "seg": ev.get("segment_id", lm["visible_from_segment"][0]),
            "dir": lm["view_direction"],
            "conf": ev.get("confidence", 0.96),
            "degraded": ev.get("gnss_status") == "degraded",
        }
    )

assert {"R1", "R2", "R3"}.issubset(routes) and {"flood", "accident", "gnss"}.issubset(hazards)

map_data = {
    "width": width,
    "height": height,
    "groups": groups,
    "routes": [routes["R1"], routes["R2"], routes["R3"]],
    "hazards": hazards,
    "landmarks": landmarks,
}
out = site / "src" / "map-data.json"
out.write_text(json.dumps(map_data, ensure_ascii=False, separators=(",", ":")) + "\n", encoding="utf-8")
print(f"Wrote {out} ({out.stat().st_size} bytes), routes: {[len(r) for r in map_data['routes']]}, landmarks: {len(landmarks)}")
