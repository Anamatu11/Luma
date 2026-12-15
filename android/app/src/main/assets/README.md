Modelo que empaqueta la app (MindSpore Lite, INT8, máx. 50 MB).

- `luma.ms`: modelo convertido.
- `model_card.json`: versión, umbral `tau`, formato de entrada/salida y estado de la compuerta.

Para actualizarlo, reemplazar los dos archivos conservando estos nombres. La app debe leer
`gate.status` de `model_card.json`: solo un modelo con la compuerta aprobada puede mostrar
resultados al Promotor.

Versión actual: Modelo A mnv3l_v2_ddi v0.1 (2026-12-14), compuerta `publishable`.
