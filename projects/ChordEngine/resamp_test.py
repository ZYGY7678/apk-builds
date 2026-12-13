import numpy as np, librosa, onnxruntime as ort, sys
sys.path.insert(0,"/home/claude/pkg")
from make_kernel import cqt_sparse
def cubic_up(x, sr_in=16000, sr_out=22050):
    n=int(len(x)*sr_out/sr_in); p=np.arange(n)*sr_in/sr_out; i=np.floor(p).astype(int); t=(p-i).astype(np.float32)
    g=lambda k: x[np.clip(i+k,0,len(x)-1)]
    a,b,c,d=g(-1),g(0),g(1),g(2)
    return (0.5*((2*b)+(-a+c)*t+(2*a-5*b+4*c-d)*t*t+(-a+3*b-3*c+d)*t**3)).astype(np.float32)
M="/mnt/user-data/outputs/chord_engine/chordnet_2e1d.onnx"
s=ort.InferenceSession(M,providers=["CPUExecutionProvider"])
def run(X):
    n=len(X); pad=(-n)%108; L=s.run(None,{"log_cqt":np.pad(X,((0,pad),(0,0))).reshape(-1,108,144).astype(np.float32)})[0]
    Lt=np.pad(L,((0,0),(4,4),(0,0))); L=np.mean([Lt[:,i:i+108] for i in range(9)],axis=0); return L.argmax(-1).reshape(-1)[:n]
for k in ["s1","s2","s3","s4"]:
    y22,_=librosa.load(f"/home/claude/wav/{k}.wav",sr=22050); y16,_=librosa.load(f"/home/claude/wav16/{k}.wav",sr=16000)
    up=cubic_up(y16); a=run(cqt_sparse(y22)); b=run(cqt_sparse(up)); n=min(len(a),len(b))
    print(k,"chords same as native-22050 pipeline:",f"{(a[:n]==b[:n]).mean():.1%}",flush=True)