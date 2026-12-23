"""Punto de operación v2: umbral sobre p(maligno) elegido SOLO con validación.

Regla: el umbral más alto con el que cada grupo de tono de VALIDACIÓN llega a --target de
sensibilidad (por defecto 0,80, con margen sobre el 0,75 de la compuerta). Es un único umbral para
todos: la app no necesita saber el tono de la persona.

Escribe en la carpeta de la corrida:
  threshold.json         umbral y cómo se eligió
  equity_card_op.json    compuerta con la regla v2 en prueba interna + DDI
y muestra validación y prueba con la sensibilidad, especificidad y tasa de alertas de cada grupo.

Uso: python -m ml.operating_point --run RUNS/model_b_mnv3l_v2 [--target 0.80]
Con --pred predictions_int8.csv aplica el MISMO umbral al modelo INT8 (no lo vuelve a elegir)."""
import argparse, json
from pathlib import Path
import numpy as np
import pandas as pd

from gate.equity_card import build

GROUPS = ["I-II", "III-IV", "V-VI"]


def choose(val, target, groups=GROUPS):
    ts = []
    for g in groups:
        p = np.sort(val.p0[(val.group == g) & (val.cls == 0)].to_numpy())[::-1]
        if len(p) == 0:
            raise SystemExit(f"Validación sin malignos en {g}: no se puede elegir el umbral")
        ts.append(p[int(np.ceil(target * len(p))) - 1])
    return float(min(ts))


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--run", required=True)
    ap.add_argument("--target", type=float, default=0.80)
    ap.add_argument("--pred", default="predictions.csv")
    a = ap.parse_args()
    run = Path(a.run)
    tau = json.loads((run / "tau.json").read_text())["tau"]
    tfile = run / "threshold.json"
    if a.pred == "predictions.csv":
        val = pd.read_csv(run / "predictions_val.csv")
        t = choose(val, a.target)
        tfile.write_text(json.dumps({"threshold": t, "target_sensitivity_val": a.target,
                                     "chosen_on": "validation", "rule": "mínimo entre grupos"}, indent=2))
        vcard = build(val, tau, run.name + " (validación)", t)
        cols = ["n_malignant", "sensitivity", "specificity", "alert_rate", "auroc"]
        print(f"Umbral elegido en validación: {t:.4g}")
        print("VALIDACIÓN\n" + pd.DataFrame(vcard["groups"]).T[cols].to_string())
    else:
        t = json.loads(tfile.read_text())["threshold"]
        print(f"Umbral de validación (sin cambiar): {t:.4g}")
    card = build(pd.read_csv(run / a.pred), tau, run.name, t)
    name = "equity_card_op.json" if a.pred == "predictions.csv" else f"equity_card_op_{Path(a.pred).stem}.json"
    (run / name).write_text(json.dumps(card, indent=2, ensure_ascii=False))
    cols = ["n_malignant", "sensitivity", "ci_low", "ci_high", "specificity", "alert_rate", "auroc"]
    print("PRUEBA (interna + DDI)\n" + pd.DataFrame(card["groups"]).T[cols].to_string())
    for src, m in card["by_source"].items():
        print(f"  {src:8s}", {g: (None if v["sensitivity"] is None else round(v["sensitivity"], 3),
                                 None if v["specificity"] is None else round(v["specificity"], 3)) for g, v in m.items()},
              "(sensibilidad, especificidad)")
    print("Compuerta:", json.dumps(card["gate"], ensure_ascii=False))


if __name__ == "__main__":
    main()
