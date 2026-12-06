"""Host parity qualification of pinned streaming INT8 features, not PCM accuracy."""
import argparse
import hashlib
import subprocess
from pathlib import Path
import numpy as np
from ai_edge_litert.interpreter import Interpreter

def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("binary", type=Path)
    parser.add_argument("models", type=Path)
    args = parser.parse_args()
    rng = np.random.default_rng(192)
    features = np.concatenate([np.full((20, 1, 3, 40), -128, dtype=np.int8),
                               rng.integers(-128, 128, (200, 1, 3, 40), dtype=np.int8),
                               np.full((20, 1, 3, 40), -128, dtype=np.int8)])
    hashes = {
        "alexa": "9011a8155b04de858c48038529235cbc0e42e9fca05a55bf588cb80a653a723b",
        "hey_jarvis": "21a7976add39ee24ec96c63d96b7aaa18e24d1d9824b963e451da8feb4b78b77",
        "hey_mycroft": "c2a9b6ed51182db72e014781d5a4ece1929dc232a40b5b4be384f0295f0e1571",
        "okay_nabu": "0689abe1912a95a3318a0d8cb2e67bad0cbcfe3e24dd6e050c75debddfb6f891",
        "vad": "7aa4db6d5fb7c5358609f6931e7847d303c16a43d178638bc14104f50d7eff5f",
    }
    for name, digest in hashes.items():
        model = args.models / (name + ".tflite")
        assert hashlib.sha256(model.read_bytes()).hexdigest() == digest, name
        native = subprocess.run([str(args.binary), str(model)], input=features.tobytes(),
                                capture_output=True, check=True, timeout=30)
        actual = np.frombuffer(native.stdout, dtype=np.uint8)
        assert actual.size == len(features), (name, actual.size)
        ref = Interpreter(model_path=str(model), num_threads=1)
        ref.allocate_tensors()
        inp, out = ref.get_input_details()[0], ref.get_output_details()[0]
        expected = []
        for f in features:
            ref.set_tensor(inp["index"], f)
            ref.invoke()
            expected.append(int(ref.get_tensor(out["index"])[0, 0]))
        error = np.abs(actual.astype(int) - expected)
        print(name, "max_lsb", error.max(), "mean_lsb", error.mean(),
              "native", native.stderr.decode().strip(), flush=True)
        assert error.max() <= 2, (name, error.max())
        repeat = subprocess.run([str(args.binary), str(model)], input=features.tobytes(),
                                capture_output=True, check=True, timeout=30)
        assert repeat.stdout == native.stdout, name
        bad = subprocess.run([str(args.binary), str(model)], input=b"\x00",
                             capture_output=True, timeout=10)
        assert bad.returncode != 0 and not bad.stdout, name
    print("STREAMING_PARITY_PASS")

if __name__ == "__main__":
    main()
