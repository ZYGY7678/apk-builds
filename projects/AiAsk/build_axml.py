import struct, sys, zipfile, re

def build_axml(svc_desc_id):
    names = ["description","accessibilityEventTypes","accessibilityFeedbackType","notificationTimeout",
             "accessibilityFlags","canRetrieveWindowContent","canTakeScreenshot"]
    ids   = [0x01010020,0x01010380,0x01010382,0x01010383,0x01010384,0x01010385,0x0101060f]
    strings = names + ["android","http://schemas.android.com/apk/res/android","accessibility-service"]
    NS_PREFIX, NS_URI, ELEM = 7, 8, 9
    # string pool
    blobs=[]; offs=[]; pos=0
    for s in strings:
        b = struct.pack("<H", len(s)) + s.encode("utf-16-le") + b"\0\0"
        offs.append(pos); pos += len(b); blobs.append(b)
    data = b"".join(blobs)
    while len(data) % 4: data += b"\0"
    hdr = 28 + 4*len(strings)
    sp = struct.pack("<HHIIIIII", 0x0001, 28, hdr+len(data), len(strings), 0, 0, hdr, 0)
    sp += b"".join(struct.pack("<I", o) for o in offs) + data
    rm = struct.pack("<HHI", 0x0180, 8, 8+4*len(ids)) + b"".join(struct.pack("<I", i) for i in ids)
    NONE = 0xFFFFFFFF
    sns = struct.pack("<HHIIIII", 0x0100, 16, 24, 2, NONE, NS_PREFIX, NS_URI)
    attrs = [
        (0, 0x01, svc_desc_id),
        (1, 0x11, 0x1820),
        (2, 0x11, 0x10),
        (3, 0x10, 300),
        (4, 0x11, 0x13),
        (5, 0x12, 0xFFFFFFFF),
        (6, 0x12, 0xFFFFFFFF),
    ]
    el = struct.pack("<HHIIIIIHHHHHH", 0x0102, 16, 36+20*len(attrs), 2, NONE, NONE, ELEM, 0x14, 0x14, len(attrs), 0, 0, 0)
    for n, t, v in attrs:
        el += struct.pack("<IIIHBBI", NS_URI, n, NONE, 8, 0, t, v)
    eel = struct.pack("<HHIIIII", 0x0103, 16, 24, 2, NONE, NONE, ELEM)
    ens = struct.pack("<HHIIIII", 0x0101, 16, 24, 2, NONE, NS_PREFIX, NS_URI)
    body = sp + rm + sns + el + eel + ens
    return struct.pack("<HHI", 0x0003, 8, 8+len(body)) + body

def patch(apk_in, apk_out, svc_desc_id):
    axml = build_axml(svc_desc_id)
    zin = zipfile.ZipFile(apk_in)
    zout = zipfile.ZipFile(apk_out, "w")
    for zi in zin.infolist():
        data = zin.read(zi.filename)
        if zi.filename in ("res/xml/accessibility_config.xml", "res/xml-v22/accessibility_config.xml"):
            data = axml
        zout.writestr(zi, data, compress_type=zi.compress_type)
    zout.close()

if __name__ == "__main__":
    rjava = open(sys.argv[3]).read()
    m = re.search(r"svc_desc\s*=\s*(0x[0-9a-fA-F]+)", rjava)
    patch(sys.argv[1], sys.argv[2], int(m.group(1), 16))