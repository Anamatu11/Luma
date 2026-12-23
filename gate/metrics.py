"""Métricas por grupo.

Dos reglas de decisión:
- threshold=None (regla v1): «maligno» solo si es la clase más probable y la respuesta es
  concluyente (max p >= τ). Una lesión maligna no concluyente cuenta como no detectada.
- threshold=t (regla v2, punto de operación): «maligno» si p(maligno) >= t, elegido en validación.
  Esa alerta nunca se vuelve no concluyente; τ solo decide la abstención cuando no hay alerta.
  Especificidad = no malignos sin alerta / todos los no malignos (los no concluyentes cuentan
  como «sin alerta» y su tasa se informa aparte)."""
from statistics import NormalDist

import numpy as np
from sklearn.metrics import roc_auc_score


def z_value(confidence_level=0.95):
    """z de dos colas, redondeado a 2 decimales como en las tablas (0.95 -> 1.96)."""
    return round(NormalDist().inv_cdf(0.5 + confidence_level / 2), 2)


def wilson(k, n, z=1.96):
    if n == 0:
        return (0.0, 1.0)
    p, d = k / n, 1 + z * z / n
    c = (p + z * z / (2 * n)) / d
    h = z * np.sqrt(p * (1 - p) / n + z * z / (4 * n * n)) / d
    return (float(max(0, c - h)), float(min(1, c + h)))


def newcombe(k1, n1, k2, n2, z=1.96):
    """IC 95 % de p1 - p2 (Newcombe, 1998, método de puntuación híbrido)."""
    p1, p2 = k1 / n1, k2 / n2
    l1, u1 = wilson(k1, n1, z)
    l2, u2 = wilson(k2, n2, z)
    d = p1 - p2
    return (float(d - np.hypot(p1 - l1, u2 - p2)), float(d + np.hypot(u1 - p1, p2 - l2)))


def decisions(p, tau, threshold=None):
    """Devuelve (alerta de maligno, concluyente) por fila."""
    if threshold is None:
        conclusive = p.max(1) >= tau
        return conclusive & (p.argmax(1) == 0), conclusive
    said = p[:, 0] >= threshold
    return said, said | (p.max(1) >= tau)


def by_group(df, tau, groups, threshold=None, z=1.96):
    out = {}
    for g in groups:
        d = df[df.group == g]
        p = d[["p0", "p1", "p2"]].to_numpy()
        mal = (d.cls == 0).to_numpy()
        if len(d):
            said, conclusive = decisions(p, tau, threshold)
        else:
            said = conclusive = np.zeros(0, bool)
        n, k = int(mal.sum()), int((said & mal).sum())
        if threshold is None:
            neg = int((~mal & conclusive).sum())
            spec_k = int((~mal & conclusive & ~said).sum())
        else:
            neg = int((~mal).sum())
            spec_k = int((~mal & ~said).sum())
        lo, hi = wilson(k, n, z)
        out[g] = {
            "n_images": len(d), "n_malignant": n, "detected": k, "false_negatives": n - k,
            "sensitivity": k / n if n else None, "ci_low": lo, "ci_high": hi,
            "specificity": spec_k / neg if neg else None,
            "alert_rate": float(said.mean()) if len(d) else None,
            "auroc": float(roc_auc_score(mal, p[:, 0])) if 0 < n < len(d) else None,
            "inconclusive_rate": float(1 - conclusive.mean()) if len(d) else None,
        }
    return out
