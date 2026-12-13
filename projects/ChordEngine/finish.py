import sys, json, pickle, numpy as np, onnxruntime as ort
sys.path.insert(0,"/home/claude/cm")
from src.utils import idx2voca_chord
F=pickle.load(open("cqt.pkl","rb")); P=pickle.load(open("preds.pkl","rb"))
def run(path,X,smooth):
    s=ort.InferenceSession(path,providers=["CPUExecutionProvider"]); n=len(X); pad=(-n)%108
    Xp=np.pad(X,((0,pad),(0,0))).reshape(-1,108,144).astype(np.float32)
    L=s.run(None,{"log_cqt":Xp})[0]
    if smooth:  # uniform kernel 9, zero-padded avg_pool like torch default (count_include_pad=True)
        k=9; Lt=np.pad(L,((0,0),(k//2,k//2),(0,0))); L=np.stack([Lt[:,i:i+108].mean(1) for i in range(k)],0).mean(0) if False else np.mean([Lt[:,i:i+108] for i in range(k)],axis=0)
    return L.argmax(-1).reshape(-1)[:n]
for k in ["s1","s4"]:
    a=run("/mnt/user-data/outputs/chord_engine/btc_chordmini.onnx",F[k],False); b=P[("BTC ChordMini",k)]
    c=run("/mnt/user-data/outputs/chord_engine/chordnet_2e1d.onnx",F[k],True); d=P[("2E1D ChordMini",k)]
    print(k,"ONNX vs torch agreement: BTC",float((a==b).mean()),"2E1D",float((c==d).mean()))
labels=[idx2voca_chord()[i] for i in range(170)]
cfg={"input":"log_cqt float32 [batch,108,144] = log(|CQT|+1e-6); normalization already inside the graph",
 "output":"logits float32 [batch,108,170]","window_frames":108,"no_overlap_windows":True,
 "cqt":{"sample_rate":22050,"n_bins":144,"bins_per_octave":24,"hop_length":2048,"fmin_hz":32.703195662574764,"fmin_note":"C1","reference":"librosa.cqt, then np.log(np.abs(x)+1e-6), transpose to [time,bins]"},
 "postprocess":{"btc_chordmini":"argmax per frame","chordnet_2e1d":"uniform moving average (kernel 9) over logits along time, then argmax"},
 "frame_seconds":2048/22050,"labels_note":"idx = root*14 + quality; root 0=C..11=B; qualities in order below; 168=X, 169=N",
 "qualities":['min','maj','dim','aug','min6','maj6','min7','minmaj7','maj7','7','dim7','hdim7','sus2','sus4'],"labels":labels,
 "license":"MIT (github.com/ptnghia-j/ChordMini, original BTC: github.com/jayg996/BTC-ISMIR19)"}
json.dump(cfg,open("/mnt/user-data/outputs/chord_engine/config.json","w"),ensure_ascii=False,indent=1)