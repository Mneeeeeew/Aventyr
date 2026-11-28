from __future__ import annotations

import argparse
import hashlib
import re
from pathlib import Path
from zipfile import ZIP_DEFLATED, ZIP_STORED, ZipFile

from importlib.metadata import distribution


SRC = Path(__file__).resolve().parents[1]


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('work', type=Path)
    parser.add_argument('output', type=Path)
    args = parser.parse_args()
    work = args.work
    summary = (work / 'desktop-results.tsv').read_text(encoding='utf-8-sig')
    results = re.search(r'correct_positive=\d+/(\d+) correct_negative=\d+/(\d+) median_ms=\d+(?:[.,]\d+)?', summary)
    expected = (work / 'test' / 'expected.tsv').read_text(encoding='utf-8').splitlines()
    negatives = sum(row.endswith('\tUNKNOWN') for row in expected)
    if not results or (int(results[1]), int(results[2])) != (len(expected) - negatives, negatives):
        raise ValueError('Desktop recognition results are missing or incomplete')

    items = {
        'aventyr-landmark.aar': work / 'aventyr-landmark.aar',
        'onnxruntime-android-1.28.0.aar': work / 'ort-android.aar',
        'README.txt': SRC / 'README.txt',
        'IntegrationExample.kt': SRC / 'IntegrationExample.kt',
        'validation/desktop-results.tsv': work / 'desktop-results.tsv',
    }
    for name in ('DINOv2', 'Qwen', 'llama.cpp'):
        file = name + '-LICENSE.txt'
        items['licenses/' + file] = work / file
    ort = distribution('onnxruntime')
    for filename in ('LICENSE', 'ThirdPartyNotices.txt'):
        items['licenses/ONNX-Runtime-' + filename] = ort.locate_file('onnxruntime/' + filename)
    for entry in sorted((work / 'pack').rglob('*')):
        if entry.is_file():
            items['pack/' + entry.relative_to(work / 'pack').as_posix()] = entry
    for folder in ('src', 'tools', 'android'):
        for entry in sorted((SRC / folder).rglob('*')):
            if entry.is_file() and '__pycache__' not in entry.parts:
                items['source/' + entry.relative_to(SRC).as_posix()] = entry

    args.output.parent.mkdir(parents=True, exist_ok=True)
    temp = args.output.with_suffix('.zip.partial')
    manifest = []
    with ZipFile(temp, 'w', ZIP_DEFLATED, compresslevel=2) as release:
        for name, path in items.items():
            with path.open('rb') as stream:
                checksum = hashlib.file_digest(stream, 'sha256').hexdigest()
            mode = ZIP_STORED if path.suffix in ('.gguf', '.aar', '.png') else ZIP_DEFLATED
            release.write(path, name, compress_type=mode)
            manifest.append(f'{checksum}  {name}')
        release.writestr('SHA256SUMS.txt', '\n'.join(manifest) + '\n')
    with ZipFile(temp) as release:
        bad_entry = release.testzip()
        if bad_entry:
            raise ValueError(f'Corrupt ZIP entry: {bad_entry}')
    temp.replace(args.output)
    print(f'{args.output.resolve()} ({args.output.stat().st_size:,} bytes, {len(items)} files)')


if __name__ == '__main__':
    main()
