"""CNN residual propia (sin pesos de terceros). Recibe RGB en [0,1], NCHW; normaliza dentro."""
import numpy as np
import mindspore as ms
from mindspore import nn, ops


class Block(nn.Cell):
    def __init__(self, i, o, stride):
        super().__init__()
        self.body = nn.SequentialCell(
            nn.Conv2d(i, o, 3, stride, pad_mode="pad", padding=1, weight_init="HeNormal"), nn.BatchNorm2d(o), nn.ReLU(),
            nn.Conv2d(o, o, 3, 1, pad_mode="pad", padding=1, weight_init="HeNormal"), nn.BatchNorm2d(o))
        self.skip = nn.SequentialCell(nn.Conv2d(i, o, 1, stride, weight_init="HeNormal"), nn.BatchNorm2d(o)) \
            if stride != 1 or i != o else nn.Identity()
        self.relu = nn.ReLU()

    def construct(self, x):
        return self.relu(self.body(x) + self.skip(x))


class LumaNet(nn.Cell):
    def __init__(self, mean, std, classes=3, width=32):
        super().__init__()
        self.mean = ms.Parameter(ms.Tensor(np.reshape(mean, (1, 3, 1, 1)), ms.float32), "mean", requires_grad=False)
        self.std = ms.Parameter(ms.Tensor(np.reshape(std, (1, 3, 1, 1)), ms.float32), "std", requires_grad=False)
        layers = [nn.Conv2d(3, width, 7, 2, pad_mode="pad", padding=3, weight_init="HeNormal"),
                  nn.BatchNorm2d(width), nn.ReLU(), nn.MaxPool2d(2, 2)]
        c = width
        for mult, stride in [(1, 1), (2, 2), (4, 2), (8, 2)]:
            layers += [Block(c, width * mult, stride), Block(width * mult, width * mult, 1)]
            c = width * mult
        self.features = nn.SequentialCell(*layers)
        self.drop = nn.Dropout(p=0.3)
        self.head = nn.Dense(c, classes)

    def construct(self, x):
        x = self.features((x - self.mean) / self.std)
        return self.head(self.drop(ops.mean(x, (2, 3))))
