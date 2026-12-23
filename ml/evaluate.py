"""Fija τ solo con validación y guarda las probabilidades de validación, prueba y externa.

v2: también guarda predictions_val.csv, que ml/operating_point.py usa para elegir el umbral
sobre p(maligno) sin mirar la prueba."""
import argparse, json
from pathlib import Path
import numpy as np
import pandas as pd
import mindspore as ms

from ml.models.pretrained import build_net
from ml.runtime import run_dir, setup
from ml.train import predict


def load_net(work, run, ckpt="best.ckpt"):
    stats = json.loads((work / "stats.json").read_text())
    cfg = json.loads((run / "config.json").read_text())
    net = build_net(cfg.get("arch", "luma"), stats, cfg.get("width", 32))  # sin descargar pesos: salen del ckpt
    missing, _ = ms.load_param_into_net(net, ms.load_checkpoint(str(run / ckpt)))
    if missing:
        raise SystemExit(f"{ckpt} no corresponde a {cfg.get('arch', 'luma')}: faltan {missing[:3]}...")
    net.set_train(False)
    return net


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--work", required=True)
    ap.add_argument("--out", required=True)
    ap.add_argument("--model", choices=["a", "b"], required=True)
    ap.add_argument("--tag", default="", help="sufijo de la corrida (model_b_<tag>)")
    ap.add_argument("--abstention", type=float, default=0.15, help="fracción no concluyente en validación")
    ap.add_argument("--tta", action="store_true", help="promedia espejos; la app tendría que hacer lo mismo")
    a = ap.parse_args()
    work, run = Path(a.work), run_dir(a.out, a.model, a.tag)
    setup()
    net = load_net(work, run)
    parts = {}
    for split in ("val", "test", "external"):
        if (work / f"{split}.csv").exists():
            df = pd.read_csv(work / f"{split}.csv")
            df[["p0", "p1", "p2"]] = predict(net, np.load(work / f"x_{split}.npy", mmap_mode="r"), tta=a.tta)
            parts[split] = df
    tau = float(np.quantile(parts["val"][["p0", "p1", "p2"]].to_numpy().max(1), a.abstention))
    (run / "tau.json").write_text(json.dumps({"tau": tau, "abstention": a.abstention, "tta": a.tta}))
    parts["val"].to_csv(run / "predictions_val.csv", index=False)
    pd.concat([parts[s] for s in ("test", "external") if s in parts]).to_csv(run / "predictions.csv", index=False)
    print("tau =", round(tau, 4), "| TTA" if a.tta else "")


if __name__ == "__main__":
    main()
