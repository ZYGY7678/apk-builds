import numpy as np, librosa, re, pickle, os
from charts import SONGS
SR=22050; HOP=4096
NOTE={'C':0,'C#':1,'Db':1,'D':2,'D#':3,'Eb':3,'E':4,'F':5,'F#':6,'Gb':6,'G':7,'G#':8,'Ab':8,'A':9,'A#':10,'Bb':10,'B':11}
def parse(ch):
    m=re.match(r'([A-G][#b]?)(.*)',ch); r=NOTE[m.group(1)]; q=m.group(2).split('/')[0]
    minor = q.startswith('m') and not q.startswith('maj')
    if q.startswith('dim'): minor=True
    return r+(12 if minor else 0)          # 0-11 major, 12-23 minor
def templates():
    T=np.zeros((24,12))
    for r in range(12):
        T[r,[r,(r+4)%12,(r+7)%12]]=1; T[12+r,[r,(r+3)%12,(r+7)%12]]=1
    return T/np.linalg.norm(T,axis=1,keepdims=True)
def chroma(path):
    y,_=librosa.load(path,sr=SR)
    y=librosa.effects.harmonic(y,margin=2)
    tun=librosa.estimate_tuning(y=y,sr=SR)
    c=librosa.feature.chroma_cqt(y=y,sr=SR,hop_length=HOP,tuning=tun,n_chroma=12)
    return c.T  # frames x 12
def align(C,chords,loop,transpose,minlen=2):
    """Viterbi forced alignment of chart chords (left-to-right, optional wrap) to frames."""
    T=templates(); Cn=C/(np.linalg.norm(C,axis=1,keepdims=True)+1e-9)
    sim=Cn@T.T*12                                       # frames x 24
    logp=sim-np.log(np.exp(sim).sum(1,keepdims=True))
    ids=[(parse(c)%12+transpose)%12 + (12 if parse(c)>=12 else 0) for c in chords]
    N=len(ids); S=N*minlen; nF=len(C)
    stay,go=np.log(0.88),np.log(0.12)
    em=lambda s: logp[:,ids[s//minlen]]
    V=np.full((nF,S),-1e18); B=np.zeros((nF,S),dtype=np.int32)
    V[0,0]=em(0)[0]
    for t in range(1,nF):
        for s in range(S):
            cands=[(V[t-1,s]+stay,s)]
            if s%minlen>0: cands=[(V[t-1,s-1]+0.0,s-1),(V[t-1,s]+stay,s)] if s%minlen==minlen-1 else [(V[t-1,s-1],s-1)]
            else:
                p=s-1 if s>0 else (S-1 if loop else None)
                if p is not None: cands.append((V[t-1,p]+go,p))
            v,b=max(cands); V[t,s]=v+logp[t,ids[s//minlen]]; B[t,s]=b
    s=int(np.argmax(V[-1])) if not loop else int(np.argmax(V[-1])); score=V[-1,s]
    path=[s]
    for t in range(nF-1,0,-1): s=B[t,s]; path.append(s)
    path=path[::-1]
    lab=np.array([ids[p//minlen] for p in path])
    return lab,score/nF,np.array(path)//minlen
if __name__=="__main__":
    out={}
    for k,(chords,loop) in SONGS.items():
        C=chroma(f"/home/claude/wav/{k}.wav"); best=None
        for tr in range(12):
            lab,sc,pos=align(C,chords,loop,tr)
            print(k,tr,round(sc,3),flush=True)
            if best is None or sc>best[1]: best=(tr,sc,lab,pos)
        out[k]=dict(C=C,transpose=best[0],score=best[1],lab=best[2],pos=best[3])
        print(k,"best transpose",best[0],"score",round(best[1],3),"frames",len(C),flush=True)
    pickle.dump(out,open("data.pkl","wb"))