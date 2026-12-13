#!/bin/sh
set -e
D="$(dirname "$0")/../app/src/main/assets/model"
mkdir -p "$D"
BASE=https://huggingface.co/ivrit-ai/zipformer2-66m-streaming-he/resolve/main/sherpa-onnx
for f in encoder.int8.onnx decoder.int8.onnx joiner.int8.onnx tokens.txt; do
  curl -L --fail -o "$D/$f" "$BASE/$f"
done