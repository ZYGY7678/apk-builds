import numpy as np, librosa, pickle, onnxruntime as ort, sys
from make_kernel import cqt_sparse
F=pickle.load(open("/home/claude/cqt.pkl","rb"))
M="/mnt/user-data/outputs/chord_engine/"
def run(path,X,smooth):
    s=ort.InferenceSession(path,providers=["CPUExecutionProvider"]); n=len(X); pad=(-n)%108
    Xp=np.pad(X,((0,pad),(0,0))).reshape(-1,108,144).astype(np.float32); L=s.run(None,{"log_cqt":Xp})[0]
    if smooth: Lt=np.pad(L,((0,0),(4,4),(0,0))); L=np.mean([Lt[:,i:i+108] for i in range(9)],axis=0)
    return L.argmax(-1).reshape(-1)[:n]
tot={}
for k in ["s1","s2","s3","s4"]:
    y,_=librosa.load(f"/home/claude/wav/{k}.wav",sr=22050); mine=cqt_sparse(y); ref=F[k]; n=min(len(mine),len(ref))
    print(k,"frames mine/ref",len(mine),len(ref),"mean |log diff|",float(np.abs(mine[:n]-ref[:n]).mean()),flush=True)
    for name,f,sm in [("BTC","btc_chordmini.onnx",False),("2E1D","chordnet_2e1d.onnx",True)]:
        a=run(M+f,mine[:n],sm); b=run(M+f,ref[:n],sm); tot.setdefault(name,[]).append((a==b).mean())
        print("  ",name,"same chord as librosa-CQT:",f"{(a==b).mean():.1%}",flush=True)
for n,v in tot.items(): print(n,"AVG agreement",f"{np.mean(v):.1%}")