"""Performance Meter — pipeline ML (generatore sintetico, training, export ONNX)."""
import json
from pathlib import Path

ML_ROOT = Path(__file__).resolve().parent.parent
CAUSAL_MAP_PATH = ML_ROOT / "causal_map.json"


def load_causal_map() -> dict:
    with open(CAUSAL_MAP_PATH, encoding="utf-8") as f:
        return json.load(f)


CAUSAL_MAP = load_causal_map()
FEATURES = [f["name"] for f in CAUSAL_MAP["features"]]
TARGETS = [t["name"] for t in CAUSAL_MAP["targets"]]
BOUNDS = {f["name"]: (f["min"], f["max"]) for f in CAUSAL_MAP["features"]}
