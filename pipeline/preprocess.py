"""Recorte central, 224x224 y caché en un .npy por partición; media y desviación solo de train."""
import argparse, json
from pathlib import Path
import numpy as np
import pandas as pd
from PIL import Image, ImageOps

SIZE = 224


def load(path):
    img = ImageOps.exif_transpose(Image.open(path)).convert("RGB")
    return np.asarray(ImageOps.fit(img, (SIZE, SIZE), Image.BILINEAR), dtype=np.uint8)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--work", required=True)
    work = Path(ap.parse_args().work)
    df = pd.read_csv(work / "manifest.csv")
    for split, part in df.groupby("split"):
        out = np.lib.format.open_memmap(work / f"x_{split}.npy", "w+", np.uint8, (len(part), SIZE, SIZE, 3))
        for i, p in enumerate(part.path):
            out[i] = load(p)
        out.flush()
        part.to_csv(work / f"{split}.csv", index=False)
        print(split, len(part))
    x = np.load(work / "x_train.npy", mmap_mode="r")
    s, s2, n = np.zeros(3), np.zeros(3), 0
    for i in range(0, len(x), 256):
        b = x[i:i + 256].reshape(-1, 3) / 255.0
        s += b.sum(0); s2 += (b ** 2).sum(0); n += len(b)
    mean = s / n
    stats = {"mean": mean.tolist(), "std": np.sqrt(s2 / n - mean ** 2).tolist()}
    (work / "stats.json").write_text(json.dumps(stats))
    print(stats)


if __name__ == "__main__":
    main()
