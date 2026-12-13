import struct, zlib
def make_png(path, size, color=(33,150,243,255)):
    def chunk(tag, data):
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag+data) & 0xffffffff)
    w=h=size
    sig = b'\x89PNG\r\n\x1a\n'
    ihdr = struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0)
    raw = b''
    row = bytes(color)*w
    for _ in range(h):
        raw += b'\x00' + row
    idat = zlib.compress(raw)
    png = sig + chunk(b'IHDR', ihdr) + chunk(b'IDAT', idat) + chunk(b'IEND', b'')
    with open(path,'wb') as f:
        f.write(png)

make_png("app/src/main/res/mipmap-mdpi/ic_launcher.png", 48)
make_png("app/src/main/res/mipmap-hdpi/ic_launcher.png", 72)
make_png("app/src/main/res/mipmap-xhdpi/ic_launcher.png", 96)