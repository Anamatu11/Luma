"""Retira casos sin imagen, etiqueta o tono, y duplicados. Informa cuántos excluye.

v2: guarda una huella corta (dhash de 64 bits) para buscar casi-duplicados entre particiones
(pipeline/leakage.py) y no deja pasar copias exactas con etiquetas distintas: si la misma imagen
aparece como maligna en una fuente y benigna en otra, se retiran todas las copias (salvo DDI, que
manda por ser biopsia) y se listan en label_conflicts.csv."""
import argparse, json
from pathlib import Path
import numpy as np
import pandas as pd
from PIL import Image


def hashes(path):
    """(dhash de 256 bits para copias exactas, dhash de 64 bits para casi-duplicados)."""
    try:
        img = Image.open(path).convert("L")
        a = np.asarray(img.resize((17, 16)), dtype=np.int16)
        b = np.asarray(img.resize((9, 8)), dtype=np.int16)
    except OSError:
        return None, None
    return np.packbits(a[:, 1:] > a[:, :-1]).tobytes().hex(), np.packbits(b[:, 1:] > b[:, :-1]).tobytes().hex()


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--work", required=True)
    work = Path(ap.parse_args().work)
    df = pd.read_csv(work / "manifest_raw.csv", dtype={"patient": str})
    report = {"total": len(df)}
    for col, key in [("path", "sin_imagen"), ("cls", "sin_etiqueta"), ("group", "sin_tono")]:
        report[key] = int(df[col].isna().sum())
        df = df[df[col].notna()]
    h = [hashes(p) for p in df.path]
    df = df.assign(hash=[x[0] for x in h], hash64=[x[1] for x in h])
    report["imagen_ilegible"] = int(df.hash.isna().sum())
    df = df[df.hash.notna()]

    # Copias exactas con etiqueta distinta (DDI aparte: su etiqueta es de biopsia y manda)
    nonddi = df[df.source != "ddi"]
    n_cls = nonddi.groupby("hash").cls.nunique()
    bad = set(n_cls[n_cls > 1].index) - set(df.hash[df.source == "ddi"])
    conflicts = df[df.hash.isin(bad)]
    conflicts.sort_values("hash").to_csv(work / "label_conflicts.csv", index=False)
    report["copias_con_etiqueta_distinta"] = int(len(conflicts))
    df = df[~df.hash.isin(bad)]

    before = len(df)
    df = df.drop_duplicates("hash")  # DDI va primero: sus copias nunca entran a entrenamiento
    report["duplicados"] = before - len(df)
    report["final"] = len(df)
    df.assign(cls=df.cls.astype(int)).drop(columns="hash").to_csv(work / "manifest.csv", index=False)
    (work / "audit.json").write_text(json.dumps(report, indent=2))
    print(json.dumps(report, indent=2))
    print(pd.crosstab([df.source, df.group], df.cls).to_string())


if __name__ == "__main__":
    main()
