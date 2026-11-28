"""Collect camera frames for local Aventyr AIR road inspection.

Replay the bundled scenario:
  python air_capture.py replay work/air-replay
  python air_capture.py analyze work/air-replay --frame Aventyr_Air_03

Ingest a frame exported by a camera or ground station:
  python air_capture.py capture work/air-field photo.jpg --id flight01-001 \
    --observed-at 2026-11-28T09:00:00Z --source camera-01
  python air_capture.py analyze work/air-field --output work/air-field/report.json

Camera integrations can call record_frame() directly. Route association uses
explicit route or road-edge IDs. GPS coordinates are retained as metadata.
"""

import argparse
import errno
import filecmp
import re
import shutil
from datetime import datetime, timezone
from pathlib import Path
from tempfile import TemporaryDirectory

import drone_analysis
import route_verdict


FRAME_ID = re.compile(r"[A-Za-z0-9_-]{1,80}")


def record_frame(session, image, *, frame_id, observed_at, source, route_ids=(),
                 edge_ids=(), coordinates=None, simulation=False):
    """Store a photo and its metadata together. Identical retries are idempotent."""
    session = Path(session)
    image = Path(image)
    if not FRAME_ID.fullmatch(frame_id):
        raise ValueError("Use 1–80 ASCII letters, digits, hyphens or underscores for the frame ID")
    extension = image.suffix.lower()
    if extension not in drone_analysis.PHOTO_EXTENSIONS or not image.is_file() or image.stat().st_size == 0:
        raise ValueError("The image must be a nonempty PNG, JPEG or WebP file")
    if coordinates is not None:
        latitude, longitude = coordinates
        if not (-90 <= latitude <= 90 and -180 <= longitude <= 180):
            raise ValueError("Expected latitude and longitude in WGS84 degrees")
        coordinates = {"latitude": latitude, "longitude": longitude}
    filename = f"frame-{frame_id}{extension}"
    metadata = {
        "file": filename,
        "capture_id": frame_id,
        "source": route_verdict.identifier(source),
        "observed_at_utc": route_verdict.utc_time(observed_at).isoformat(),
        "route_ids": route_verdict.identifiers(list(route_ids)),
        "affected_edge_ids": route_verdict.identifiers(list(edge_ids)),
        "coordinates": coordinates,
        "simulation": simulation,
    }
    session.mkdir(parents=True, exist_ok=True)
    packet = session / f"frame-{frame_id.lower()}"
    with TemporaryDirectory(prefix=".incoming-", dir=session) as temporary:
        staged = Path(temporary)
        staged_image = staged / filename
        shutil.copyfile(image, staged_image)
        route_verdict.write_report(metadata, staged / "frame.json")
        try:
            staged.rename(packet)
        except OSError as exc:
            if exc.errno not in {errno.EEXIST, errno.ENOTEMPTY} or not packet.is_dir():
                raise
            if (route_verdict.read_json(packet / "frame.json") != metadata
                    or not filecmp.cmp(staged_image, packet / filename, shallow=False)):
                raise ValueError(f"Frame ID {frame_id} already exists with different data") from exc
    return packet / filename


def read_session(session, selected):
    records = []
    for packet in session.glob("frame-*"):
        if not packet.is_dir():
            continue
        metadata = route_verdict.read_json(packet / "frame.json")
        if not selected or metadata["capture_id"] in selected:
            image = packet / metadata["file"]
            if not image.is_file():
                raise ValueError(f"Missing captured image in {packet}")
            records.append((image, metadata))
    if not records:
        raise ValueError(f"No matching frames in {session}")
    missing = selected - {metadata["capture_id"] for _, metadata in records}
    if missing:
        raise ValueError(f"Frame IDs absent from this session: {', '.join(sorted(missing))}")
    records.sort(key=lambda row: (row[1]["observed_at_utc"], row[1]["capture_id"]))
    route_verdict.validate_frame_metadata(records)
    return records


