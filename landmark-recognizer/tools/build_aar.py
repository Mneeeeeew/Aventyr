from __future__ import annotations

import argparse
import hashlib
import io
import os
import subprocess
import tarfile
from pathlib import Path, PurePosixPath
from zipfile import ZIP_DEFLATED, ZipFile

from elftools.elf.dynamic import DynamicSegment
from elftools.elf.elffile import ELFFile


SRC = Path(__file__).resolve().parents[1]
RUNTIME_SHA = '5d63f9a6669b24fea23a592bd49e840522c82895ed9830b4da4187d3a42113f6'
ANDROID_SYSTEM = {'libc.so', 'libdl.so', 'libm.so', 'liblog.so', 'libandroid.so'}


def build_classes(javac, work):
    with ZipFile(work / 'ort-android.aar') as ort:
        (work / 'ort-android-classes.jar').write_bytes(ort.read('classes.jar'))
    output = work / 'classes'
    output.mkdir(exist_ok=True)
    libraries = ('android-stubs.jar', 'ort-android-classes.jar', 'json.jar')
    classpath = os.pathsep.join(str(work / name) for name in libraries)
    sources = sorted((SRC / 'src').rglob('*.java'))
    subprocess.run([str(javac), '--release', '8', '-encoding', 'UTF-8', '-classpath', classpath,
                    '-d', str(output), *(str(path) for path in sources)], check=True)
    jar = io.BytesIO()
    with ZipFile(jar, 'w', ZIP_DEFLATED) as compiled:
        for entry in sorted(output.rglob('*.class')):
            compiled.write(entry, entry.relative_to(output).as_posix())
    return jar.getvalue()


def needed_libraries(data):
    elf = ELFFile(io.BytesIO(data))
    assert elf['e_machine'] == 'EM_AARCH64'
    assert all(seg['p_align'] >= 16384 for seg in elf.iter_segments() if seg['p_type'] == 'PT_LOAD')
    return {tag.needed for seg in elf.iter_segments() if isinstance(seg, DynamicSegment)
            for tag in seg.iter_tags('DT_NEEDED')}


def native_libraries(path):
    with path.open('rb') as source:
        if hashlib.file_digest(source, 'sha256').hexdigest() != RUNTIME_SHA:
            raise ValueError('Unexpected SHA256 for llama.cpp Android release')
    with tarfile.open(path) as release:
        files = {PurePosixPath(x.name).name: x for x in release.getmembers() if x.isfile()}
        names = ['llama-server', *(n for n in files if n.startswith('libggml-cpu-') and '.so' in n)]
        packed = {}
        while names:
            name = names.pop()
            if name in packed or name in ANDROID_SYSTEM:
                continue
            with release.extractfile(files[name]) as entry:
                packed[name] = entry.read()
            names.extend(needed_libraries(packed[name]))
        with release.extractfile(files['LICENSE']) as entry:
            license_text = entry.read()
    packed['libaventyr_qwen_server.so'] = packed.pop('llama-server')
    return packed, license_text


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('work', type=Path)
    parser.add_argument('javac', type=Path)
    args = parser.parse_args()
    output = args.work / 'aventyr-landmark.aar'
    jar = build_classes(args.javac, args.work)
    libraries, notice = native_libraries(args.work / 'llama-android.tgz')
    with ZipFile(output, 'w', ZIP_DEFLATED, compresslevel=4) as aar:
        aar.write(SRC / 'android' / 'AndroidManifest.xml', 'AndroidManifest.xml')
        aar.write(SRC / 'android' / 'aventyr_loopback.xml', 'res/xml/aventyr_loopback.xml')
        aar.writestr('classes.jar', jar)
        aar.writestr('R.txt', 'int xml aventyr_loopback 0x0\n')
        aar.writestr('proguard.txt', '-keep class ai.onnxruntime.** { *; }\n')
        for name, binary in sorted(libraries.items()):
            aar.writestr('jni/arm64-v8a/' + name, binary)
    (args.work / 'llama.cpp-LICENSE.txt').write_bytes(notice)
    print(f'{output.resolve()} ({output.stat().st_size:,} bytes), {len(libraries)} ARM64 files')


if __name__ == '__main__':
    main()
