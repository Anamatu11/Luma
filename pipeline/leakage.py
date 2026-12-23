"""Casi-duplicados entre particiones (v2).

El dhash de 64 bits de audit.py casi no cambia si la misma foto se recomprime, se reescala o se
recorta un poco. Si una imagen de entrenamiento se parece tanto (distancia de Hamming <= --max-bits)
a una de validación, prueba o DDI, la de la partición «menor» se retira:
external (DDI) > test > val > train. Así la prueba no mide memoria de fotos ya vistas.
Sale en leakage.csv (pares) y en el resumen de audit.json."""
import argparse, json
from pathlib import Path
import numpy as np
import pandas as pd

ORDER = ["train", "val", "test", "external"]
POP = np.array([bin(i).count("1") for i in range(256)], np.uint8)


def to_u64(hexes):
    return np.array([int(h, 16) for h in hexes], dtype=np.uint64)


def near(a, b, max_bits, chunk=512):
    """Para cada fila de a: índice de una fila de b a <= max_bits, o -1."""
    out = np.full(len(a), -1, np.int64)
    if len(a) == 0 or len(b) == 0:
        return out, np.zeros(len(a), np.int16)
    best = np.zeros(len(a), np.int16)
    for i in range(0, len(a), chunk):
        x = (a[i:i + chunk, None] ^ b[None, :]).view(np.uint8).reshape(min(chunk, len(a) - i), len(b), 8)
        d = POP[x].sum(2, dtype=np.int16)
        j = d.argmin(1)
        dist = d[np.arange(len(j)), j]
        hit = dist <= max_bits
        out[i:i + chunk][hit] = j[hit]
        best[i:i + chunk] = dist
    return out, best


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--work", required=True)
    ap.add_argument("--max-bits", type=int, default=4)
    a = ap.parse_args()
    work = Path(a.work)
    df = pd.read_csv(work / "manifest.csv", dtype={"patient": str, "hash64": str})
    h = to_u64(df.hash64)
    drop, pairs = np.zeros(len(df), bool), []
    for k, low in enumerate(ORDER[:-1]):
        li = np.flatnonzero((df.split == low).to_numpy())
        hi = np.flatnonzero(df.split.isin(ORDER[k + 1:]).to_numpy())
        j, dist = near(h[li], h[hi], a.max_bits)
        hit = j >= 0
        drop[li[hit]] = True
        for x, y, d in zip(li[hit], hi[j[hit]], dist[hit]):
            pairs.append({"retirada": df.path.iat[x], "split_retirada": low, "se_parece_a": df.path.iat[y],
                          "split_otra": df.split.iat[y], "bits": int(d),
                          "cls_retirada": int(df.cls.iat[x]), "cls_otra": int(df.cls.iat[y])})
    pd.DataFrame(pairs).to_csv(work / "leakage.csv", index=False)
    summary = df[drop].groupby(["split", "source"]).size().to_dict()
    print(f"Casi-duplicados retirados (<= {a.max_bits} bits): {int(drop.sum())}",
          {f"{s}/{src}": int(n) for (s, src), n in summary.items()})
    rep_file = work / "audit.json"
    rep = json.loads(rep_file.read_text()) if rep_file.exists() else {}
    rep["casi_duplicados_entre_particiones"] = int(drop.sum())
    rep["casi_duplicados_max_bits"] = a.max_bits
    rep_file.write_text(json.dumps(rep, indent=2))
    df[~drop].to_csv(work / "manifest.csv", index=False)
    print(pd.crosstab([df[~drop].split, df[~drop].group], df[~drop].cls).to_string())


if __name__ == "__main__":
    main()
