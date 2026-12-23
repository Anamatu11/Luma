"""Pesos por muestra. A: sin pesos. B: inverso de la frecuencia de cada celda (clase, grupo)."""
import numpy as np


def sample_weights(df, model, cap=10.0):
    if model == "a":
        return np.ones(len(df), np.float32)
    count = df.groupby(["cls", "group"]).cls.transform("size").to_numpy()
    w = 1.0 / count
    w = np.minimum(w / w.mean(), cap)  # tope para celdas con muy pocos casos
    return (w / w.mean()).astype(np.float32)