def replay(session):
    _, layout = drone_analysis.demo_inputs("en")
    observed_at = layout["frames"][0]["observed_at_utc"]
    for image, metadata in drone_analysis.load_frames(route_verdict.AIR_DEMO, layout):
        captured = record_frame(
            session, image, frame_id=image.stem, source="bundled-replay",
            observed_at=metadata.get("observed_at_utc", observed_at),
            route_ids=metadata.get("route_ids", ()), simulation=True,
        )
        print(captured)


def analyze(args):
    frames = read_session(args.session, set(args.frame))
    modes = {metadata["simulation"] for _, metadata in frames}
    if len(modes) != 1:
        raise ValueError("Choose a set of frames from one source mode, either camera capture or simulation")
    simulation = modes.pop()
    if args.routes:
        routes = route_verdict.load_routes(args.routes, [])
    elif simulation:
        routes, _ = drone_analysis.demo_inputs(args.lang)
    else:
        routes = {}
    as_of = (route_verdict.utc_time(frames[-1][1]["observed_at_utc"])
             if simulation else datetime.now(timezone.utc))
    if args.output:
        output = args.output.resolve()
        session = args.session.resolve()
        if output.is_relative_to(session) and any(part.startswith("frame-") for part in output.relative_to(session).parts[:-1]):
            raise ValueError("Write the report outside the stored frame packets")
        if args.routes and output == args.routes.resolve():
            raise ValueError("The report path cannot overwrite the route input")
    report = route_verdict.evaluate(
        routes, [], as_of, route_verdict.AIR_WEIGHTS, simulation, args.lang,
        frames=frames, simulated_frames=simulation,
        projector=route_verdict.PROJECTORS[route_verdict.AIR_WEIGHTS],
    )
    route_verdict.write_report(report, args.output)
    return int(bool(
        report["model_error"] or any(frame["error"] for frame in report["drone_frames"])
        or any(route["llm_error"] for route in report["routes"])
    ))


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    commands = parser.add_subparsers(dest="command", required=True)
    replay_parser = commands.add_parser("replay", help="Store the bundled simulated flight")
    replay_parser.add_argument("session", type=Path)
    capture_parser = commands.add_parser("capture", help="Store one frame from a camera or ground station")
    capture_parser.add_argument("session", type=Path)
    capture_parser.add_argument("image", type=Path)
    capture_parser.add_argument("--id", required=True)
    capture_parser.add_argument("--observed-at", required=True, help="Capture time in ISO 8601 with a time zone")
    capture_parser.add_argument("--source", required=True, help="Camera or ground-station identifier")
    capture_parser.add_argument("--route-id", action="append", default=[])
    capture_parser.add_argument("--edge-id", action="append", default=[])
    capture_parser.add_argument("--gps", type=float, nargs=2, metavar=("LAT", "LON"))
    analyze_parser = commands.add_parser("analyze", help="Run the local vision model on a captured session")
    analyze_parser.add_argument("session", type=Path)
    analyze_parser.add_argument("--frame", action="append", default=[], help="Analyze only the specified frame IDs")
    analyze_parser.add_argument("--routes", type=Path, help="Route JSON or GeoJSON for matching road observations")
    analyze_parser.add_argument("--lang", choices=("uk", "en"), default="uk")
    analyze_parser.add_argument("--output", type=Path)
    args = parser.parse_args()
    try:
        if args.command == "analyze":
            return analyze(args)
        if args.command == "replay":
            replay(args.session)
        else:
            path = record_frame(
                args.session, args.image, frame_id=args.id, observed_at=args.observed_at,
                source=args.source, coordinates=args.gps, route_ids=args.route_id, edge_ids=args.edge_id,
            )
            print(path)
    except (OSError, ValueError, TypeError, KeyError) as exc:
        parser.exit(2, f"Error: {exc}\n")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
