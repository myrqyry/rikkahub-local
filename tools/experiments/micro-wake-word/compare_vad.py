"""Compare local CPU VAD engines on identical PCM fixtures; diagnostic, not accuracy corpus."""
import argparse
import hashlib
import json
from pathlib import Path
import subprocess
import tempfile
import time
import wave
import numpy as np

RATE=16000

def read(path):
    with wave.open(str(path),"rb") as f:
        if (f.getnchannels(),f.getsampwidth(),f.getframerate())!=(1,2,RATE):
            raise ValueError(f"expected mono PCM16 16k: {path}")
        return np.frombuffer(f.readframes(f.getnframes()),dtype="<i2").copy()

def write(path,samples):
    with wave.open(str(path),"wb") as f:
        f.setnchannels(1);f.setsampwidth(2);f.setframerate(RATE)
        f.writeframes(samples.astype("<i2").tobytes())

def pcm(x):
    return np.clip(np.rint(x),-32768,32767).astype("<i2")

def merged_duration(spans,n):
    total=0; end=0
    for a,b in sorted(spans):
        if not 0<=a<=b<=n:
            raise ValueError(f"out of range segment {a,b,n}")
        total+=max(0,b-max(a,end))
        end=max(end,b)
    return total/RATE

def micro(binary,model,samples):
    t=time.perf_counter()
    run=subprocess.run([str(binary),str(model)],input=samples.astype("<i2").tobytes(),
                       capture_output=True,check=True,timeout=30)
    scores=np.frombuffer(run.stdout,dtype=np.uint8).astype(float)
    expected=max(0,(len(samples)//160-2)//3)
    if len(scores)!=expected:
        raise RuntimeError(f"unexpected packet count {len(scores)} != {expected}")
    # Trailing five-score mean; causal, initial scores padded with zero.
    mean=np.convolve(np.pad(scores,(4,0)),np.ones(5)/5,mode="valid")
    # Map each score to its latest 30ms of PCM, following 20ms warmup.
    spans=[(320+i*480,min(len(samples),320+(i+1)*480))
           for i,s in enumerate(mean) if s>127.5]
    return {"speech_s":merged_duration(spans,len(samples)),
            "max_mean":round(float(mean.max()),1),"process_ms":round((time.perf_counter()-t)*1000,2)}

def audio_cpp(cli,family,model,path,n):
    t=time.perf_counter()
    run=subprocess.run([str(cli),"--task","vad","--family",family,"--model",str(model),
                        "--backend","cpu","--threads","1","--audio",str(path),"--metrics"],
                       capture_output=True,text=True,check=True,timeout=60)
    ms=(time.perf_counter()-t)*1000
    fields=dict(line.split("=",1) for line in run.stdout.splitlines() if "=" in line)
    assert fields["family"]==family and fields["task"]=="vad"
    segments=json.loads(fields.get("speech_segments","[]"))
    spans=[(int(s["start_sample"]),int(s["end_sample"])) for s in segments]
    return {"speech_s":merged_duration(spans,n),"process_ms":round(ms,2),
            "inference_ms":float(fields["metrics.wall_ms"]),
            "peak_rss_mb":float(fields["metrics.memory.peak_rss_mb"])}

def main():
    p=argparse.ArgumentParser()
    for name in ("micro","vad","cli","audio_cpp","fixtures"):
        p.add_argument(name,type=Path)
    a=p.parse_args()
    expected="7aa4db6d5fb7c5358609f6931e7847d303c16a43d178638bc14104f50d7eff5f"
    if hashlib.sha256(a.vad.read_bytes()).hexdigest()!=expected:
        raise ValueError("unexpected VAD weights")
    speech=read(a.fixtures/"speech.wav")
    music=read(a.fixtures/"music.wav")
    noise=np.random.default_rng(42).integers(-5000,5001,len(speech),dtype=np.int16)
    fixtures={"silence":read(a.fixtures/"silence.wav"),"noise":noise,
              "speech":speech,"music":music,
              "speech_noise":pcm(speech.astype(float)+noise),
              "speech_music":pcm(speech.astype(float)*.7+music[:len(speech)].astype(float)*.5)}
    # Whole-clip RMS ratio (including natural speech pauses), not active-speech SNR.
    speech_rms=np.sqrt(np.mean(speech.astype(float)**2))
    for label,background in (("noise",noise),("music",music[:len(speech)])):
        bg=background.astype(float)
        rms=np.sqrt(np.mean(bg**2))
        for db in (20,10,0,-10):
            mix=speech.astype(float)+bg*(speech_rms/rms)*10**(-db/20)
            # Joint peak normalization avoids changing the intended ratio via clipping.
            mix*=min(1.0,32767/max(1.0,np.abs(mix).max()))
            fixtures[f"{label}_snr_{db}db"]=pcm(mix)
    with tempfile.TemporaryDirectory() as tmp:
        for name, samples in fixtures.items():
            path=Path(tmp)/f"{name}.wav"
            write(path,samples)
            report={"fixture":name,"duration_s":len(samples)/RATE,"micro":micro(a.micro,a.vad,samples)}
            for family in ("silero_vad","marblenet_vad"):
                model=a.audio_cpp/"assets/framework/models"/family
                report[family]=audio_cpp(a.cli,family,model,path,len(samples))
            print(json.dumps(report),flush=True)

if __name__=="__main__": main()
