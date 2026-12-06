"""Synthetic speech smoke, not a wake-word or VAD accuracy benchmark."""
import argparse
import json
from pathlib import Path
import subprocess
import numpy as np
from frontend import FeaturePackets
from ai_edge_litert.interpreter import Interpreter, OpResolverType

def synth(text):
    wav = subprocess.check_output(["espeak-ng","-v","en-us","--stdout",text],timeout=15)
    return subprocess.check_output(["ffmpeg","-v","error","-i","pipe:0",
                                    "-f","s16le","-ac","1","-ar","16000","pipe:1"],
                                   input=wav,timeout=15)

def run(binary, model, pcm, resolver):
    stream=FeaturePackets()
    packets=b"".join(p for i in range(0,len(pcm),3200)
                     for p in stream.feed(pcm[i:i+3200]))
    out=subprocess.run([str(binary),str(model)],input=packets,capture_output=True,
                       check=True,timeout=15).stdout
    assert len(out)==len(packets)//120
    actual=np.frombuffer(out,dtype=np.uint8)
    reference=Interpreter(model_path=str(model),num_threads=1,experimental_op_resolver_type=resolver)
    reference.allocate_tensors()
    inp=reference.get_input_details()[0]["index"]
    output=reference.get_output_details()[0]["index"]
    expected=[]
    for features in np.frombuffer(packets,dtype=np.int8).reshape(-1,1,3,40):
        reference.set_tensor(inp,features)
        reference.invoke()
        expected.append(int(reference.get_tensor(output)[0,0]))
    error=int(np.abs(actual.astype(int)-expected).max())
    # Report real-audio drift rather than silently relaxing the parity gate.
    return actual,error

def main():
    parser=argparse.ArgumentParser()
    parser.add_argument("binary",type=Path)
    parser.add_argument("models",type=Path)
    parser.add_argument("--no-delegates",action="store_true")
    args=parser.parse_args()
    resolver=OpResolverType.BUILTIN_WITHOUT_DEFAULT_DELEGATES if args.no_delegates else OpResolverType.AUTO
    silence=bytes(32000*2)
    unrelated=synth("This is an ordinary sentence about a sunny afternoon.")
    noise=np.random.default_rng(42).integers(-5000,5001,32000,dtype=np.int16).astype("<i2").tobytes()
    for model, phrase in [("alexa","Alexa"),("hey_jarvis","Hey Jarvis"),
                          ("hey_mycroft","Hey Mycroft"),("okay_nabu","Okay Nabu"),
                          ("vad","This is a test of speech activity.")]:
        path=args.models/(model+".tflite")
        manifest=json.loads(path.with_suffix(".json").read_text())["micro"]
        window=manifest["sliding_window_size"]
        peaks={}
        for label, pcm in [("silence",silence),("noise",noise),("unrelated",unrelated),("target",synth(phrase))]:
            scores,error=run(args.binary,path,silence+pcm+silence,resolver)
            mean=float(np.convolve(scores.astype(float),np.ones(window)/window,mode="valid").max())
            peaks[label]={"peak":int(scores.max()),"max_window_mean":round(mean,1),"parity_lsb":error}
        print(model,peaks,flush=True)

if __name__=="__main__":
    main()
