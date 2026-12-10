"""Compares a built pack with the original textures: size, average colour, how much is visible, and the animation files."""
import io
import sys
import zipfile

import numpy as np
from PIL import Image

import build_pack

files, _ = build_pack.sources(sys.argv[1])
worst = []
with zipfile.ZipFile(sys.argv[2]) as pack:
    names = set(pack.namelist())
    read = lambda data: np.asarray(Image.open(io.BytesIO(data)).convert('RGBA')).astype(float)
    for name, data in files.items():
        if name not in names:
            print('missing', name)
        elif name.endswith('.png'):
            old, new = read(data), read(pack.read(name))
            if '/gui/' in name or '/font/' in name:  # drawn anew: only the shape has to match
                if abs(new.shape[0] * old.shape[1] - new.shape[1] * old.shape[0]) > 0:
                    print('shape', name, old.shape, new.shape)
                continue
            scale = new.shape[0] / old.shape[0]
            if scale not in (2, 4) or new.shape[1] != old.shape[1] * scale:
                print('size', name, old.shape, new.shape)
            mean = lambda a: (a[..., :3] * a[..., 3:]).sum((0, 1)) / max(1, a[..., 3].sum())
            worst.append((abs(mean(old) - mean(new)).max(), abs(old[..., 3].mean() - new[..., 3].mean()), name))
print('largest change of colour:', *(f'{c:.1f} {n}' for c, _, n in sorted(worst, reverse=True)[:8]), sep='\n  ')
print('largest change of visible area:', *(f'{a:.1f} {n}' for a, n in sorted(((a, n) for _, a, n in worst), reverse=True)[:12]), sep='\n  ')
