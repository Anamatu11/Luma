"""Backbones preentrenados en ImageNet (MindCV) con el mismo contrato que LumaNet:
entra RGB en [0,1], NCHW, y la normalización de ImageNet va dentro del modelo."""
import hashlib
import re
import shutil
import urllib.request
from pathlib import Path

import numpy as np
import mindspore as ms
from mindspore import nn

ARCHS = ("mobilenet_v3_small_100", "mobilenet_v3_large_100", "efficientnet_b0")
# Los pesos de MindCV se entrenaron con la media y desviación de ImageNet (escala 0..1)
IMAGENET_MEAN = (0.485, 0.456, 0.406)
IMAGENET_STD = (0.229, 0.224, 0.225)


def _cfg(arch):
    from mindcv.models.registry import get_pretrained_cfg
    return get_pretrained_cfg(arch)


def head_prefix(arch):
    """Prefijo de los parámetros de la capa final (la única que se inicializa de cero)."""
    return f"net.{_cfg(arch)['classifier']}."


def fetch_weights(arch, weights=None, verify=True):
    """Deja el .ckpt de ImageNet en la caché de MindCV y comprueba su integridad.

    MindCV reutiliza sin revisar lo que haya en la caché y, si falla HTTPS, reintenta por HTTP y sin
    verificar el certificado. Por eso se descarga aquí (TLS verificado) y se compara el sha256 con el
    prefijo que lleva el nombre del archivo, que viene en el paquete mindcv."""
    from mindcv.models.helpers import get_checkpoint_download_root
    url = _cfg(arch).get("url")
    if not url:
        raise SystemExit(f"MindCV no tiene pesos preentrenados para {arch}")
    name = url.rsplit("/", 1)[1]
    dest = Path(get_checkpoint_download_root()) / name
    dest.parent.mkdir(parents=True, exist_ok=True)
    if weights:  # .ckpt bajado a mano
        shutil.copyfile(weights, dest)
    elif not dest.exists():
        tmp = dest.with_suffix(".part")
        try:
            with urllib.request.urlopen(url, timeout=120) as r, open(tmp, "wb") as f:
                shutil.copyfileobj(r, f)
        except Exception as e:
            tmp.unlink(missing_ok=True)
            raise SystemExit(f"No se pudo descargar {url}\n{e}\nBájalo a mano y pasa --weights RUTA.ckpt")
        tmp.replace(dest)
    digest = hashlib.sha256(dest.read_bytes()).hexdigest()
    want = re.search(r"-([0-9a-f]{8})\.ckpt$", name)
    ok = bool(want) and digest.startswith(want.group(1))
    print(f"Pesos {name}: sha256 {digest[:16]}... {'coincide con el nombre' if ok else 'NO coincide con el nombre'}")
    if verify and want and not ok:
        dest.unlink()
        raise SystemExit("El sha256 del .ckpt no coincide con el del nombre: se descartó. Si el archivo viene de una "
                         "fuente de confianza, repite con --no-verify-hash.")
    return dest


def check_pretrained(net):
    """Con pesos cargados, las medias móviles de BatchNorm dejan de ser cero (de cero valen 0)."""
    stats = [p for p in net.get_parameters() if p.name.endswith("moving_mean")]
    if not stats or not any(float(np.abs(p.asnumpy()).max()) > 0 for p in stats):
        raise SystemExit("Los pesos preentrenados no se cargaron: la red sigue con su inicialización.")


class PretrainedNet(nn.Cell):
    def __init__(self, arch, classes=3, pretrained=True, weights=None, verify=True):
        super().__init__()
        from mindcv.models import create_model  # import perezoso: la red propia no lo necesita
        if pretrained:
            fetch_weights(arch, weights, verify)
        # num_classes != 1000: MindCV descarta la capa final de ImageNet y carga el resto
        self.net = create_model(arch, pretrained=pretrained, num_classes=classes)
        if pretrained:
            check_pretrained(self.net)
        self.mean = ms.Parameter(ms.Tensor(np.reshape(IMAGENET_MEAN, (1, 3, 1, 1)), ms.float32), "mean", requires_grad=False)
        self.std = ms.Parameter(ms.Tensor(np.reshape(IMAGENET_STD, (1, 3, 1, 1)), ms.float32), "std", requires_grad=False)

    def construct(self, x):
        return self.net((x - self.mean) / self.std)


def build_net(arch, stats, width=32, pretrained=False, weights=None, verify=True):
    if arch == "luma":
        from ml.models.network import LumaNet
        return LumaNet(stats["mean"], stats["std"], width=width)
    if arch not in ARCHS:
        raise SystemExit(f"Arquitectura desconocida: {arch}. Opciones: luma, " + ", ".join(ARCHS))
    return PretrainedNet(arch, pretrained=pretrained, weights=weights, verify=verify)
