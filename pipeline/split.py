"""División (por defecto) 60/15/25 por paciente, estratificada por clase y grupo. DDI queda como prueba externa."""
import argparse
from pathlib import Path
import numpy as np
import pandas as pd


def assign(df, seed=42, fractions=(0.60, 0.15, 0.25)):
    df = df.copy()
    df["pid"] = df.source + ":" + df.patient.astype(str)
    df["split"] = "external"
    inner = df[df.source != "ddi"]
    # Estrato del paciente: si tiene alguna lesión maligna manda esa (cls menor)
    first = inner.sort_values("cls").groupby("pid").first()
    rng = np.random.default_rng(seed)
    where = {}
    for _, ids in first.groupby(["cls", "group"]).groups.items():
        ids = rng.permutation(sorted(ids))
        n = len(ids)
        a, b = int(round(n * fractions[0])), int(round(n * (fractions[0] + fractions[1])))
        for i, pid in enumerate(ids):
            where[pid] = "train" if i < a else "val" if i < b else "test"
    df.loc[inner.index, "split"] = inner.pid.map(where)
    return df


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--work", required=True)
    ap.add_argument("--fractions", type=float, nargs=3, default=(0.60, 0.15, 0.25), help="train val test")
    a = ap.parse_args()
    if abs(sum(a.fractions) - 1) > 1e-6:
        raise SystemExit("--fractions debe sumar 1")
    work = Path(a.work)
    df = assign(pd.read_csv(work / "manifest.csv", dtype={"patient": str, "hash64": str}), fractions=a.fractions)
    assert (df.groupby("pid").split.nunique() == 1).all(), "paciente en dos particiones"
    df.to_csv(work / "manifest.csv", index=False)
    print(pd.crosstab([df.split, df.group], df.cls).to_string())


if __name__ == "__main__":
    main()
