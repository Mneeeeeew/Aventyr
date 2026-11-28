"""Analyze aerial road photos using the local Aventyr vision model."""

import base64
import io
import json


PHOTO_EXTENSIONS = {".png", ".jpg", ".jpeg", ".webp"}
CONDITIONS = {"NORMAL": "no_visible_hazard", "HAZARD": "visible_hazard", "UNKNOWN": "unclear"}
CONDITION_TEXT = {
    "uk": {
        "no_visible_hazard": "На видимій частині дороги явної небезпеки не виявлено.",
        "visible_hazard": "На проїжджій частині помічено ймовірну небезпеку.",
        "unclear": "З цього кадру неможливо надійно оцінити стан дороги.",
    },
    "en": {
        "no_visible_hazard": "No obvious hazard is visible on the portion of road shown.",
        "visible_hazard": "A possible hazard is visible on the roadway.",
        "unclear": "Road conditions cannot be assessed reliably from this frame.",
    },
}
DEMO_GROUPS = (
    ("berlin_flood", (2, 3, 4), "Ділянка з підтопленням", "Flood scenario"),
    ("berlin_bridge", (5, 6, 7), "Ділянка біля мосту", "Bridge approach scenario"),
    ("berlin_detour", (8, 9, 10), "Альтернативна ділянка", "Alternative road scenario"),
)
PROMPT = (
    "This is an aerial image of a city street. Focus on the travel lanes in the image. "
    "A NORMAL scene has visible lanes and no physical obstruction; normal traffic, rain, or a nearby river is NORMAL. "
    "A HAZARD requires a clearly visible barrier across a travel lane, deep water in the lane, or an obvious hole in the pavement. "
    "If the lanes are too small or unclear to tell, it is UNKNOWN. "
    "Respond with a JSON object: first a short cue describing what is visibly in the travel lanes, then a state NORMAL, HAZARD, or UNKNOWN."
)


def demo_inputs(lang):
    routes = {}
    manifest = {"frames": []}
    for route_id, frame_numbers, name_uk, name_en in DEMO_GROUPS:
        routes[route_id] = {"id": route_id, "name": name_en if lang == "en" else name_uk,
                            "edge_ids": [], "geometry": None}
        for number in frame_numbers:
            manifest["frames"].append({
                "file": f"Aventyr_Air_{number:02}.png", "route_ids": [route_id],
                "observed_at_utc": "2026-11-28T09:00:00Z",
            })
    return routes, manifest


def load_frames(directory, manifest):
    paths = {path.name: path for path in sorted(directory.iterdir())
             if path.is_file() and path.suffix.lower() in PHOTO_EXTENSIONS}
    if not paths:
        raise ValueError(f"No PNG, JPEG or WebP images found in {directory}")
    frame_entries = manifest.get("frames", [])
    if not isinstance(frame_entries, list) or any(not isinstance(item, dict) for item in frame_entries):
        raise ValueError("The drone manifest must contain a frames array of objects")
    metadata = {}
    for item in frame_entries:
        name = item.get("file")
        if not isinstance(name, str) or name not in paths or name in metadata:
            raise ValueError(f"Missing image or duplicate file in the drone manifest: {name}")
        metadata[name] = item
    return [(path, metadata.get(name, {})) for name, path in paths.items()]


def classify_photo(path, request):
    from PIL import Image, ImageOps

    with Image.open(path) as source:
        photo = ImageOps.exif_transpose(source).convert("RGB")
    photo.thumbnail((672, 672))
    buffer = io.BytesIO()
    photo.save(buffer, format="JPEG", quality=88)
    data_url = "data:image/jpeg;base64," + base64.b64encode(buffer.getvalue()).decode("ascii")
    response = request({
        "temperature": 0, "max_tokens": 192, "reasoning_effort": "none",
        "messages": [{"role": "user", "content": [
            {"type": "image_url", "image_url": {"url": data_url}},
            {"type": "text", "text": PROMPT},
        ]}],
        "response_format": {"type": "json_object", "schema": {
            "type": "object", "properties": {"cue": {"type": "string"}, "state": {"enum": list(CONDITIONS)}},
            "required": ["cue", "state"], "additionalProperties": False,
        }},
    })
    choice = response["choices"][0]
    if choice.get("finish_reason") != "stop":
        raise ValueError("The local vision model returned an incomplete response")
    answer = json.loads(choice["message"]["content"])
    cue = answer["cue"]
    if answer["state"] not in CONDITIONS or not isinstance(cue, str) or not cue.strip():
        raise ValueError("The local vision model returned an invalid road condition or cue")
    return CONDITIONS[answer["state"]], cue.strip()


def analyze_frames(frames, request, lang, simulated):
    results = []
    for path, metadata in frames:
        frame = {
            "id": f"DRONE:{path.name}", "file": path.name, "image_path": path.resolve().as_posix(),
            "simulation": simulated or metadata.get("simulation") is True,
            "route_ids": metadata.get("route_ids", []),
            "affected_edge_ids": metadata.get("affected_edge_ids", []),
            "observed_at_utc": metadata.get("observed_at_utc"),
            "valid_until_utc": metadata.get("valid_until_utc"),
            "condition": None, "description": None, "visual_cue_en": None, "error": None,
        }
        for key in ("capture_id", "source", "coordinates"):
            if key in metadata:
                frame[key] = metadata[key]
        if request is not None:
            try:
                condition, cue = classify_photo(path, request)
                frame["condition"] = condition
                frame["description"] = CONDITION_TEXT[lang][condition]
                frame["visual_cue_en"] = cue
            except ImportError:
                frame["error"] = "Install Pillow in the Python environment used for drone photos"
            except (OSError, ValueError, TypeError, KeyError, IndexError) as exc:
                frame["error"] = str(exc)
        results.append(frame)
    return results


def hazard_records(frames, demo):
    return [
        {**frame, "kind": "drone", "title": frame["description"], "description": frame["visual_cue_en"],
         "action": "caution"}
        for frame in frames
        if frame["condition"] == "visible_hazard" and (demo or not frame["simulation"])
        and (frame["route_ids"] or frame["affected_edge_ids"])
    ]
