from __future__ import annotations

import argparse
import json
import os
import shutil
from pathlib import Path

from PIL import Image, ImageDraw, ImageOps


LANDMARKS = (
    ('VICTORY_COLUMN', 'Siegessäule / Колона Перемоги', (87, 88, 89, 90), (91, 92)),
    ('BRANDENBURG_GATE', 'Brandenburger Tor / Бранденбурзькі ворота', (93, 94, 95, 96), (97, 98)),
    ('MARIENKIRCHE', 'Marienkirche / Церква Святої Марії', (99, 100, 101, 103), (102, 104)),
)
NEGATIVES = (64, 107, 108, 109)
STREET_VIEW = set(range(87, 105)) - {90, 96, 103}
STAGING_FILES = ('llama-android.tgz', 'android-stubs.jar', 'ort-android.aar', 'json.jar',
                 'DINOv2-LICENSE.txt', 'Qwen-LICENSE.txt')


def stage(source: Path, target: Path) -> None:
    if target.exists() and target.samefile(source):
        return
    if not target.exists():
        try:
            os.link(source, target)
            return
        except OSError:
            pass
    shutil.copyfile(source, target)


def save_photo(photos: dict[int, Path], number: int, path: Path) -> None:
    with Image.open(photos[number]) as original:
        image = ImageOps.exif_transpose(original).convert('RGB')
    if number in STREET_VIEW:
        draw = ImageDraw.Draw(image)
        width, height = image.size
        for left, top, right, bottom in ((0, 0, .30, .07), (.46, 0, .58, .055),
                                         (.95, 0, 1, .24), (0, .975, 1, 1)):
            draw.rectangle((left*width, top*height, right*width, bottom*height), fill=(32, 32, 32))
    elif number in (108, 109):
        width, height = image.size
        image = image.crop((int(width*.24), int(height*.07), int(width*.97), int(height*.88)))
    image.thumbnail((768, 768))
    image.save(path)


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument('photos', type=Path)
    parser.add_argument('previous_build', type=Path)
    parser.add_argument('output', type=Path)
    args = parser.parse_args()
    photos = {int(file.stem.split('@', 1)[0].removeprefix('photo_')): file
              for file in args.photos.glob('photo_*@*.jpg')}
    refs = args.output / 'pack' / 'references'
    models = args.output / 'pack' / 'models'
    tests = args.output / 'test'
    for directory in (refs, models, tests):
        directory.mkdir(parents=True, exist_ok=True)
    for file in STAGING_FILES:
        stage(args.previous_build / file, args.output / file)
    for file in (args.previous_build / 'pack' / 'models').iterdir():
        stage(file, models / file.name)

    catalogue = {'version': 1, 'landmarks': []}
    test_cases = []
    for landmark_id, name, reference_ids, test_ids in LANDMARKS:
        filenames = []
        for number in reference_ids:
            filename = f'{landmark_id.lower()}-{number}.png'
            save_photo(photos, number, refs / filename)
            filenames.append(filename)
        entry = {'id': landmark_id, 'name': name, 'segments': [], 'photos': filenames}
        if landmark_id == 'BRANDENBURG_GATE':
            entry['min_similarity'] = 0.70
        catalogue['landmarks'].append(entry)
        test_cases.extend((number, landmark_id) for number in test_ids)
    (refs.parent / 'catalogue.json').write_text(json.dumps(catalogue, ensure_ascii=False, indent=2) + '\n', encoding='utf-8')
    test_cases.extend((number, 'UNKNOWN') for number in NEGATIVES)
    rows = []
    for number, label in test_cases:
        filename = f'photo-{number:03}.png'
        save_photo(photos, number, tests / filename)
        rows.append(f'{filename}\t{label}')
    (tests / 'expected.tsv').write_text('\n'.join(rows) + '\n', encoding='utf-8')
    shutil.copyfile(refs / 'victory_column-89.png', tests / 'warmup.png')
    notes = ['Berlin Package landmarks', '',
             'The numbers below identify the original photo_<number>@….jpg files.', '']
    for landmark_id, name, reference_ids, test_ids in LANDMARKS:
        notes.append(f'{landmark_id} — {name}')
        notes.append(f'  References {", ".join(map(str, reference_ids))}. Test frames {", ".join(map(str, test_ids))}.')
    notes.extend(('', f'Frames without catalogue landmarks are {", ".join(map(str, NEGATIVES[:-1]))}, and {NEGATIVES[-1]}.',
                  'Pass segmentId = null with this catalogue.',
                  'The positive tests use separate frames labelled 1 and 2 in the source set.',
                  'The test set contains photos and screenshots. Recognition while moving requires a separate road test.'))
    (refs.parent / 'NOTES.txt').write_text('\n'.join(notes) + '\n', encoding='utf-8')
    print(f'Berlin catalogue: {len(catalogue["landmarks"])} landmarks, {len(list(refs.glob("*.png")))} references, {len(rows)} test cases.')


if __name__ == '__main__':
    main()
