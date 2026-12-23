from gate.decision import decide
from gate.metrics import wilson

CFG = {"max_sensitivity_gap": 0.10, "min_group_sensitivity": 0.75, "min_malignant_cases_per_group": 100}


def groups(*pairs):
    return {str(i): {"n_malignant": n, "detected": k, "sensitivity": k / n} for i, (k, n) in enumerate(pairs)}


def test_wilson_matches_document():
    lo, hi = wilson(38, 48)
    assert round(lo, 2) == 0.66 and round(hi, 2) == 0.88


def test_states():
    assert decide(groups((84, 100), (82, 100), (78, 100)), CFG)["status"] == "publishable"
    assert decide(groups((90, 100), (82, 100), (76, 100)), CFG)["status"] == "blocked"
    assert decide(groups((84, 100), (82, 100), (40, 48)), CFG)["status"] == "inconclusive"


def test_threshold_rule_alert_is_never_inconclusive():
    import numpy as np
    import pandas as pd
    from gate.metrics import by_group
    df = pd.DataFrame({"group": ["I-II"] * 4, "cls": [0, 0, 1, 2],
                       "p0": [0.30, 0.05, 0.40, 0.10], "p1": [0.35, 0.90, 0.30, 0.10], "p2": [0.35, 0.05, 0.30, 0.80]})
    v1 = by_group(df, tau=0.5, groups=["I-II"])["I-II"]
    v2 = by_group(df, tau=0.5, groups=["I-II"], threshold=0.25)["I-II"]
    assert v1["detected"] == 0                      # p0=0.30 no es argmax ni concluyente
    assert v2["detected"] == 1 and v2["specificity"] == 0.5   # la benigna con p0=0.40 da falsa alarma
    assert np.isclose(v2["alert_rate"], 0.5)
