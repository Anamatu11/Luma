"""Entrena el Modelo A o B con el mismo protocolo. Guarda el mejor modelo según validación.

--arch luma: la red propia, desde cero (como hasta ahora).
--arch mobilenet_v3_small_100 | mobilenet_v3_large_100 | efficientnet_b0: backbone preentrenado en
ImageNet (MindCV) con tasa de aprendizaje menor en el backbone que en la capa final.

v2: best.ckpt de los preentrenados se elige por el AUROC de «maligno» del peor grupo de tono en
validación (antes, el AUROC global, que manda I-II por tener la mayoría de los casos)."""
import argparse, json, shutil, time
from pathlib import Path
import numpy as np
import pandas as pd
import mindspore as ms
from mindspore import nn, ops
from sklearn.metrics import f1_score, roc_auc_score

from ml.losses import sample_weights
from ml.models.pretrained import ARCHS, build_net, head_prefix
from ml.runtime import run_dir, setup

GROUPS = ["I-II", "III-IV", "V-VI"]


def augment(x, rng):
    """Solo giros y rotaciones leves: nunca se toca matiz ni saturación."""
    from scipy.ndimage import rotate
    out = x.copy()
    for i in range(len(out)):
        if rng.random() < 0.5:
            out[i] = out[i, :, ::-1]
        if rng.random() < 0.5:
            out[i] = out[i, ::-1]
        if rng.random() < 0.5:
            out[i] = rotate(out[i], rng.uniform(-15, 15), reshape=False, order=1, mode="reflect")
    return out


def to_tensor(x):
    return ms.Tensor(x.transpose(0, 3, 1, 2).astype(np.float32) / 255.0)


def predict(net, x, batch=64, tta=False):
    """Probabilidades. tta=True promedia la imagen con sus espejos horizontal y vertical
    (los mismos giros del aumento de datos; no cambia color)."""
    net.set_train(False)
    out = []
    for i in range(0, len(x), batch):
        xb = np.asarray(x[i:i + batch])
        views = [xb, xb[:, :, ::-1], xb[:, ::-1]] if tta else [xb]
        out.append(np.mean([ops.softmax(net(to_tensor(np.ascontiguousarray(v))), 1).asnumpy() for v in views], 0))
    return np.concatenate(out)


def to_drive(obj, dest):
    """Guarda en disco local y copia a Drive (que a veces no deja sobrescribir)."""
    tmp = Path("/tmp") / dest.name
    if tmp.exists():
        tmp.unlink()
    ms.save_checkpoint(obj, str(tmp))
    if dest.exists():
        dest.unlink()
    shutil.copyfile(tmp, dest)


def warmup_cosine(peak, steps, epochs, warmup, floor=0.01):
    """Tasa por paso: sube lineal durante `warmup` épocas y baja con coseno hasta peak*floor."""
    total, w = steps * epochs, int(steps * warmup)
    t = np.arange(total)
    cos = floor + (1 - floor) * 0.5 * (1 + np.cos(np.pi * (t - w) / max(total - w, 1)))
    return (peak * np.where(t < w, (t + 1) / max(w, 1), cos)).astype(np.float32)


