"""Evalúa el .ms INT8, repite la compuerta y arma el paquete para la app.
No importa mindspore: corre en un proceso aparte solo con mindspore_lite."""
import argparse, json, shutil
from pathlib import Path
import numpy as np
import pandas as pd
import mindspore_lite as mslite

from gate.equity_card import build


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--work", required=True)
    ap.add_argument("--out", required=True)
    ap.add_argument("--model", choices=["a", "b"], required=True)
    ap.add_argument("--tag", default="", help="sufijo de la corrida (model_b_<tag>)")
    ap.add_argument("--version", default="0.1")
    a = ap.parse_args()
    work, run = Path(a.work), Path(a.out) / (f"model_{a.model}_{a.tag}" if a.tag else f"model_{a.model}")  # sin importar ml.runtime: arrastra mindspore
    ms_file = run / "luma_int8.ms"
    ctx = mslite.Context()
    ctx.target = ["cpu"]
    model = mslite.Model()
    model.build_from_file(str(ms_file), mslite.ModelType.MINDIR_LITE, ctx)
    inp = model.get_inputs()[0]
    shape = list(inp.shape)
    nhwc = shape[-1] == 3
    print("Entrada:", inp.name, shape, inp.dtype)

    def run_one(img):
        x = img.astype(np.float32) / 255.0
        x = x[None] if nhwc else x.transpose(2, 0, 1)[None]
        tensors = model.get_inputs()
        tensors[0].set_data_from_numpy(np.ascontiguousarray(x))
        return model.predict(tensors)[0].get_data_to_numpy().reshape(-1).copy()

    parts = []
    for split in ("test", "external"):
        if (work / f"{split}.csv").exists():
            df = pd.read_csv(work / f"{split}.csv")
            x = np.load(work / f"x_{split}.npy", mmap_mode="r")
            df[["p0", "p1", "p2"]] = np.stack([run_one(np.asarray(i)) for i in x])
            parts.append(df)
    pred = pd.concat(parts)
    pred.to_csv(run / "predictions_int8.csv", index=False)
    tau = json.loads((run / "tau.json").read_text())["tau"]
    # v2: si hay punto de operación (ml/operating_point.py), la compuerta y la app usan ese umbral
    tfile = run / "threshold.json"
    t = json.loads(tfile.read_text())["threshold"] if tfile.exists() else None
    print("Regla:", "argmax + τ (v1)" if t is None else f"p(maligno) >= {t:.4g} (v2)")
    name = f"Modelo {a.model.upper()}{' ' + a.tag if a.tag else ''} v{a.version}"
    card = build(pred, tau, name, t)
    fp32 = build(pd.read_csv(run / "predictions.csv"), tau, name, t)

    # La cuantización no puede empeorar sensibilidad ni brecha en más de 2 puntos
    worse = [g for g, v in card["groups"].items()
             if v["sensitivity"] is not None and fp32["groups"][g]["sensitivity"] - v["sensitivity"] > 0.02 + 1e-9]
    gap, base = card["gate"]["gap"], fp32["gate"]["gap"]
    if worse or (gap is not None and base is not None and gap - base > 0.02 + 1e-9):
        card["gate"].update(status="blocked", reason="La cuantización empeora más de 2 puntos: " + (", ".join(worse) or "brecha"))
    size = ms_file.stat().st_size / 1e6
    if size > 50:
        card["gate"].update(status="blocked", reason=f"Modelo de {size:.1f} MB (máximo 50)")
    card["size_mb"] = round(size, 2)

    approved = card["gate"]["status"] == "publishable"
    dest = run / ("app_bundle" if approved else "app_bundle_NO_APROBADO")
    for old in run.glob("app_bundle*"):
        shutil.rmtree(old)
    dest.mkdir()
    shutil.copy(ms_file, dest / "luma.ms")
    cfg = json.loads((run / "config.json").read_text())
    if cfg.get("ddi") == "todo":
        card["aviso"] = ("Este modelo se ajustó con TODO DDI: sus métricas sobre DDI no son una evaluación. "
                         "Reportar equity_card_op.json (sección 7) y ddicv_<base>/equity_card.json (sección 8).")
        # La compuerta que vale es la de la validación cruzada; aquí solo se comprueba que INT8 no se aleje de FP32
        cv = run.parent / f"ddicv_{cfg['finetuned_from']}" / "equity_card.json"
        drift = card["gate"]["status"] == "blocked" and card["gate"]["reason"].startswith("La cuantización")
        if not drift:
            cv_gate = json.loads(cv.read_text())["gate"] if cv.exists() else {"status": "inconclusive", "reason": "falta ddicv"}
            card["gate"] = {**cv_gate, "reason": "compuerta de la validación cruzada con DDI: " + cv_gate["reason"]}
    card["input"] = {"shape": shape, "layout": "NHWC" if nhwc else "NCHW", "range": "RGB 0..1",
                     "crop": "centrado cuadrado, 224x224"}
    card["output"] = ["Maligno", "Benigno", "No neoplásico"]
    card["app_rule"] = ({"malignant_alert_if": "p[0] >= threshold", "threshold": t,
                         "else_inconclusive_if": "max(p) < tau", "tau": tau} if t is not None
                        else {"malignant_if": "argmax(p) == 0 and max(p) >= tau", "tau": tau})
    (dest / "model_card.json").write_text(json.dumps(card, indent=2, ensure_ascii=False))
    print(json.dumps(card["gate"], indent=2, ensure_ascii=False))
    print("Paquete:", dest)


if __name__ == "__main__":
    main()
