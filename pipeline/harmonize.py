"""Une los datasets en un manifiesto: 3 clases, grupo Fitzpatrick y fuente de la etiqueta.

cls: 0 maligno, 1 benigno, 2 no neoplásico, -1 no maligno sin clase fina (DDI).

v2 (auditoría de etiquetas, 2026-12):
- mappings/conditions.csv manda sobre la etiqueta de origen, también en Fitzpatrick17k
  (antes solo se usaba para SCIN). Clase «exclude» = la imagen no entra al manifiesto.
- Queratosis actínica = benigno en PAD, F17k y SCIN (dermatólogo, 2026-12-11); DDI ya la trata como
  no maligna. Queratosis arsenical y poroqueratosis siguen excluidas hasta confirmar la misma regla.
  DDI no se toca: es la prueba externa con biopsia.
- SCIN: case_id se lee como texto y se valida (un case_id en notación científica junta casos
  distintos y multiplica filas); la unión casos-etiquetas debe ser uno a uno.
- Cada fila guarda por qué tiene su clase (label_rule) y lo excluido va a excluded_labels.csv.
"""
import argparse, ast, re
from pathlib import Path
import pandas as pd

CLASSES = {"malignant": 0, "benign": 1, "non-neoplastic": 2}
EXCLUDE = "exclude"
# PAD-UFES-20. ACK (queratosis actínica) = benigno: premaligna, decisión del dermatólogo (2026-12-11).
PAD = {"BCC": 0, "MEL": 0, "SCC": 0, "NEV": 1, "SEK": 1, "ACK": 1}
COLS = ["path", "source", "patient", "cls", "group", "label_source", "original_label", "label_rule"]


def group_of(fst):
    try:
        v = int(float(fst))
    except (TypeError, ValueError):
        return None
    return {1: "I-II", 2: "I-II", 3: "III-IV", 4: "III-IV", 5: "V-VI", 6: "V-VI"}.get(v)


def norm(s):
    return re.sub(r"[^a-z0-9]+", " ", str(s).lower()).strip()


def index_images(root):
    imgs = {}
    for p in Path(root).rglob("*"):
        if p.suffix.lower() in (".png", ".jpg", ".jpeg") and "__MACOSX" not in p.parts:
            if p.name in imgs and imgs[p.name] != str(p):
                raise SystemExit(f"Dos imágenes con el mismo nombre en {root}: {imgs[p.name]} y {p}")
            imgs[p.name] = str(p)
    return imgs


def find_csv(root, columns):
    """Único CSV que tenga esas columnas. Si hay varios, se detiene: no se elige uno al azar."""
    hits = []
    for p in sorted(Path(root).rglob("*.csv")):
        if "__MACOSX" in p.parts:
            continue
        try:
            if set(columns) <= set(pd.read_csv(p, nrows=1).columns):
                hits.append(p)
        except (ValueError, OSError, UnicodeDecodeError):
            continue
    if len({p.read_bytes() for p in hits}) > 1:  # copias idénticas no son problema
        raise SystemExit(f"Varios CSV con las columnas {sorted(columns)} en {root}: "
                         + ", ".join(str(h) for h in hits) + ". Deja solo uno o usa --scin-csv.")
    return hits[0] if hits else None


def load_mapping(path):
    m = pd.read_csv(path)
    bad = set(m["class"]) - set(CLASSES) - {EXCLUDE}
    if bad:
        raise SystemExit(f"{path}: clases desconocidas {bad}")
    keys = m.condition.map(norm)
    if keys.duplicated().any():
        raise SystemExit(f"{path}: condiciones repetidas {sorted(m.condition[keys.duplicated()])}")
    return {k: (EXCLUDE if c == EXCLUDE else CLASSES[c]) for k, c in zip(keys, m["class"])}


def load_pad(root):
    meta, imgs = find_csv(root, ["patient_id", "diagnostic", "img_id"]), index_images(root)
    if meta is None:
        return []
    rows = []
    for r in pd.read_csv(meta).to_dict("records"):
        rows.append([imgs.get(r["img_id"]), "pad", r["patient_id"], PAD.get(r["diagnostic"]),
                     group_of(r.get("fitspatrick")), "pad_diagnostic", r["diagnostic"], "pad_v2"])
    return rows


def load_f17k(root, manual):
    meta, imgs = find_csv(root, ["md5hash", "fitzpatrick_scale", "label", "three_partition_label"]), index_images(root)
    if meta is None:
        return [], {}
    df = pd.read_csv(meta)
    stems = {Path(n).stem: p for n, p in imgs.items()}
    mapping = {norm(r.label): CLASSES[r.three_partition_label] for r in df.itertuples()}
    rows = []
    for r in df.itertuples():
        k = norm(r.label)
        cls, rule = (manual[k], "conditions.csv") if k in manual else (CLASSES.get(r.three_partition_label), "f17k_three_partition")
        rows.append([stems.get(r.md5hash), "f17k", r.md5hash, cls, group_of(r.fitzpatrick_scale),
                     "fitzpatrick17k", r.label, rule])
    return rows, mapping


