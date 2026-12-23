"""Exporta a MindIR y prepara los datos de calibración para cuantizar a INT8."""
import argparse
from pathlib import Path
import numpy as np
import mindspore as ms
from mindspore import nn, ops

from ml.evaluate import load_net
from ml.runtime import run_dir, setup


class WithSoftmax(nn.Cell):
    def __init__(self, net):
        super().__init__()
        self.net = net

    def construct(self, x):
        return ops.softmax(self.net(x), 1)


def rename_input(path, new="image"):
    """Deja un nombre de entrada fijo: el generado lleva «:» y rompe calibrate_path."""
    from mindspore.train.mind_ir_pb2 import ModelProto
    model = ModelProto()
    model.ParseFromString(path.read_bytes())
    old = model.graph.input[0].name
    model.graph.input[0].name = new
    for node in model.graph.node:
        for i, name in enumerate(node.input):
            if name == old:
                node.input[i] = new
    path.write_bytes(model.SerializeToString())


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--work", required=True)
    ap.add_argument("--out", required=True)
    ap.add_argument("--model", choices=["a", "b"], required=True)
    ap.add_argument("--tag", default="", help="sufijo de la corrida (model_b_<tag>)")
    ap.add_argument("--quant", choices=["full", "weight"], default="full",
                    help="full: pesos y activaciones a INT8 con calibración; weight: solo pesos (plan B, sin probar con el conversor)")
    a = ap.parse_args()
    work, run = Path(a.work), run_dir(a.out, a.model, a.tag)
    setup()
    net = WithSoftmax(load_net(work, run))
    net.set_train(False)
    ms.export(net, ms.Tensor(np.zeros((1, 3, 224, 224), np.float32)), file_name=str(run / "luma"), file_format="MINDIR")
    rename_input(run / "luma.mindir")
    calib = run / "calib"
    calib.mkdir(exist_ok=True)
    x = np.load(work / "x_train.npy", mmap_mode="r")  # calibración con train, nunca con prueba
    pick = np.random.default_rng(42).choice(len(x), min(200, len(x)), replace=False)
    for i, j in enumerate(pick):
        (x[j].transpose(2, 0, 1)[None].astype(np.float32) / 255.0).tofile(calib / f"{i:04d}.bin")
    (run / "quant.cfg").write_text(f"""[common_quant_param]
quant_type=FULL_QUANT
bit_num=8

[data_preprocess_param]
calibrate_path=image:{calib.resolve()}
calibrate_size={len(pick)}
input_type=BIN

[full_quant_param]
activation_quant_method=MAX_MIN
bias_correction=true
""")
    if a.quant == "weight":  # plan B si la cuantización completa falla o empeora la compuerta
        (run / "quant.cfg").write_text("[common_quant_param]\nquant_type=WEIGHT_QUANT\nbit_num=8\n")
    print("Exportado:", run / "luma.mindir")


if __name__ == "__main__":
    main()
