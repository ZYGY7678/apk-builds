#!/usr/bin/env python3
"""Downloads the models listed in windows/models.json (same models as the Android build) with retries,
resume-safe .part files and SHA-256 checks, then optionally zips them as ChordSheet-Models.zip
(same layout as the Android model pack: model/ + sep/).

usage: fetch_models.py <out_dir> [--zip <zip_path>]
"""
import hashlib, json, os, shutil, sys, tarfile, time, urllib.request, zipfile

HERE = os.path.dirname(os.path.abspath(__file__))
MANIFEST = os.path.join(HERE, "..", "models.json")


def sha256(path):
    h = hashlib.sha256()
    with open(path, "rb") as f:
        for chunk in iter(lambda: f.read(1 << 20), b""):
            h.update(chunk)
    return h.hexdigest()


def download(url, dest, tries=4):
    os.makedirs(os.path.dirname(dest), exist_ok=True)
    part = dest + ".part"
    for attempt in range(1, tries + 1):
        try:
            req = urllib.request.Request(url, headers={"User-Agent": "Mozilla/5.0"})
            with urllib.request.urlopen(req, timeout=60) as r, open(part, "wb") as out:
                shutil.copyfileobj(r, out, 1 << 20)
            if os.path.getsize(part) == 0:
                raise IOError("empty download")
            os.replace(part, dest)
            return
        except Exception as e:  # noqa: BLE001
            print(f"  attempt {attempt}/{tries} failed: {e}", flush=True)
            if os.path.exists(part):
                os.remove(part)
            if attempt == tries:
                raise
            time.sleep(3 * attempt)


def check(path, expected):
    got = sha256(path)
    if expected and got != expected:
        raise SystemExit(f"SHA-256 mismatch for {path}\n  expected {expected}\n  got      {got}")
    print(f"  ok {os.path.basename(path)}  {os.path.getsize(path):>12,} bytes  sha256={got}", flush=True)


def main():
    if len(sys.argv) < 2:
        raise SystemExit(__doc__)
    out = sys.argv[1]
    zip_path = sys.argv[sys.argv.index("--zip") + 1] if "--zip" in sys.argv else None
    m = json.load(open(MANIFEST, encoding="utf-8"))

    asr = m["asr"]
    print("== transcription model (ivrit-ai zipformer2) ==", flush=True)
    for name in asr["files"]:
        dest = os.path.join(out, asr["folder"], name)
        if not (os.path.isfile(dest) and os.path.getsize(dest) > 0):
            download(asr["base_url"] + "/" + name, dest)
        check(dest, asr["sha256"].get(name))

    sep = m["sep"]
    print("== vocal separation models (Spleeter 2stems fp16) ==", flush=True)
    need = list(sep["sha256"])
    if not all(os.path.isfile(os.path.join(out, sep["folder"], n)) for n in need):
        tmp = os.path.join(out, "_spleeter.tar.bz2")
        download(sep["archive_url"], tmp)
        check(tmp, sep["archive_sha256"])
        with tarfile.open(tmp, "r:bz2") as t:
            for n in need:
                member = t.getmember(sep["archive_inner_dir"] + "/" + n)
                dest = os.path.join(out, sep["folder"], n)
                os.makedirs(os.path.dirname(dest), exist_ok=True)
                with t.extractfile(member) as src, open(dest, "wb") as dst:
                    shutil.copyfileobj(src, dst, 1 << 20)
        os.remove(tmp)
    for n in need:
        check(os.path.join(out, sep["folder"], n), sep["sha256"][n])

    if zip_path:
        with zipfile.ZipFile(zip_path, "w", zipfile.ZIP_STORED, allowZip64=True) as z:
            for folder in (asr["folder"], sep["folder"]):
                for name in sorted(os.listdir(os.path.join(out, folder))):
                    z.write(os.path.join(out, folder, name), folder + "/" + name)
        print("wrote", zip_path, flush=True)


if __name__ == "__main__":
    main()
