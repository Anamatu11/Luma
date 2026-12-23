"""Ajuste con DDI por validación cruzada de 5 partes (opcional, v2).

DDI es la causa principal del bloqueo: sus lesiones están todas biopsiadas y vienen de otra
clínica, y el modelo casi no separa sus malignos de sus benignos. Aquí el modelo ya entrenado
(--base) se ajusta unas épocas con entrenamiento normal + 3 partes de DDI, elige el umbral con
validación interna + 1 parte de DDI y se evalúa en la parte restante; rota 5 veces.
Cada imagen de DDI se evalúa con un modelo que no la vio ni la usó para el umbral.

Consecuencia que hay que escribir en el informe: DDI deja de ser una prueba externa «virgen»;
pasa a evaluarse fuera de parte (validación cruzada por imagen, estratificada por clase y tono).

DDI solo dice maligno (cls 0) o no maligno (cls -1). Para cls -1 la pérdida es
-log(1 - p(maligno)); para el resto, la entropía cruzada de siempre.

Uso: python -m ml.ddi_cv --work WORK --out RUNS --base model_b_mnv3l_v2 [--final]
Si Colab se corta, vuelve a correr la misma línea: las partes terminadas se saltan."""
import argparse, datetime, gc, json, shutil, time
from pathlib import Path
import numpy as np
import pandas as pd
import mindspore as ms
from mindspore import nn, ops
from sklearn.metrics import roc_auc_score

from gate.equity_card import build
from ml.evaluate import load_net
from ml.losses import sample_weights
from ml.operating_point import choose
from ml.runtime import setup
from ml.train import augment, predict, to_drive, to_tensor

P = ["p0", "p1", "p2"]


def assign_folds(df, k, seed=42):
    """Partes estratificadas por clase x grupo (DDI no tiene identificador de paciente)."""
    rng = np.random.default_rng(seed)
    fold = np.zeros(len(df), int)
    for _, idx in df.groupby(["cls", "group"]).indices.items():
        for i, j in enumerate(rng.permutation(idx)):
            fold[j] = i % k
    return fold


def finetune(net, tr, xtr, dd, xdd, model, a, rng):
    rows = pd.concat([tr.assign(_src=0, _i=np.arange(len(tr))),
                      dd.assign(_src=1, _i=np.arange(len(dd)))], ignore_index=True)
    # Pesos por fuente: DDI tiene su propia clase -1; juntarla con train la deja como una celda
    # diminuta con el peso máximo y hunde a los malignos de DDI (hasta ~30 veces menos peso).
    w_all = np.concatenate([sample_weights(tr, model), sample_weights(dd, model)])
    y_all = rows.cls.to_numpy(np.int32)
    src_all, i_all = rows._src.to_numpy(), rows._i.to_numpy()
    n_tr = min(a.train_per_epoch, len(tr))
    steps = (n_tr + len(dd) * a.ddi_repeat) // a.batch
    lr = nn.cosine_decay_lr(a.lr * 0.1, a.lr, steps * a.epochs, steps, a.epochs)
    opt = nn.AdamWeightDecay(net.trainable_params(), learning_rate=lr, weight_decay=0.01)

    def forward(x, t, w):
        lp = ops.log_softmax(net(x), 1)
        ce = -ops.gather_elements(lp, 1, ops.maximum(t, 0).view(-1, 1)).view(-1)
        not_mal = -ops.log(1.0 - ops.exp(lp[:, 0]) + 1e-6)
        return (ops.where(t < 0, not_mal, ce) * w).mean()

    grad = ms.value_and_grad(forward, None, opt.parameters)

    @ms.jit
    def step(x, t, w):
        loss, g = grad(x, t, w)
        opt(g)
        return loss

    ddi_rows = np.flatnonzero(src_all == 1)
    for epoch in range(a.epochs):
        net.set_train(True)
        pick = rng.permutation(np.concatenate([rng.choice(len(tr), n_tr, replace=False), np.tile(ddi_rows, a.ddi_repeat)]))
        total, t0 = 0.0, time.time()
        for s in range(steps):
            idx = pick[s * a.batch:(s + 1) * a.batch]
            src, ii = src_all[idx], i_all[idx]
            xb = np.empty((len(idx),) + xtr.shape[1:], np.uint8)
            m = src == 0
            if m.any():
                order = np.argsort(ii[m])
                xb[np.flatnonzero(m)[order]] = np.asarray(xtr[np.sort(ii[m])])
            if (~m).any():
                xb[~m] = xdd[ii[~m]]
            xb = augment(xb, rng)
            total += float(step(to_tensor(xb), ms.Tensor(y_all[idx]), ms.Tensor(w_all[idx])).asnumpy())
        print(f"  época {epoch + 1}/{a.epochs} pérdida {total / steps:.4f} ({time.time() - t0:.0f}s)", flush=True)