def auroc_malignant(cls, p0):
    mal = np.asarray(cls) == 0
    return float(roc_auc_score(mal, p0)) if 0 < mal.sum() < len(mal) else None


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--work", required=True)
    ap.add_argument("--out", required=True)
    ap.add_argument("--model", choices=["a", "b"], required=True, help="a: sin pesos; b: pesos por clase y grupo")
    ap.add_argument("--arch", choices=("luma",) + ARCHS, default="luma")
    ap.add_argument("--tag", default="", help="sufijo de la carpeta (model_b_<tag>); obligatorio para no pisar corridas")
    ap.add_argument("--epochs", type=int, default=None, help="40 con luma, 15 con preentrenados")
    ap.add_argument("--batch", type=int, default=32)
    ap.add_argument("--lr", type=float, default=1e-3, help="tasa de la capa final (y de toda la red luma)")
    ap.add_argument("--width", type=int, default=32, help="solo luma")
    ap.add_argument("--backbone-lr-mult", type=float, default=0.1, help="solo preentrenados: tasa del backbone = lr * este valor")
    ap.add_argument("--warmup", type=float, default=1.0, help="solo preentrenados: épocas de calentamiento")
    ap.add_argument("--select", choices=["f1", "auroc", "auroc_min"], default=None,
                    help="métrica de validación para best.ckpt; auroc_min = AUROC de maligno del PEOR grupo de tono")
    ap.add_argument("--weights", default=None, help="solo preentrenados: .ckpt de ImageNet bajado a mano")
    ap.add_argument("--no-verify-hash", action="store_true")
    a = ap.parse_args()
    pre = a.arch != "luma"
    a.epochs = a.epochs or (15 if pre else 40)
    a.select = a.select or ("auroc_min" if pre else "f1")
    work, out = Path(a.work), run_dir(a.out, a.model, a.tag)
    if (out / "config.json").exists() and json.loads((out / "config.json").read_text()).get("arch", "luma") != a.arch:
        raise SystemExit(f"{out} ya tiene una corrida con otra arquitectura: usa --tag para otra carpeta")
    out.mkdir(parents=True, exist_ok=True)
    setup()
    rng = np.random.default_rng(42)
    stats = json.loads((work / "stats.json").read_text())
    tr, va = pd.read_csv(work / "train.csv"), pd.read_csv(work / "val.csv")
    xtr, xva = np.load(work / "x_train.npy", mmap_mode="r"), np.load(work / "x_val.npy", mmap_mode="r")
    y, w = tr.cls.to_numpy(np.int32), sample_weights(tr, a.model)
    steps = len(tr) // a.batch
    if steps == 0:
        raise SystemExit("Hay menos imágenes de train que el tamaño de lote")
    net = build_net(a.arch, stats, a.width, pretrained=pre, weights=a.weights, verify=not a.no_verify_hash)
    ce = nn.CrossEntropyLoss(reduction="none")

    def forward(x, t, weight):
        return (ce(net(x), t) * weight).mean()

    if pre:
        # Backbone con tasa baja y capa final (nueva) con tasa normal, ambas con calentamiento y coseno
        prefix = head_prefix(a.arch)
        params = net.trainable_params()
        head = [p for p in params if p.name.startswith(prefix)]
        body = [p for p in params if not p.name.startswith(prefix)]
        if not head or not body:
            raise SystemExit(f"No se pudo separar la capa final ({prefix}) del backbone")
        sched = lambda peak: ms.Tensor(warmup_cosine(peak, steps, a.epochs, a.warmup))
        opt = nn.AdamWeightDecay([{"params": body, "lr": sched(a.lr * a.backbone_lr_mult)},
                                  {"params": head, "lr": sched(a.lr)}], learning_rate=a.lr, weight_decay=0.01)
        print(f"{a.arch}: {sum(int(np.prod(p.shape)) for p in params) / 1e6:.2f} M parámetros entrenables, "
              f"lr capa final {a.lr:g}, backbone {a.lr * a.backbone_lr_mult:g}")
    else:
        lr = nn.cosine_decay_lr(a.lr * 0.01, a.lr, steps * a.epochs, steps, a.epochs)
        opt = nn.AdamWeightDecay(net.trainable_params(), learning_rate=lr, weight_decay=0.01)
    grad = ms.value_and_grad(forward, None, opt.parameters)

    @ms.jit
    def step(x, t, weight):
        loss, g = grad(x, t, weight)
        opt(g)
        return loss

    (out / "config.json").write_text(json.dumps(vars(a), indent=2))
    best, log, start = -1.0, [], 0
    key = {"epochs": a.epochs, "batch": a.batch, "lr": a.lr, "width": a.width, "train": len(tr)}
    if pre:  # la red luma conserva su clave original, para poder reanudar corridas anteriores
        key.update(arch=a.arch, backbone_lr_mult=a.backbone_lr_mult, warmup=a.warmup, select=a.select)
    state_file = out / "state.json"
    if state_file.exists():
        state = json.loads(state_file.read_text())
        if state["key"] == key:
            ms.load_checkpoint(str(out / "last.ckpt"), net)
            ms.load_checkpoint(str(out / "opt.ckpt"), opt)
            rng.bit_generator.state = state["rng"]
            best, log, start = state["best"], state["log"], state["epoch"]
            print(f"Reanudando después de la época {start}/{a.epochs}")
    for epoch in range(start, a.epochs):
        net.set_train(True)
        order, total, t0 = rng.permutation(len(tr)), 0.0, time.time()
        for s in range(steps):
            idx = order[s * a.batch:(s + 1) * a.batch]
            xb = augment(np.asarray(xtr[np.sort(idx)]), rng)
            idx = np.sort(idx)
            total += float(step(to_tensor(xb), ms.Tensor(y[idx]), ms.Tensor(w[idx])).asnumpy())
        probs = predict(net, xva)
        f1 = f1_score(va.cls, probs.argmax(1), average="macro", zero_division=0)
        auc = auroc_malignant(va.cls, probs[:, 0])
        by_group = {g: auroc_malignant(va.cls[va.group == g], probs[(va.group == g).to_numpy(), 0]) for g in GROUPS}
        known = [v for v in by_group.values() if v is not None]
        auc_min = min(known) if len(known) == len(GROUPS) else None
        score = {"f1": f1, "auroc": auc, "auroc_min": auc_min}[a.select]
        score = -1.0 if score is None else score
        log.append({"epoch": epoch + 1, "loss": total / steps, "val_f1": f1, "val_auroc": auc, "val_auroc_min": auc_min,
                    **{f"val_auroc_{g}": v for g, v in by_group.items()}})
        fmt = lambda v: "n/d" if v is None else f"{v:.3f}"
        print(f"época {epoch + 1}/{a.epochs} pérdida {total / steps:.4f} F1 val {f1:.3f} AUROC val {fmt(auc)} peor grupo {fmt(auc_min)} "
              f"(I-II {fmt(by_group['I-II'])} · III-IV {fmt(by_group['III-IV'])} · V-VI {fmt(by_group['V-VI'])}) "
              f"({time.time() - t0:.0f}s)", flush=True)
        if score > best:
            best = score
            ms.save_checkpoint(net, str(out / "best.ckpt"))
            (out / "best.json").write_text(json.dumps({"epoch": epoch + 1, "select": a.select, "score": score}))
        (out / "history.json").write_text(json.dumps(log, indent=2))
        to_drive(net, out / "last.ckpt")
        to_drive(opt, out / "opt.ckpt")
        state_file.write_text(json.dumps({"key": key, "epoch": epoch + 1, "best": best, "log": log,
                                          "rng": rng.bit_generator.state}))


if __name__ == "__main__":
    main()
