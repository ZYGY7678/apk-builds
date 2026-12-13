"""Builds the sparse CQT kernel (same math as librosa.cqt, direct form) -> cqt_kernel.bin (little endian)."""
import numpy as np, librosa, struct, sys
sr=22050; hop=2048; nb=144; bpo=24; fmin=float(librosa.note_to_hz('C1'))
def build():
    freqs=librosa.cqt_frequencies(nb,fmin=fmin,bins_per_octave=bpo)
    filt,lens=librosa.filters.wavelet(freqs=freqs,sr=sr,filter_scale=1,pad_fft=True,norm=1,window='hann')
    N=filt.shape[1]; FB=np.fft.fft(filt,axis=1)
    rows=[]
    for k in range(nb):
        row=FB[k]; keep=np.abs(row)>=0.01*np.abs(row).max()
        idx=np.nonzero(keep)[0].astype(np.int32); val=(np.conj(row[idx])*(np.sqrt(lens[k])/N)).astype(np.complex64)
        rows.append((idx,val))
    return N,rows
def save(path):
    N,rows=build()
    with open(path,"wb") as f:
        f.write(struct.pack("<iiii",N,nb,hop,sr))
        for idx,val in rows:
            f.write(struct.pack("<i",len(idx))); f.write(idx.tobytes())
            f.write(np.stack([val.real,val.imag],1).astype("<f4").tobytes())
def cqt_sparse(y):
    N,rows=build(); pad=N//2; yp=np.pad(y,(pad,pad)); T=1+len(y)//hop
    out=np.zeros((T,nb),dtype=np.float32)
    for t in range(T):
        c=t*hop+pad; S=np.fft.fft(yp[c-N//2:c+N//2])
        for k,(idx,val) in enumerate(rows): out[t,k]=abs(np.dot(val,S[idx]))
    return np.log(out+1e-6).astype(np.float32)
if __name__=="__main__": save(sys.argv[1]); print("saved",sys.argv[1])