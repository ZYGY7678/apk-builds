import sys, numpy as np, torch, warnings; warnings.filterwarnings("ignore")
sys.path.insert(0,"/home/claude/cm")
from src.utils import HParams
from src.models import load_model
import onnxruntime as ort, os
cfg=HParams.load("/home/claude/cm/config/ChordMini.yaml")
class W(torch.nn.Module):
    def __init__(s,m,mean,std): super().__init__(); s.m=m; s.mean=mean; s.std=std
    def forward(s,x):
        x=(x-s.mean)/(s.std+1e-8)
        o=s.m(x); o=o[0] if isinstance(o,tuple) else o
        return o
os.makedirs("/mnt/user-data/outputs/chord_engine",exist_ok=True)
for name,mt,ck in [("btc_chordmini","BTC","btc_model_best.pth"),("chordnet_2e1d","ChordNet","2e1d_model_best.pth")]:
    m,mean,std=load_model("/home/claude/cm/checkpoints/"+ck,mt,cfg,torch.device("cpu")); m.eval()
    w=W(m,mean,std).eval(); x=torch.randn(2,108,144)*1.7-2.3
    with torch.no_grad(): ref=w(x).numpy()
    out=f"/mnt/user-data/outputs/chord_engine/{name}.onnx"
    torch.onnx.export(w,x,out,input_names=["log_cqt"],output_names=["logits"],dynamic_axes={"log_cqt":{0:"batch"},"logits":{0:"batch"}},opset_version=17,dynamo=False)
    s=ort.InferenceSession(out,providers=["CPUExecutionProvider"])
    got=s.run(None,{"log_cqt":x.numpy()})[0]
    print(name,"shape",got.shape,"max abs diff",float(np.abs(got-ref).max()),"argmax equal",float((got.argmax(-1)==ref.argmax(-1)).mean()),"size MB",round(os.path.getsize(out)/1e6,1),flush=True)