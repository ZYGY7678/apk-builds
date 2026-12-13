import numpy as np, pickle, warnings; warnings.filterwarnings("ignore")
from sklearn.neural_network import MLPClassifier
from sklearn.preprocessing import StandardScaler
from feats import templates
D=pickle.load(open("data.pkl","rb")); T=templates()
def ctx(C):
    C=C/(C.sum(1,keepdims=True)+1e-9)
    P=np.vstack([C[:1],C[:-1]]); N=np.vstack([C[1:],C[-1:]])
    return np.hstack([P,C,N])
def rot(X,y,k):   # rotate chroma by k semitones, shift chord roots
    Xr=np.hstack([np.roll(X[:,i*12:(i+1)*12],k,axis=1) for i in range(3)])
    yr=(y%12+k)%12+(y//12)*12
    return Xr,yr
def baseline(C):
    Cn=C/(np.linalg.norm(C,axis=1,keepdims=True)+1e-9); return (Cn@T.T).argmax(1)
def fit(keys,seed=0):
    Xs,ys=[],[]
    for k in keys:
        X=ctx(D[k]["C"]); y=D[k]["lab"]
        for r in range(12): a,b=rot(X,y,r); Xs.append(a); ys.append(b)
    X=np.vstack(Xs); y=np.concatenate(ys)
    m=MLPClassifier((64,),max_iter=60,random_state=seed,early_stopping=False,alpha=1e-3).fit(X,y)
    return m
res={}
for k in D:
    tr=[j for j in D if j!=k]; m=fit(tr)
    X=ctx(D[k]["C"]); y=D[k]["lab"]
    b=(baseline(D[k]["C"])==y).mean(); t=(m.predict(X)==y).mean()
    # root-only (ignores major/minor)
    br=(baseline(D[k]["C"])%12==y%12).mean(); tr_=(m.predict(X)%12==y%12).mean()
    res[k]=(b,t,br,tr_); print(k,f"baseline {b:.1%} -> trained {t:.1%} | root-only {br:.1%} -> {tr_:.1%}")
a=np.array(list(res.values())).mean(0)
print(f"AVG baseline {a[0]:.1%} -> trained {a[1]:.1%} (change {100*(a[1]-a[0]):+.1f} pp, relative {100*(a[1]/a[0]-1):+.1f}%)")
print(f"AVG root-only {a[2]:.1%} -> {a[3]:.1%} ({100*(a[3]-a[2]):+.1f} pp)")
final=fit(list(D)); pickle.dump(final,open("chord_model.pkl","wb"))