"""Exact native frontend parity and native VAD score replay on upstream WAVs."""
import argparse
import hashlib
import select
import time
from pathlib import Path
import subprocess
import wave
import numpy as np
from frontend import FeaturePackets

def main():
    p=argparse.ArgumentParser()
    p.add_argument("frontend",type=Path)
    p.add_argument("probe",type=Path)
    p.add_argument("vad",type=Path)
    p.add_argument("fixtures",type=Path)
    p.add_argument("combined",type=Path)
    a=p.parse_args()
    assert hashlib.sha256(a.vad.read_bytes()).hexdigest()=="7aa4db6d5fb7c5358609f6931e7847d303c16a43d178638bc14104f50d7eff5f"
    rng=np.random.default_rng(90)
    fixtures={"noise":rng.integers(-32768,32767,16003,dtype=np.int16).astype("<i2").tobytes()}
    for name in ("speech","silence","music"):
        with wave.open(str(a.fixtures/(name+".wav"))) as f:
            assert (f.getnchannels(),f.getsampwidth(),f.getframerate())==(1,2,16000)
            fixtures[name]=f.readframes(f.getnframes())
    for name, pcm in fixtures.items():
        ref=FeaturePackets()
        expected=b"".join(packet for i in range(0,len(pcm),74) for packet in ref.feed(pcm[i:i+74]))
        actual=subprocess.run([str(a.frontend)],input=pcm,capture_output=True,check=True,timeout=15).stdout
        assert actual==expected,(name,len(actual),len(expected))
        scores=subprocess.run([str(a.probe),str(a.vad)],input=actual,capture_output=True,check=True,timeout=15).stdout
        assert len(scores)==len(actual)//120
        direct=subprocess.run([str(a.combined),str(a.vad)],input=pcm,capture_output=True,check=True,timeout=15).stdout
        assert direct==scores,(name,len(direct),len(scores))
        if name=="silence": assert max(scores)<128
        if name=="speech": assert max(scores)>128
        window=np.convolve(np.frombuffer(scores,dtype=np.uint8).astype(float),np.ones(5)/5,mode="valid")
        print(name,"packets",len(actual)//120,"peak_vad",max(scores),
              "max_5_mean",round(float(window.max()),1),flush=True)
    bad=subprocess.run([str(a.frontend)],input=b"x",capture_output=True,timeout=10)
    assert bad.returncode!=0
    bad=subprocess.run([str(a.combined),str(a.vad)],input=b"x",capture_output=True,timeout=10)
    assert bad.returncode!=0
    # A first score is available after 50 ms of PCM, before stdin EOF.
    with subprocess.Popen([str(a.combined),str(a.vad)],stdin=subprocess.PIPE,
                          stdout=subprocess.PIPE,stderr=subprocess.DEVNULL) as proc:
        try:
            proc.stdin.write(bytes(1600))
            proc.stdin.flush()
            assert select.select([proc.stdout],[],[],2)[0], "no live output"
            assert len(proc.stdout.read(1))==1
            proc.stdin.close()
            assert proc.wait(timeout=2)==0
        finally:
            if proc.poll() is None:
                proc.kill()
                proc.wait()
    pcm=fixtures["speech"]*20
    start=time.perf_counter()
    result=subprocess.run([str(a.combined),str(a.vad)],input=pcm,capture_output=True,check=True,timeout=30)
    wall=time.perf_counter()-start
    print("native PCM throughput",round(len(pcm)/32000/wall,1),"x realtime",result.stderr.decode().strip())
    print("NATIVE_PCM_PARITY_PASS")

if __name__=="__main__": main()
