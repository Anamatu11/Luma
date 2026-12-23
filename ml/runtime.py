from pathlib import Path

import mindspore as ms
from mindspore import ops


def setup(seed=42):
    """Usa GPU si MindSpore puede ejecutar en ella; si no, CPU."""
    device = "CPU"
    try:
        ms.set_device("GPU")
        ops.ones((2, 2), ms.float32).sum().asnumpy()
        device = "GPU"
    except Exception as e:
        print("GPU no disponible para MindSpore:", str(e).splitlines()[0][:200])
        ms.set_device("CPU")
    ms.set_context(mode=ms.GRAPH_MODE)
    ms.set_seed(seed)
    print("Dispositivo:", device)
    return device


def run_dir(out, model, tag=""):
    """Carpeta de una corrida: model_a, model_b o, con etiqueta, model_b_effb0."""
    return Path(out) / (f"model_{model}_{tag}" if tag else f"model_{model}")
