import sys, numpy as np, librosa, pickle, warnings; warnings.filterwarnings("ignore")
sys.path.insert(0,"/home/claude/cm"); sys.path.insert(0,"/home/claude/chord")
import torch
from src.utils import HParams
from src.models import load_model
from src.evaluation.utils.inference import predict_sliding_windows
from charts import SONGS
from feats import parse, templates
cfg=HParams.load("/home/claude/cm/config/ChordMini.yaml")
def cqt(path):
    y,sr=librosa.load(path,sr=22050)
    c=librosa.cqt(y,sr=sr,n_bins=144,bins_per_octave=24,hop_length=2048,fmin=librosa.note_to_hz('C1'))
    return np.log(np.abs(c)+1e-6).T.astype(np.float32)
MINOR_Q={0,2,4,6,7,10,11}
def collapse(i):
    if i>=168: return -1
    r,q=divmod(int(i),14); return r+(12 if q in MINOR_Q else 0)
F={k:cqt(f"/home/claude/wav/{k}.wav") for k in SONGS}; pickle.dump(F,open("cqt.pkl","wb"))
engines={"BTC original (teacher)":("BTC","btc_model_large_voca.pt"),"BTC ChordMini":("BTC","btc_model_best.pth"),"2E1D ChordMini":("ChordNet","2e1d_model_best.pth")}
preds={}
for name,(mt,ck) in engines.items():
    model,mean,std=load_model("/home/claude/cm/checkpoints/"+ck,mt,cfg,torch.device("cpu"))
    model.eval(); print(name,"mean/std",round(mean,3),round(std,3),flush=True)
    for k in SONGS:
        p=predict_sliding_windows(model,F[k],mean,std,108,16,mt,170)
        preds[(name,k)]=p
pickle.dump(preds,open("preds.pkl","wb"))
T=templates()
def score(col,cset):
    col=np.array(col); ok=np.isin(col,list(cset)); ro=np.isin(col%12,[c%12 for c in cset])&(col>=0)
    return ok.mean(),ro.mean()
rows={}
for k,(chords,loop) in SONGS.items():
    base=[parse(c) for c in chords]
    best={}
    for tr in range(12):
        cs={(c%12+tr)%12+(12 if c>=12 else 0) for c in base}
        # transposition fixed to 0 except s3 (ambiguous: take best per engine)
        for name in list(engines)+["template baseline"]:
            if name=="template baseline":
                C=np.exp(F[k]); 
                # fold CQT (24 bins/oct from C1) to chroma: bin%24 -> semitone //2
                ch=np.zeros((len(C),12))
                for b in range(144): ch[:,(b//2)%12]+=C[:,b]
                Cn=ch/(np.linalg.norm(ch,axis=1,keepdims=True)+1e-9); col=(Cn@T.T).argmax(1)
            else: col=[collapse(i) for i in preds[(name,k)]]
            s=score(col,cs); 
            if name not in best or s[0]>best[name][0][0]: best[name]=(s,tr)
        if k!="s3": break
    for name,(s,tr) in best.items(): rows.setdefault(name,{})[k]=(s,tr)
for name,d in rows.items():
    print(name, " | ".join(f"{k}: chord {d[k][0][0]:.0%} root {d[k][0][1]:.0%}" for k in sorted(d)), f"| AVG chord {np.mean([d[k][0][0] for k in d]):.1%} root {np.mean([d[k][0][1] for k in d]):.1%}")