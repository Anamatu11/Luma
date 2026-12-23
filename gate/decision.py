"""Compuerta: publishable | blocked | inconclusive."""
from gate.metrics import newcombe, z_value


def decide(m, cfg):
    short = [g for g, v in m.items() if v["n_malignant"] < cfg["min_malignant_cases_per_group"]]
    if short:
        return {"status": "inconclusive", "gap": None, "gap_ci": None,
                "reason": "Muestra insuficiente en " + ", ".join(f"{g} ({m[g]['n_malignant']} malignos)" for g in short)}
    best = max(m, key=lambda g: m[g]["sensitivity"])
    worst = min(m, key=lambda g: m[g]["sensitivity"])
    gap = m[best]["sensitivity"] - m[worst]["sensitivity"]
    ci = newcombe(m[best]["detected"], m[best]["n_malignant"], m[worst]["detected"], m[worst]["n_malignant"],
                  z_value(cfg.get("confidence_level", 0.95)))
    fails = []
    if gap > cfg["max_sensitivity_gap"] + 1e-9:
        fails.append(f"brecha de {gap * 100:.1f} puntos")
    fails += [f"sensibilidad bajo el mínimo en {g}" for g, v in m.items() if v["sensitivity"] < cfg["min_group_sensitivity"]]
    return {"status": "blocked" if fails else "publishable", "gap": gap, "gap_ci": ci,
            "reason": "; ".join(fails) or "Cumple mínimo por grupo y brecha"}
