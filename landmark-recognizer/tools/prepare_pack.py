from __future__ import annotations

import argparse
import json
import shutil
import sys
from pathlib import Path

import numpy as np
import onnx
import onnxruntime as ort
import torch
from transformers import Dinov2Model


ROOT = Path(__file__).resolve().parents[2]
BENCH = ROOT / 'work' / 'landmark-check'
sys.path.insert(0, str(BENCH))
from benchmark import CLASSES, load_photo, test_cases

IDS = {'A': 'STATION', 'B': 'YELLOW_HOUSE', 'C': 'CITY_HALL', 'D': 'RELIGIOUS_COMMUNITY',
       'E': 'ST_OLGA_CHURCH', 'F': 'ST_JOSEPH_CHURCH'}


class DinoEmbedding(torch.nn.Module):
    def __init__(self):
        super().__init__()
        self.dino = Dinov2Model.from_pretrained(BENCH / 'dinov2-small', local_files_only=True,
                                               attn_implementation='eager')

    def forward(self, pixels):
        vector = self.dino(pixel_values=pixels).last_hidden_state[:, 0, :]
        return torch.nn.functional.normalize(vector, dim=-1)


def export_dino(path):
    torch.set_num_threads(4)
    model = DinoEmbedding().eval()
    generator = torch.Generator().manual_seed(5)
    example = torch.randn((1, 3, 224, 224), generator=generator)
    with torch.inference_mode():
        torch.onnx.export(model, (example,), path, input_names=['pixels'], output_names=['embedding'],
                          opset_version=17, dynamo=False)
        expected = model(example).numpy()
    onnx.checker.check_model(str(path))
    options = ort.SessionOptions()
    options.intra_op_num_threads = 4
    session = ort.InferenceSession(path, sess_options=options, providers=['CPUExecutionProvider'])
    actual = session.run(None, {'pixels': example.numpy()})[0]
    np.testing.assert_allclose(actual, expected, atol=2e-5, rtol=2e-4)
    print(f'DINOv2 export verified, max absolute error {np.max(np.abs(actual - expected)):.2g}', flush=True)


def prepare_pack(pack, test):
    models = pack / 'models'
    refs = pack / 'references'
    refs.mkdir(parents=True, exist_ok=True)
    models.mkdir(parents=True, exist_ok=True)
    export_dino(models / 'dinov2-small.onnx')
    qwen = BENCH / 'qwen' / '0.8b'
    shutil.copyfile(qwen / 'Qwen3.5-0.8B-Q4_0.gguf', models / 'qwen3.5-0.8b-q4_0.gguf')
    shutil.copyfile(qwen / 'mmproj-Qwen3.5-0.8B-Q8_0.gguf', models / 'qwen3.5-0.8b-mmproj-q8_0.gguf')
    items = []
    for label, (group, indices, _) in CLASSES.items():
        landmark = IDS[label]
        files = []
        for index, source in enumerate(indices, 1):
            name = f'{landmark}-{index}.png'
            load_photo(group, source).save(refs / name)
            files.append(name)
        items.append({'id': landmark, 'name': group, 'segments': [], 'photos': files})
    catalogue = {'version': 1, 'landmarks': items}
    (pack / 'catalogue.json').write_text(json.dumps(catalogue, indent=2, ensure_ascii=False) + '\n', encoding='utf-8')

    test.mkdir(parents=True, exist_ok=True)
    entries = []
    for index, (label, group, source) in enumerate(test_cases(), 1):
        name = f'frame-{index:02d}.png'
        load_photo(group, source).save(test / name)
        entries.append(f'{name}\t{IDS.get(label, "UNKNOWN")}')
    (test / 'expected.tsv').write_text('\n'.join(entries) + '\n', encoding='utf-8')


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('pack', type=Path)
    parser.add_argument('test', type=Path)
    args = parser.parse_args()
    prepare_pack(args.pack, args.test)


if __name__ == '__main__':
    main()
