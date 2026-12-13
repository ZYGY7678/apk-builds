from PIL import Image;import glob,numpy as np
fs=sorted(glob.glob('/mnt/user-data/uploads/*.jpeg'))
W=[];
for f in fs:
    i=Image.open(f).convert('RGB');print(f.split('/')[-1][:8],i.size)