def read_scin_csvs(root, csv_dir=None):
    where = Path(csv_dir) if csv_dir else Path(root)
    cases = find_csv(where, ["case_id", "image_1_path"])
    labels = find_csv(where, ["case_id", "weighted_skin_condition_label"])
    if cases is None or labels is None:
        return None
    c = pd.read_csv(cases, dtype={"case_id": str})
    l = pd.read_csv(labels, dtype={"case_id": str})
    for name, d in (("casos", c), ("etiquetas", l)):
        bad = ~d.case_id.str.fullmatch(r"-?\d+")
        if bad.any():
            raise SystemExit(f"SCIN {name}: {int(bad.sum())} case_id no son enteros (p. ej. {d.case_id[bad].iloc[0]!r}). "
                             "El CSV pasó por Excel u otra herramienta que los dejó en notación científica: "
                             "usa el CSV oficial de SCIN.")
        dup = d.case_id.duplicated()
        if dup.any():
            print(f"SCIN {name}: {int(dup.sum())} filas repetidas por case_id; se deja una")
            d.drop_duplicates("case_id", inplace=True)
    print(f"SCIN: {len(c)} casos ({cases}), {len(l)} etiquetas ({labels})")
    return c.merge(l, on="case_id", validate="one_to_one")


def load_scin(root, mapping, unmapped, csv_dir=None, min_weight=0.5):
    df = read_scin_csvs(root, csv_dir)
    if df is None:
        return []
    imgs, rows = index_images(root), []
    for r in df.to_dict("records"):
        try:
            weights = ast.literal_eval(r["weighted_skin_condition_label"])
            name, weight = max(weights.items(), key=lambda kv: kv[1])
        except (ValueError, SyntaxError, AttributeError, TypeError):
            continue
        if weight < min_weight:
            continue
        cls = mapping.get(norm(name))
        if cls is None:
            unmapped[name] = unmapped.get(name, 0) + 1
        fsts = []
        for i in (1, 2, 3):
            m = re.search(r"[1-6]", str(r.get(f"dermatologist_fitzpatrick_skin_type_label_{i}", "")))
            if m:
                fsts.append(int(m.group()))
        if not fsts:
            m = re.search(r"[1-6]", str(r.get("fitzpatrick_skin_type", "")))
            fsts = [int(m.group())] if m else []
        fst = sorted(fsts)[len(fsts) // 2] if fsts else None
        for i in (1, 2, 3):
            p = r.get(f"image_{i}_path")
            if isinstance(p, str):
                rows.append([imgs.get(Path(p).name), "scin", r["case_id"], cls, group_of(fst),
                             "condition_mapping", name, "conditions.csv/f17k"])
    return rows


def load_ddi(root):
    meta, imgs = find_csv(root, ["DDI_file", "skin_tone", "malignant"]), index_images(root)
    if meta is None:
        return []
    rows = []
    for r in pd.read_csv(meta).to_dict("records"):
        mal = str(r["malignant"]).lower() == "true"
        group = {12: "I-II", 34: "III-IV", 56: "V-VI"}.get(int(r["skin_tone"]))
        rows.append([imgs.get(r["DDI_file"]), "ddi", r["DDI_file"], 0 if mal else -1, group, "biopsy", r["disease"], "ddi_biopsy"])
    return rows


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--data", required=True, help="carpeta con pad/ f17k/ scin/ ddi/")
    ap.add_argument("--work", required=True)
    ap.add_argument("--scin-csv", default=None, help="carpeta con scin_cases.csv y scin_labels.csv oficiales")
    a = ap.parse_args()
    data, work = Path(a.data), Path(a.work)
    work.mkdir(parents=True, exist_ok=True)
    manual = load_mapping(Path(__file__).parent / "mappings" / "conditions.csv")
    f17k, mapping = load_f17k(data / "f17k", manual)
    mapping.update(manual)
    unmapped = {}
    rows = load_ddi(data / "ddi") + load_pad(data / "pad") + f17k + load_scin(data / "scin", mapping, unmapped, a.scin_csv)
    if not rows:
        raise SystemExit("No se encontró ningún dataset en " + str(data))
    df = pd.DataFrame(rows, columns=COLS)
    excl = df.cls.astype(str) == EXCLUDE
    (df[excl].groupby(["source", "original_label", "group"], dropna=False).size().rename("imagenes")
     .reset_index().to_csv(work / "excluded_labels.csv", index=False))
    print(f"Excluidas por decisión de etiqueta: {int(excl.sum())} filas")
    print(df[excl].groupby(["source", "original_label"]).size().to_string())
    df = df[~excl].copy()
    df["cls"] = pd.to_numeric(df.cls)
    pd.DataFrame(sorted(unmapped.items(), key=lambda kv: -kv[1]), columns=["condition", "cases"]).to_csv(work / "unmapped_conditions.csv", index=False)
    if unmapped:
        print("Condiciones de SCIN sin clase (quedan fuera):", sum(unmapped.values()), "casos;",
              ", ".join(list(unmapped)[:10]))
    df.to_csv(work / "manifest_raw.csv", index=False)
    print(df.groupby("source").size().to_string())
    print("Con imagen encontrada:")
    print(df.groupby("source").path.count().to_string())
    missing = {"ddi", "pad", "f17k", "scin"} - set(df.source)
    if missing:
        print("AVISO: no se cargó", ", ".join(sorted(missing)))


if __name__ == "__main__":
    main()
