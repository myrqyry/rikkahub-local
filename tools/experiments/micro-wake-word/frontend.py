"""Host streaming frontend using the training project's pymicro-features."""
import math
from pymicro_features import MicroFrontend


class FeaturePackets:
    """One stream owner. Feed mono PCM16LE at 16 kHz, at most one second per call.

    Retains <160 audio samples and <3 feature frames between calls.
    Reset must coincide with a fresh model session after discontinuity.
    """
    def __init__(self):
        self.reset()

    def reset(self):
        self._frontend = MicroFrontend()
        self._pcm = bytearray()
        self._features = bytearray()

    def feed(self, pcm: bytes) -> tuple[bytes, ...]:
        if not isinstance(pcm, bytes) or len(pcm) % 2 or len(pcm) > 32000:
            raise ValueError("expected up to one second of PCM16LE")
        self._pcm.extend(pcm)
        packets = []
        while len(self._pcm) >= 320:
            r = self._frontend.process_samples(bytes(self._pcm[:320]))
            if r.samples_read != 160:
                raise RuntimeError("unexpected frontend consumption; reset stream")
            del self._pcm[:320]
            if not r.features:
                continue
            if len(r.features) != 40 or any(not math.isfinite(v) or v < 0 for v in r.features):
                raise RuntimeError("unexpected frontend features; reset stream")
            # pymicro-features returns raw frontend integers divided by 25.6.
            # Recover those integers, then reproduce ESPHome's integer rounding.
            for value in r.features:
                raw = round(value * 25.6)
                quantized = min(127, max(-128, (raw * 256 + 333) // 666 - 128))
                self._features.append(quantized & 255)
            if len(self._features) == 120:
                packets.append(bytes(self._features))
                self._features.clear()
        return tuple(packets)
