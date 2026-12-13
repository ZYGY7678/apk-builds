#!/usr/bin/env python3
"""Converts the original BTC (ISMIR 2019, MIT) major/minor checkpoint test/btc_model.pt
into app/src/main/assets/btc_majmin.bin ("BTC1" little-endian float32 format read by BtcEngine.java).
Needs only numpy (no torch): the legacy .pt pickle is read by hand.

usage: convert_btc.py btc_model.pt out.bin
"""
import collections, itertools, pickle, struct, sys
import numpy as np


class _Storage:
    def __init__(self, dtype):
        self.dtype = dtype
        self.data = None


class _Lazy:
    def __init__(self, storage, offset, size, stride):
        self.a = (storage, offset, tuple(size), tuple(stride))

    def get(self):
        st, off, size, stride = self.a
        n = int(np.prod(size)) if len(size) else 1
        exp, s = [], 1
        for d in reversed(size):
            exp.insert(0, s)
            s *= d
        assert tuple(stride) == tuple(exp), "non-contiguous tensor"
        return st.data[off:off + n].reshape(size)


class _Unpickler(pickle.Unpickler):
    def __init__(self, f, store):
        super().__init__(f)
        self.store = store

    def find_class(self, mod, name):
        if mod == "torch._utils" and name == "_rebuild_tensor_v2":
            return lambda st, off, size, stride, *a: _Lazy(st, off, size, stride)
        if mod == "torch._utils" and name == "_rebuild_tensor":
            return lambda st, off, size, stride: _Lazy(st, off, size, stride)
        if mod == "torch" and name.endswith("Storage"):
            return {"FloatStorage": np.float32, "LongStorage": np.int64,
                    "DoubleStorage": np.float64, "IntStorage": np.int32}[name]
        if mod == "collections" and name == "OrderedDict":
            return collections.OrderedDict
        if mod == "torch" and name == "Size":
            return tuple
        return super().find_class(mod, name)

    def persistent_load(self, pid):
        assert pid[0] == "storage"
        key = pid[2]
        if key not in self.store:
            self.store[key] = _Storage(pid[1])
        return self.store[key]


def load_legacy_pt(path):
    with open(path, "rb") as f:
        assert pickle.load(f) == 0x1950a86a20f9469cfc6c, "not a legacy torch file"
        pickle.load(f)  # protocol version
        pickle.load(f)  # sys info
        store = {}
        obj = _Unpickler(f, store).load()
        for key in pickle.load(f):
            (n,) = struct.unpack("<q", f.read(8))
            dt = np.dtype(store[key].dtype)
            store[key].data = np.frombuffer(f.read(n * dt.itemsize), dtype=dt)

    def resolve(o):
        if isinstance(o, _Lazy):
            return o.get()
        if isinstance(o, dict):
            for k in list(o.keys()):
                o[k] = resolve(o[k])
        return o

    return resolve(obj)


def main(src, dst):
    ck = load_legacy_pt(src)
    m = {k: np.asarray(v, dtype=np.float32) for k, v in ck["model"].items()}
    P = "self_attn_layers."
    parts = [np.array([ck["mean"], ck["std"]], dtype=np.float32), m[P + "embedding_proj.weight"]]
    for l in range(8):
        for blk in ("attn_block", "backward_attn_block"):
            b = P + "self_attn_layers.%d.%s." % (l, blk)
            for n in ("query_linear", "key_linear", "value_linear", "output_linear"):
                parts.append(m[b + "multi_head_attention.%s.weight" % n])
            for i in (0, 1):
                c = b + "positionwise_convolution.layers.%d.conv." % i
                parts.append(m[c + "weight"].transpose(0, 2, 1))  # (out,in,3) -> (out,3,in)
                parts.append(m[c + "bias"])
            parts += [m[b + "layer_norm_mha.gamma"], m[b + "layer_norm_mha.beta"],
                      m[b + "layer_norm_ffn.gamma"], m[b + "layer_norm_ffn.beta"]]
        parts += [m[P + "self_attn_layers.%d.linear.weight" % l], m[P + "self_attn_layers.%d.linear.bias" % l]]
    parts += [m[P + "layer_norm.gamma"], m[P + "layer_norm.beta"],
              m["output_layer.output_projection.weight"], m["output_layer.output_projection.bias"]]
    flat = np.concatenate([np.ascontiguousarray(p).ravel() for p in parts]).astype("<f4")
    with open(dst, "wb") as f:
        f.write(b"BTC1")
        f.write(struct.pack("<i", flat.size))
        f.write(flat.tobytes())
    print("wrote", dst, flat.size, "floats")


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2])
