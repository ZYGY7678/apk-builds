import os,re,sys
res=sys.argv[1]; out=sys.argv[2]
ids=set(); layouts=set(); drawables=set(); mip=set(); xmls=set(); strings=set(); styles=set()
for root,_,files in os.walk(res):
    d=os.path.basename(root)
    for f in files:
        n=f.rsplit('.',1)[0]
        p=os.path.join(root,f)
        if d.startswith('layout'): layouts.add(n)
        elif d.startswith('drawable'): drawables.add(n)
        elif d.startswith('mipmap'): mip.add(n)
        elif d.startswith('xml'): xmls.add(n)
        if f.endswith('.xml'):
            t=open(p,encoding='utf-8').read()
            for m in re.finditer(r'@\+id/(\w+)',t): ids.add(m.group(1))
            if d.startswith('values'):
                for m in re.finditer(r'<string name="(\w+)"',t): strings.add(m.group(1))
                for m in re.finditer(r'<style name="([\w.]+)"',t): styles.add(m.group(1).replace('.','_'))
def blk(name,items):
    s='    public static final class %s {\n'%name
    for i,n in enumerate(sorted(items)): s+='        public static final int %s = 0x7f%02x%04x;\n'%(n,{'id':1,'layout':2,'drawable':3,'mipmap':4,'xml':5,'string':6,'style':7}[name],i+1)
    return s+'    }\n'
os.makedirs(os.path.dirname(out),exist_ok=True)
open(out,'w').write('package com.keyplayer.app;\npublic final class R {\n'+blk('id',ids)+blk('layout',layouts)+blk('drawable',drawables)+blk('mipmap',mip)+blk('xml',xmls)+blk('string',strings)+blk('style',styles)+'}\n')