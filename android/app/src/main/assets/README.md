Modelos y tarjetas que empaqueta la app (MindSpore Lite 2.9.0, INT8).

- `luma.ms` + `model_card.json`: clasificador (maligno, benigno, no neoplásico). La tarjeta trae
  versión, umbrales (`threshold`, `tau`), formato de entrada/salida y estado de la compuerta.
- `skin_detector.ms` + `skin_detector_card.json`: detector "piel / no piel" que se usa antes del
  clasificador. Si la foto no es de piel, la app pide tomar otra.
- `equity_card.json`: Tarjeta de Equidad del modelo en uso (validación cruzada), que muestra el
  Panel de equidad.
- `model_history.json`: versiones evaluadas por la Compuerta, que muestra la pestaña Versiones.
  Comparar solo versiones evaluadas con la misma regla de decisión y los mismos datos, e indicarlo
  en `evaluation` y `comparable`.

Para actualizar un modelo, reemplazar su `.ms` y su tarjeta conservando estos nombres, actualizar
`equity_card.json` y agregar la versión a `model_history.json`. La app lee `gate.status`: solo un
modelo con la compuerta `publishable` puede usarse.

Versiones actuales: Modelo A mnv3l_v2_ddi v0.1 y Detector piel v0.1, ambos `publishable`.

El clasificador se ajustó con DDI (Stanford), de uso restringido a
investigación no comercial. Por eso luma.ms no se incluye en el repositorio.
Sin ese archivo, la app no puede analizar fotos.
