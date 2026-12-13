import os, re

mapping = {
    "1A1A2E": "15162E",
    "0F0F23": "0A0A18",
    "FFD700": "FFB84D",
    "AAAACC": "B8BADC",
    "2A2A4E": "2B2D4A",
    "1A3A5C": "2E3A6B",
    "1A3A6A": "2E3A6B",
    "888899": "9698BD",
    "888888": "9698BD",
    "666688": "7B7DA3",
    "444466": "5C5E85",
    "7FD27F": "7EE787",
    "0D3B66": "33409E",
    "4FC3F7": "7FE0FF",
    "2E6DA4": "3D5AFE",
    "E0C25C": "F0C875",
}

exts = (".xml", ".java")
count = 0
for root, dirs, files in os.walk("."):
    if "build" in root.split(os.sep) or ".gradle" in root:
        continue
    for fn in files:
        if fn.endswith(exts):
            p = os.path.join(root, fn)
            with open(p, encoding="utf-8") as f:
                content = f.read()
            orig = content
            for old, new in mapping.items():
                content = re.sub(old, new, content, flags=re.IGNORECASE)
            if content != orig:
                with open(p, "w", encoding="utf-8") as f:
                    f.write(content)
                count += 1
print("files updated:", count)