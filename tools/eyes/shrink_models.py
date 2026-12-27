"""Makes the two networks of "Che c'è scritto?" (assets/eyes) from the PP-OCRv5 models of PaddleOCR (Apache 2.0).

    pip install onnx numpy
    python tools/eyes/shrink_models.py <folder with the downloads>

The downloads, from https://github.com/GreatV/oar-ocr/releases/tag/v0.3.0:
pp-ocrv5_mobile_det.onnx, latin_pp-ocrv5_mobile_rec.onnx, ppocrv5_latin_dict.txt.

The weights are kept as 16-bit numbers and widened again when the model is opened: half the size, the same readings.
"""
import sys
from pathlib import Path

import numpy as np
import onnx
from onnx import TensorProto, helper, numpy_helper

ASSETS = Path(__file__).resolve().parents[2] / "app/src/main/assets/eyes"


def shrink(source: Path, target: Path) -> None:
    model = onnx.load(source)
    graph = model.graph
    casts = []
    for tensor in graph.initializer:
        if tensor.data_type != TensorProto.FLOAT or np.prod(tensor.dims) < 64:
            continue
        name = tensor.name
        small = numpy_helper.from_array(numpy_helper.to_array(tensor).astype(np.float16), name + "_16")
        casts.append(helper.make_node("Cast", [small.name], [name], to=TensorProto.FLOAT))
        tensor.CopyFrom(small)
    for i, node in enumerate(casts):
        graph.node.insert(i, node)
    # Some exporters keep the weights as Constant nodes.
    for node in list(graph.node):
        if node.op_type == "Constant" and node.attribute[0].name == "value":
            value = node.attribute[0].t
            if value.data_type == TensorProto.FLOAT and np.prod(value.dims) >= 64:
                name = node.output[0]
                value.CopyFrom(numpy_helper.from_array(numpy_helper.to_array(value).astype(np.float16), name + "_16"))
                node.output[0] = name + "_16"
                at = list(graph.node).index(node)
                graph.node.insert(at + 1, helper.make_node("Cast", [name + "_16"], [name], to=TensorProto.FLOAT))
    onnx.checker.check_model(model)
    onnx.save(model, target)


if __name__ == "__main__":
    folder = Path(sys.argv[1])
    ASSETS.mkdir(parents=True, exist_ok=True)
    shrink(folder / "pp-ocrv5_mobile_det.onnx", ASSETS / "finder.onnx")
    shrink(folder / "latin_pp-ocrv5_mobile_rec.onnx", ASSETS / "reader.onnx")
    (ASSETS / "letters.txt").write_bytes((folder / "ppocrv5_latin_dict.txt").read_bytes())
