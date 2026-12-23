"""Aplica la compuerta a un modelo y escribe la tarjeta de equidad en JSON.

Con --threshold-file (threshold.json de ml/operating_point.py) usa la regla v2: «maligno» si
p(maligno) >= umbral elegido en validación. Sin él, la regla v1 (argmax + τ)."""
import argparse, json, datetime
from pathlib import Path
import pandas as pd
import yaml

from gate.decision import decide
from gate.metrics import by_group, z_value


def build(predictions, tau, name, threshold=None):
    cfg = yaml.safe_load((Path(__file__).parent / "thresholds.yaml").read_text())
    z = z_value(cfg.get("confidence_level", 0.95))
    m = by_group(predictions, tau, cfg["groups"], threshold, z)
    rule = ("argmax y max p >= τ" if threshold is None
            else f"maligno si p(maligno) >= {threshold:.4g}; si no, no concluyente si max p < τ")
    card = {"model": name, "date": datetime.date.today().isoformat(), "tau": tau, "threshold": threshold,
            "decision_rule": rule, "thresholds": cfg, "gate": decide(m, cfg), "groups": m,
            "label_sources": predictions.label_source.value_counts().to_dict() if "label_source" in predictions else {},
            "datasets": predictions.source.value_counts().to_dict() if "source" in predictions else {}}
    if "source" in predictions:
        card["by_source"] = {("ddi" if s else "interna"): by_group(d, tau, cfg["groups"], threshold, z)
                             for s, d in predictions.groupby(predictions.source == "ddi")}
    return card


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--run", required=True)
    ap.add_argument("--predictions", default="predictions.csv")
    ap.add_argument("--card", default=None)
    ap.add_argument("--threshold-file", default=None, help="threshold.json: activa la regla v2")
    a = ap.parse_args()
    run = Path(a.run)
    tau = json.loads((run / "tau.json").read_text())["tau"]
    t = json.loads(Path(a.threshold_file).read_text())["threshold"] if a.threshold_file else None
    card_name = a.card or ("equity_card_op.json" if t is not None else "equity_card.json")
    card = build(pd.read_csv(run / a.predictions), tau, run.name, t)
    (run / card_name).write_text(json.dumps(card, indent=2, ensure_ascii=False))
    print(card["decision_rule"])
    print(json.dumps(card["gate"], indent=2, ensure_ascii=False))
    cols = ["n_malignant", "sensitivity", "ci_low", "ci_high", "specificity", "alert_rate", "auroc", "inconclusive_rate"]
    print(pd.DataFrame(card["groups"]).T[cols].to_string())
    for src, m in card.get("by_source", {}).items():
        print(src, {g: None if v["sensitivity"] is None else round(v["sensitivity"], 3) for g, v in m.items()})


if __name__ == "__main__":
    main()