def card_from_decisions(df, tau, name):
    """Compuerta con decisiones ya tomadas (columna said), con el umbral propio de cada parte."""
    d = df.copy()
    d["p0"] = np.where(d.said, 1.0, 0.0)  # la decisión, para by_group con umbral 0,5
    card = build(d, tau, name, 0.5)

    def fix_auroc(groups, part):  # el AUROC sí se calcula con la probabilidad real
        for g, v in groups.items():
            q = part[part.group == g]
            mal = (q.cls == 0).to_numpy()
            v["auroc"] = float(roc_auc_score(mal, q.p0)) if 0 < mal.sum() < len(q) else None

    fix_auroc(card["groups"], df)
    for s, part in df.groupby(df.source == "ddi"):
        fix_auroc(card["by_source"]["ddi" if s else "interna"], part)
    card["decision_rule"] = "maligno si p(maligno) >= umbral de su parte; prueba interna: mayoría de las partes"
    card["threshold"] = None
    return card


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--work", required=True)
    ap.add_argument("--out", required=True)
    ap.add_argument("--base", required=True, help="carpeta de la corrida base, p. ej. model_b_mnv3l_v2")
    ap.add_argument("--folds", type=int, default=5)
    ap.add_argument("--epochs", type=int, default=8)
    ap.add_argument("--lr", type=float, default=1e-4)
    ap.add_argument("--batch", type=int, default=32)
    ap.add_argument("--ddi-repeat", type=int, default=4, help="veces que se repite DDI en cada época")
    ap.add_argument("--train-per-epoch", type=int, default=4000)
    ap.add_argument("--target", type=float, default=0.80)
    ap.add_argument("--final", action="store_true", help="además ajusta con TODO DDI para la app")
    a = ap.parse_args()
    work, runs = Path(a.work), Path(a.out)
    base = runs / a.base
    cfg = json.loads((base / "config.json").read_text())
    model, tau = cfg.get("model", "a"), json.loads((base / "tau.json").read_text())["tau"]
    setup()
    rng = np.random.default_rng(42)
    tr, va, te = (pd.read_csv(work / f"{s}.csv") for s in ("train", "val", "test"))
    ex = pd.read_csv(work / "external.csv")
    xtr = np.load(work / "x_train.npy", mmap_mode="r")
    xva, xte = np.load(work / "x_val.npy", mmap_mode="r"), np.load(work / "x_test.npy", mmap_mode="r")
    xex = np.asarray(np.load(work / "x_external.npy", mmap_mode="r"))
    ex["fold"] = assign_folds(ex, a.folds)
    out = runs / f"ddicv_{a.base}"
    out.mkdir(exist_ok=True)
    ex.to_csv(out / "ddi_folds.csv", index=False)
    (out / "config.json").write_text(json.dumps(vars(a), indent=2))

    for k in range(a.folds):
        fdir = out / f"fold{k}"
        if (fdir / "done.json").exists():
            print(f"Parte {k}: ya hecha")
            continue
        fdir.mkdir(exist_ok=True)
        kv = (k + 1) % a.folds
        trn = ~ex.fold.isin([k, kv]).to_numpy()
        print(f"Parte {k}: DDI entrena {trn.sum()}, umbral con parte {kv}, evalúa parte {k}", flush=True)
        net = load_net(work, base)
        finetune(net, tr, xtr, ex[trn].reset_index(drop=True), xex[trn], model, a, rng)
        v_int = va.assign(**dict(zip(P, predict(net, xva).T)))
        m_v = (ex.fold == kv).to_numpy()
        v_ddi = ex[m_v].assign(**dict(zip(P, predict(net, xex[m_v]).T)))
        t = choose(pd.concat([v_int, v_ddi]), a.target)
        m_t = (ex.fold == k).to_numpy()
        te.assign(**dict(zip(P, predict(net, xte).T))).to_csv(fdir / "test_internal.csv", index=False)
        ex[m_t].assign(**dict(zip(P, predict(net, xex[m_t]).T))).to_csv(fdir / "test_ddi.csv", index=False)
        to_drive(net, fdir / "model.ckpt")
        (fdir / "done.json").write_text(json.dumps({"threshold": t}))
        print(f"Parte {k}: umbral {t:.4g}", flush=True)
        del net
        gc.collect()
        ms.ms_memory_recycle()  # libera grafos y buffers antes de la parte siguiente

    ts = [json.loads((out / f"fold{k}" / "done.json").read_text())["threshold"] for k in range(a.folds)]
    ints = [pd.read_csv(out / f"fold{k}" / "test_internal.csv") for k in range(a.folds)]
    internal = ints[0].copy()
    internal[P] = np.mean([d[P].to_numpy() for d in ints], axis=0)
    internal["said"] = np.mean([d.p0.to_numpy() >= t for d, t in zip(ints, ts)], axis=0) >= 0.5
    ddi = pd.concat([pd.read_csv(out / f"fold{k}" / "test_ddi.csv").assign(said=lambda d, t=t: d.p0 >= t)
                     for k, t in enumerate(ts)])
    allp = pd.concat([internal, ddi], ignore_index=True)
    allp.to_csv(out / "predictions_cv.csv", index=False)
    card = card_from_decisions(allp, tau, f"{a.base} + DDI (validación cruzada de {a.folds} partes)")
    card.update(fold_thresholds=ts, note="DDI deja de ser externa: se evalúa fuera de parte.",
                date=datetime.date.today().isoformat())
    (out / "equity_card.json").write_text(json.dumps(card, indent=2, ensure_ascii=False))
    cols = ["n_malignant", "sensitivity", "ci_low", "ci_high", "specificity", "alert_rate", "auroc"]
    print("PRUEBA COMBINADA (interna + DDI fuera de parte)\n" + pd.DataFrame(card["groups"]).T[cols].to_string())
    for src, m in card["by_source"].items():
        print(f"  {src:8s}", {g: None if v["sensitivity"] is None else round(v["sensitivity"], 3) for g, v in m.items()})
    print("Umbrales por parte:", [round(t, 4) for t in ts])
    print("Compuerta:", json.dumps(card["gate"], ensure_ascii=False))

    if a.final:
        dest = runs / f"{a.base}_ddi"
        dest.mkdir(exist_ok=True)
        print("Modelo final: ajuste con todo DDI (si se queda sin memoria, vuelve a correr la celda: las partes hechas se saltan)", flush=True)
        net = load_net(work, base)
        finetune(net, tr, xtr, ex, xex, model, a, rng)
        to_drive(net, dest / "best.ckpt")
        (dest / "config.json").write_text(json.dumps({**cfg, "finetuned_from": a.base, "ddi": "todo"}, indent=2))
        t_final = float(np.median(ts))
        (dest / "threshold.json").write_text(json.dumps({"threshold": t_final, "rule": "mediana de las partes"}, indent=2))
        shutil.copyfile(base / "tau.json", dest / "tau.json")
        print(f"Guardado en {dest} (umbral {t_final:.4g}). Sus cifras sobre DDI no valen como evaluación (vio todo DDI).")


if __name__ == "__main__":
    main()
