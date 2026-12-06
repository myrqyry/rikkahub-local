import unittest
import numpy as np
from pymicro_features import MicroFrontend
from frontend import FeaturePackets

class FrontendTests(unittest.TestCase):
    def test_packetization_matches_reference_for_fragmented_pcm(self):
        pcm = np.random.default_rng(90).integers(-32768,32767,16000,dtype=np.int16).astype("<i2").tobytes()
        reference = MicroFrontend()
        frames = []
        for start in range(0,len(pcm),320):
            r=reference.process_samples(pcm[start:start+320])
            self.assertEqual(r.samples_read,160)
            if r.features:
                raw=np.rint(np.array(r.features)*25.6).astype(int)
                frames.append(np.clip((raw*256+333)//666-128,-128,127).astype(np.int8).tobytes())
        expected=b"".join(frames[:len(frames)//3*3])
        stream=FeaturePackets()
        output=b"".join(packet for start in range(0,len(pcm),74)
                        for packet in stream.feed(pcm[start:start+74]))
        self.assertEqual(output,expected)
        self.assertEqual(len(output)//120,32)

    def test_reset_discards_partial_state(self):
        pcm=bytes(3200)
        stream=FeaturePackets()
        list(stream.feed(pcm[:740]))
        stream.reset()
        self.assertEqual(list(stream.feed(pcm)),list(FeaturePackets().feed(pcm)))

    def test_reject_invalid_input(self):
        stream=FeaturePackets()
        with self.assertRaises(ValueError):
            list(stream.feed(b"x"))
        with self.assertRaises(ValueError):
            list(stream.feed(bytes(32002)))

if __name__=="__main__":
    unittest.main()
